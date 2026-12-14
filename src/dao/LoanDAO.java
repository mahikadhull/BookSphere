package dao;

import exception.DataAccessException;
import model.Loan;

import java.util.ArrayList;
import java.util.List;

public class LoanDAO {

    private static final String TABLE = "loans";
    private final JdbcStorageDAO storage = new JdbcStorageDAO();

    // JDBC returns one object per row, in the order the records were saved.
    public List<Loan> getAllLoans() throws DataAccessException {
        List<?> rows = storage.loadData(TABLE, List.class);
        List<Loan> loans = new ArrayList<>();
        for (Object row : rows) {
            loans.add((Loan) row);
        }
        return loans;
    }

    // Return -1 if there is no matching ID.
    private int findIndex(List<Loan> loans, String loanId) {
        for (int i = 0; i < loans.size(); i++) {
            if (loans.get(i).getLoanId().equalsIgnoreCase(loanId)) {
                return i;
            }
        }
        return -1;
    }

    public Loan findLoanById(String loanId) throws DataAccessException {
        List<Loan> loans = getAllLoans();
        int index = findIndex(loans, loanId);
        return index == -1 ? null : loans.get(index);
    }

    // Each write loads the list once, changes it and saves the whole list.
    public boolean saveLoan(Loan loan) throws DataAccessException {
        if (loan == null) {
            return false;
        }
        List<Loan> loans = getAllLoans();
        if (findIndex(loans, loan.getLoanId()) != -1) {
            return false;
        }
        loans.add(loan);
        storage.saveData(TABLE, loans);
        return true;
    }

    public boolean updateLoan(Loan loan) throws DataAccessException {
        if (loan == null) {
            return false;
        }
        List<Loan> loans = getAllLoans();
        int index = findIndex(loans, loan.getLoanId());
        if (index == -1) {
            return false;
        }
        loans.set(index, loan);
        storage.saveData(TABLE, loans);
        return true;
    }

    public boolean deleteLoan(String loanId) throws DataAccessException {
        if (loanId == null) {
            return false;
        }
        List<Loan> loans = getAllLoans();
        int index = findIndex(loans, loanId);
        if (index == -1) {
            return false;
        }
        loans.remove(index);
        storage.saveData(TABLE, loans);
        return true;
    }

    public List<Loan> findActiveLoansByStudent(String studentId)
            throws DataAccessException {
        List<Loan> result = new ArrayList<>();
        for (Loan loan : getAllLoans()) {
            if (loan.getStudentId().equalsIgnoreCase(studentId)
                    && loan.isActive()) {
                result.add(loan);
            }
        }
        return result;
    }

    public List<Loan> findLoansByStudent(String studentId)
            throws DataAccessException {
        List<Loan> result = new ArrayList<>();
        for (Loan loan : getAllLoans()) {
            if (loan.getStudentId().equalsIgnoreCase(studentId)) {
                result.add(loan);
            }
        }
        return result;
    }

    public Loan findActiveLoanByCopyId(String copyId)
            throws DataAccessException {
        for (Loan loan : getAllLoans()) {
            if (loan.getCopyId().equalsIgnoreCase(copyId)
                    && loan.isActive()) {
                return loan;
            }
        }
        return null;
    }

    public List<Loan> findAllOverdueLoans()
            throws DataAccessException {
        List<Loan> overdue = new ArrayList<>();
        for (Loan loan : getAllLoans()) {
            if (loan.isOverdue()) {
                overdue.add(loan);
            }
        }
        return overdue;
    }
}
