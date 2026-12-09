package service;

import dao.FileStorageDAO;
import dao.LoanDAO;
import exception.DataAccessException;
import model.Fine;
import model.Loan;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Manages overdue fine assessment, payment, waiving, and student fine summaries.
 */
public class FineService {

    private static final String FILE_NAME = "fines.dat";

    /** Strategy interface for calculating overdue fine amounts. */
    public interface FineCalculationPolicy {
        double getDailyRate();

        default double calculateAmount(long overdueDays) {
            return Math.max(0L, overdueDays) * getDailyRate();
        }
    }

    /** Default flat daily-rate fine policy. */
    public static class StandardFinePolicy implements FineCalculationPolicy {
        private final double dailyRate;

        public StandardFinePolicy(double dailyRate) {
            if (dailyRate < 0) {
                throw new IllegalArgumentException("Daily fine rate cannot be negative.");
            }
            this.dailyRate = dailyRate;
        }

        @Override
        public double getDailyRate() {
            return dailyRate;
        }
    }

    private final FileStorageDAO storage;
    private final LoanDAO loanDAO;
    private final FineCalculationPolicy policy;

    public FineService() {
        this(new FileStorageDAO(), new LoanDAO(),
                new StandardFinePolicy(Fine.DEFAULT_DAILY_RATE));
    }

    public FineService(FileStorageDAO storage, LoanDAO loanDAO,
                       FineCalculationPolicy policy) {
        if (storage == null || loanDAO == null || policy == null) {
            throw new IllegalArgumentException(
                    "Storage, LoanDAO, and FineCalculationPolicy cannot be null.");
        }
        this.storage = storage;
        this.loanDAO = loanDAO;
        this.policy = policy;
    }

    /**
     * Assesses or updates a fine for a loan if it was returned late or is currently overdue.
     *
     * @return the assessed/updated Fine, or null if the loan is not overdue
     */
    public Fine assessFineForLoan(Loan loan) throws DataAccessException {
        if (loan == null || loan.getDueDate() == null) {
            return null;
        }
        LocalDate effectiveDate = loan.getReturnDate() != null
                ? loan.getReturnDate()
                : LocalDate.now();
        if (!effectiveDate.isAfter(loan.getDueDate())) {
            return null;
        }

        long overdueDays = ChronoUnit.DAYS.between(loan.getDueDate(), effectiveDate);
        if (overdueDays <= 0) {
            return null;
        }

        List<Fine> fines = loadFines();
        Map<String, Fine> byLoan = indexByLoanId(fines);
        Fine existing = byLoan.get(loan.getLoanId().toLowerCase());

        if (existing != null) {
            if (existing.isUnpaid()) {
                existing.setOverdueDays(overdueDays);
                existing.setDailyRate(policy.getDailyRate());
                existing.setAmount(policy.calculateAmount(overdueDays));
                saveFines(fines);
            }
            return existing;
        }

        String fineId = "FN-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        Fine fine = new Fine(
                fineId,
                loan.getLoanId(),
                loan.getStudentId(),
                overdueDays,
                policy.getDailyRate(),
                LocalDate.now());
        fine.setAmount(policy.calculateAmount(overdueDays));

        fines.add(fine);
        saveFines(fines);
        return fine;
    }

    /**
     * Scans all currently overdue loans and creates or updates UNPAID fines for them.
     */
    public List<Fine> syncOverdueFines() throws DataAccessException {
        List<Loan> overdueLoans = loanDAO.findAllOverdueLoans();
        List<Fine> synced = new ArrayList<>();
        for (Loan loan : overdueLoans) {
            Fine fine = assessFineForLoan(loan);
            if (fine != null) {
                synced.add(fine);
            }
        }
        return synced;
    }

    public boolean payFine(String fineId) throws DataAccessException {
        if (isBlank(fineId)) {
            return false;
        }
        List<Fine> fines = loadFines();
        Map<String, Fine> byId = indexByFineId(fines);
        Fine fine = byId.get(fineId.trim().toLowerCase());
        if (fine == null || !fine.isUnpaid()) {
            return false;
        }
        fine.markAsPaid();
        saveFines(fines);
        return true;
    }

    public boolean waiveFine(String fineId) throws DataAccessException {
        if (isBlank(fineId)) {
            return false;
        }
        List<Fine> fines = loadFines();
        Map<String, Fine> byId = indexByFineId(fines);
        Fine fine = byId.get(fineId.trim().toLowerCase());
        if (fine == null || !fine.isUnpaid()) {
            return false;
        }
        fine.waive();
        saveFines(fines);
        return true;
    }

    public Fine getFineById(String fineId) throws DataAccessException {
        if (isBlank(fineId)) {
            return null;
        }
        return indexByFineId(loadFines()).get(fineId.trim().toLowerCase());
    }

    public Fine getFineByLoanId(String loanId) throws DataAccessException {
        if (isBlank(loanId)) {
            return null;
        }
        return indexByLoanId(loadFines()).get(loanId.trim().toLowerCase());
    }

    public List<Fine> getAllFines() throws DataAccessException {
        List<Fine> fines = loadFines();
        Collections.sort(fines);
        return fines;
    }

    public List<Fine> getFinesByStudent(String studentId) throws DataAccessException {
        if (isBlank(studentId)) {
            return new ArrayList<>();
        }
        List<Fine> studentFines = getFinesGroupedByStudent()
                .getOrDefault(studentId.trim().toLowerCase(), new ArrayList<>());
        Collections.sort(studentFines);
        return new ArrayList<>(studentFines);
    }

    public List<Fine> getUnpaidFines() throws DataAccessException {
        List<Fine> unpaid = new ArrayList<>();
        for (Fine fine : getAllFines()) {
            if (fine.isUnpaid()) {
                unpaid.add(fine);
            }
        }
        return unpaid;
    }

    public List<Fine> getUnpaidFinesByStudent(String studentId) throws DataAccessException {
        List<Fine> unpaid = new ArrayList<>();
        for (Fine fine : getFinesByStudent(studentId)) {
            if (fine.isUnpaid()) {
                unpaid.add(fine);
            }
        }
        return unpaid;
    }

    public double getTotalUnpaidFine(String studentId) throws DataAccessException {
        if (isBlank(studentId)) {
            return 0.0;
        }
        double total = 0.0;
        for (Fine fine : getUnpaidFinesByStudent(studentId)) {
            total += fine.getAmount();
        }
        return total;
    }

    /** Groups all fines by lowercase student ID. */
    public Map<String, List<Fine>> getFinesGroupedByStudent() throws DataAccessException {
        Map<String, List<Fine>> grouped = new LinkedHashMap<>();
        for (Fine fine : loadFines()) {
            String key = fine.getStudentId().toLowerCase();
            grouped.computeIfAbsent(key, k -> new ArrayList<>()).add(fine);
        }
        return grouped;
    }

    /** Aggregates total unpaid fine amount per student ID, sorted highest first. */
    public Map<String, Double> getUnpaidTotalsByStudent() throws DataAccessException {
        Map<String, Double> totals = new HashMap<>();
        for (Fine fine : loadFines()) {
            if (fine.isUnpaid()) {
                String studentId = fine.getStudentId();
                totals.put(studentId, totals.getOrDefault(studentId, 0.0) + fine.getAmount());
            }
        }
        List<Map.Entry<String, Double>> entries = new ArrayList<>(totals.entrySet());
        entries.sort(Comparator.comparingDouble(Map.Entry<String, Double>::getValue).reversed());

        Map<String, Double> sortedTotals = new LinkedHashMap<>();
        for (Map.Entry<String, Double> entry : entries) {
            sortedTotals.put(entry.getKey(), entry.getValue());
        }
        return sortedTotals;
    }

    private Map<String, Fine> indexByFineId(List<Fine> fines) {
        Map<String, Fine> map = new HashMap<>();
        for (Fine fine : fines) {
            map.put(fine.getFineId().toLowerCase(), fine);
        }
        return map;
    }

    private Map<String, Fine> indexByLoanId(List<Fine> fines) {
        Map<String, Fine> map = new HashMap<>();
        for (Fine fine : fines) {
            map.put(fine.getLoanId().toLowerCase(), fine);
        }
        return map;
    }

    @SuppressWarnings("unchecked")
    private List<Fine> loadFines() throws DataAccessException {
        if (!storage.fileExists(FILE_NAME)) {
            return new ArrayList<>();
        }
        List<?> saved = storage.loadData(FILE_NAME, List.class);
        List<Fine> fines = new ArrayList<>();
        for (Object item : saved) {
            if (!(item instanceof Fine)) {
                throw new DataAccessException("Fine data file contains an invalid record.");
            }
            fines.add((Fine) item);
        }
        return fines;
    }

    private void saveFines(List<Fine> fines) throws DataAccessException {
        storage.saveData(FILE_NAME, new ArrayList<>(fines));
    }

    private boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }
}
