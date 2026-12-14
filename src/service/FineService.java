package service;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import dao.JdbcStorageDAO;
import dao.LoanDAO;
import exception.DataAccessException;
import model.Fine;
import model.Loan;

public class FineService {

    private static final String TABLE = "fines";

    private final JdbcStorageDAO storage;
    private final LoanDAO loanDAO;
    private final FineCalculationPolicy policy;

    public FineService() {
        this(new JdbcStorageDAO(), new LoanDAO(),
                new StandardFinePolicy(Fine.DEFAULT_DAILY_RATE));
    }

    public FineService(JdbcStorageDAO storage, LoanDAO loanDAO,
                       FineCalculationPolicy policy) {
        if (storage == null || loanDAO == null || policy == null) {
            throw new IllegalArgumentException(
                    "Storage, LoanDAO, and FineCalculationPolicy cannot be null.");
        }
        this.storage = storage;
        this.loanDAO = loanDAO;
        this.policy = policy;
    }

    // The admin menu and the background monitor both start here.
    public List<Fine> syncOverdueFines() throws DataAccessException {
        List<Fine> synced = new ArrayList<>();
        for (Loan loan : loanDAO.findAllOverdueLoans()) {
            Fine fine = assessFineForLoan(loan);
            if (fine != null) {
                synced.add(fine);
            }
        }
        return synced;
    }

    public Fine assessFineForLoan(Loan loan) throws DataAccessException {
        if (loan == null || loan.getDueDate() == null) {
            return null;
        }

        // Stop counting overdue days on the date the student returned the book.
        LocalDate endDate = loan.getReturnDate();
        if (endDate == null) {
            endDate = LocalDate.now();
        }
        long daysLate = ChronoUnit.DAYS.between(loan.getDueDate(), endDate);
        if (daysLate <= 0) {
            return null;
        }

        List<Fine> fines = loadFines();
        Fine fine = findByLoanId(fines, loan.getLoanId());
        if (fine != null && (fine.isPaid() || fine.isWaived())) {
            return fine;
        }

        if (fine == null) {
            String id = "FN-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
            fine = new Fine(id, loan.getLoanId(), loan.getStudentId(),
                    daysLate, policy.getDailyRate(), LocalDate.now());
            fines.add(fine);
        } else {
            fine.setOverdueDays(daysLate);
            fine.setDailyRate(policy.getDailyRate());
        }

        fine.setAmount(policy.calculateAmount(daysLate));
        saveFines(fines);
        return fine;
    }

    public boolean payFine(String fineId) throws DataAccessException {
        return settleFine(fineId, Fine.PAID);
    }

    public boolean waiveFine(String fineId) throws DataAccessException {
        return settleFine(fineId, Fine.WAIVED);
    }

    private boolean settleFine(String fineId, String status) throws DataAccessException {
        if (isBlank(fineId)) {
            return false;
        }
        List<Fine> fines = loadFines();
        Fine fine = findByFineId(fines, fineId.trim());
        if (fine == null || !fine.isUnpaid()) {
            return false;
        }

        if (Fine.PAID.equals(status)) {
            fine.markAsPaid();
        } else {
            fine.waive();
        }
        saveFines(fines);
        return true;
    }

    public Fine getFineById(String fineId) throws DataAccessException {
        if (isBlank(fineId)) {
            return null;
        }
        return findByFineId(loadFines(), fineId.trim());
    }

    public Fine getFineByLoanId(String loanId) throws DataAccessException {
        if (isBlank(loanId)) {
            return null;
        }
        return findByLoanId(loadFines(), loanId.trim());
    }

    // Search from the end so the last stored match wins for duplicate IDs.
    private Fine findByFineId(List<Fine> fines, String fineId) {
        for (int i = fines.size() - 1; i >= 0; i--) {
            Fine fine = fines.get(i);
            if (fine.getFineId().equalsIgnoreCase(fineId)) {
                return fine;
            }
        }
        return null;
    }

    private Fine findByLoanId(List<Fine> fines, String loanId) {
        for (int i = fines.size() - 1; i >= 0; i--) {
            Fine fine = fines.get(i);
            if (fine.getLoanId().equalsIgnoreCase(loanId)) {
                return fine;
            }
        }
        return null;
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
        String key = studentId.trim().toLowerCase();
        List<Fine> fines = getFinesGroupedByStudent().getOrDefault(key, new ArrayList<>());
        Collections.sort(fines);
        return fines;
    }

    public List<Fine> getUnpaidFines() throws DataAccessException {
        return unpaidOnly(getAllFines());
    }

    public List<Fine> getUnpaidFinesByStudent(String studentId) throws DataAccessException {
        return unpaidOnly(getFinesByStudent(studentId));
    }

    private List<Fine> unpaidOnly(List<Fine> fines) {
        List<Fine> unpaid = new ArrayList<>();
        for (Fine fine : fines) {
            if (fine.isUnpaid()) {
                unpaid.add(fine);
            }
        }
        return unpaid;
    }

    public double getTotalUnpaidFine(String studentId) throws DataAccessException {
        List<Fine> unpaid = getUnpaidFinesByStudent(studentId);
        return unpaid.stream().mapToDouble(Fine::getAmount).sum();
    }

    /** Groups all fines by lowercase student ID. */
    public Map<String, List<Fine>> getFinesGroupedByStudent() throws DataAccessException {
        Map<String, List<Fine>> grouped = new LinkedHashMap<>();
        for (Fine fine : loadFines()) {
            String key = fine.getStudentId().toLowerCase();
            if (!grouped.containsKey(key)) {
                grouped.put(key, new ArrayList<>());
            }
            grouped.get(key).add(fine);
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
        entries.sort(Map.Entry.comparingByValue(Collections.reverseOrder()));

        Map<String, Double> sortedTotals = new LinkedHashMap<>();
        for (Map.Entry<String, Double> entry : entries) {
            sortedTotals.put(entry.getKey(), entry.getValue());
        }
        return sortedTotals;
    }

    private List<Fine> loadFines() throws DataAccessException {
        if (!storage.bucketExists(TABLE)) {
            return new ArrayList<>();
        }
        List<?> saved = storage.loadData(TABLE, List.class);
        List<Fine> fines = new ArrayList<>();
        for (Object item : saved) {
            if (!(item instanceof Fine)) {
                throw new DataAccessException("MySQL returned an invalid fine record.");
            }
            fines.add((Fine) item);
        }
        return fines;
    }

    private void saveFines(List<Fine> fines) throws DataAccessException {
        storage.saveData(TABLE, fines);
    }

    private boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }

    // The policy sets the price. The service decides which days to charge.
    public interface FineCalculationPolicy {
        double getDailyRate();

        default double calculateAmount(long overdueDays) {
            return Math.max(0L, overdueDays) * getDailyRate();
        }
    }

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
}
