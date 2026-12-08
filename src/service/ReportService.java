package service;

import dao.AcquisitionDAO;
import dao.BookDAO;
import dao.LoanDAO;
import dao.StudentDAO;
import exception.DataAccessException;
import model.AcquisitionRequest;
import model.AuditLog;
import model.Book;
import model.Loan;
import model.Student;
import java.util.ArrayList;
import java.util.List;

/** Builds simple text reports from the application's DAO data. */
public class ReportService {
    private final BookDAO bookDAO;
    private final StudentDAO studentDAO;
    private final LoanDAO loanDAO;
    private final AcquisitionDAO acquisitionDAO;
    private final AuditService auditService;

    public ReportService() {
        this(new BookDAO(), new StudentDAO(), new LoanDAO(),
             new AcquisitionDAO(), new AuditService());
    }

    public ReportService(BookDAO bookDAO, StudentDAO studentDAO, LoanDAO loanDAO,
                         AcquisitionDAO acquisitionDAO, AuditService auditService) {
        this.bookDAO = bookDAO;
        this.studentDAO = studentDAO;
        this.loanDAO = loanDAO;
        this.acquisitionDAO = acquisitionDAO;
        this.auditService = auditService;
    }

    public String generateInventoryReport() throws DataAccessException {
        List<Book> books = bookDAO.getAllBooks();
        int copies = 0, available = 0;
        StringBuilder out = new StringBuilder("========== INVENTORY REPORT ==========\n");
        for (Book book : books) {
            copies += book.getTotalCopies();
            available += book.getAvailableCopies();
            out.append("\n").append(book.getBookId()).append(" | ")
               .append(book.getTitle()).append(" | Total: ")
               .append(book.getTotalCopies()).append(" | Available: ")
               .append(book.getAvailableCopies());
        }
        out.append("\n\nUnique titles: ").append(books.size())
           .append("\nTotal copies: ").append(copies)
           .append("\nAvailable copies: ").append(available)
           .append("\nIssued copies: ").append(copies - available);
        return out.toString();
    }

    public String generateCirculationReport() throws DataAccessException {
        List<Loan> loans = loanDAO.getAllLoans();
        int active = 0, returned = 0, overdue = 0;
        for (Loan loan : loans) {
            if (loan.isActive()) active++;
            else if (Loan.RETURNED.equalsIgnoreCase(loan.getStatus())) returned++;
            if (loan.isOverdue()) overdue++;
        }
        return "========== CIRCULATION REPORT ==========\n"
                + "Total loan records: " + loans.size()
                + "\nActive loans: " + active
                + "\nReturned loans: " + returned
                + "\nOverdue loans: " + overdue;
    }

    public String generateStudentReport() throws DataAccessException {
        List<Student> students = studentDAO.getAllStudents();
        int borrowers = 0;
        for (Student student : students)
            if (student.getBorrowedBookCount() > 0) borrowers++;
        return "========== STUDENT REPORT ==========\n"
                + "Registered students: " + students.size()
                + "\nStudents currently borrowing: " + borrowers;
    }

    public String generateAcquisitionReport() throws DataAccessException {
        List<AcquisitionRequest> requests = acquisitionDAO.getAllRequests();
        int pending = 0, approved = 0, rejected = 0;
        for (AcquisitionRequest request : requests) {
            if (AcquisitionRequest.PENDING.equalsIgnoreCase(request.getStatus())) pending++;
            else if (AcquisitionRequest.APPROVED.equalsIgnoreCase(request.getStatus())) approved++;
            else if (AcquisitionRequest.REJECTED.equalsIgnoreCase(request.getStatus())) rejected++;
        }
        return "========== ACQUISITION REPORT ==========\n"
                + "Total requests: " + requests.size()
                + "\nPending: " + pending + "\nApproved: " + approved
                + "\nRejected: " + rejected;
    }

    public String generateAuditReport() throws DataAccessException {
        List<AuditLog> logs = auditService.getAllLogs();
        StringBuilder out = new StringBuilder("========== AUDIT LOG REPORT ==========\n");
        if (logs.isEmpty()) return out.append("No audit records found.").toString();
        for (AuditLog log : logs) out.append("\n").append(log);
        return out.toString();
    }

    public String generateFullReport() throws DataAccessException {
        return generateInventoryReport() + "\n\n"
                + generateCirculationReport() + "\n\n"
                + generateStudentReport() + "\n\n"
                + generateAcquisitionReport();
    }
}
