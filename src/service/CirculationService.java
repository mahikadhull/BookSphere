package service;

import dao.BookDAO;
import dao.LoanDAO;
import dao.ReservationDAO;
import dao.StudentDAO;
import exception.BookNotFoundException;
import exception.BookUnavailableException;
import exception.BorrowLimitExceededException;
import exception.DataAccessException;
import exception.StudentNotFoundException;
import model.Book;
import model.BookCopy;
import model.Loan;
import model.Reservation;
import model.Student;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

public class CirculationService {

    private final LoanDAO    loanDAO;
    private final BookDAO    bookDAO;
    private final StudentDAO studentDAO;
    private final ReservationDAO reservationDAO;
    private final NotificationService notificationService;

    // Constructor
    public CirculationService() {
        this(new LoanDAO(), new BookDAO(), new StudentDAO(), new ReservationDAO(),
                new NotificationService());
    }

    public CirculationService(LoanDAO loanDAO, BookDAO bookDAO,
                              StudentDAO studentDAO) {
        this(loanDAO, bookDAO, studentDAO, new ReservationDAO(),
                new NotificationService());
    }

    public CirculationService(LoanDAO loanDAO, BookDAO bookDAO,
                             StudentDAO studentDAO, ReservationDAO reservationDAO) {
        this(loanDAO, bookDAO, studentDAO, reservationDAO,
                new NotificationService());
    }

    public CirculationService(LoanDAO loanDAO, BookDAO bookDAO,
                              StudentDAO studentDAO, ReservationDAO reservationDAO,
                              NotificationService notificationService) {
        if (loanDAO == null || bookDAO == null || studentDAO == null
                || reservationDAO == null || notificationService == null) {
            throw new IllegalArgumentException("DAOs cannot be null.");
        }
        this.loanDAO = loanDAO;
        this.bookDAO = bookDAO;
        this.studentDAO = studentDAO;
        this.reservationDAO = reservationDAO;
        this.notificationService = notificationService;
    }

    // ── Borrow a book ─────────────────────────────────────────────────────────

    /**
     * Issues a book copy to a student.
     *
     * @param studentId the student's user ID
     * @param bookId    the book to be borrowed
     * @return the created Loan record
     */
    public Loan borrowBook(String studentId, String bookId)
            throws StudentNotFoundException, BookNotFoundException,
                   BookUnavailableException, BorrowLimitExceededException,
                   DataAccessException {

        // 1. Validate student
        Student student = studentDAO.findStudentById(studentId);
        if (student == null) {
            throw new StudentNotFoundException(
                    "No student found with ID: " + studentId);
        }

        // 2. Enforce borrow limit
        List<Loan> activeLoans = loanDAO.findActiveLoansByStudent(studentId);
        if (activeLoans.size() >= Loan.MAX_BORROW_LIMIT) {
            throw new BorrowLimitExceededException(
                    "Student " + studentId + " has reached the maximum borrow"
                    + " limit of " + Loan.MAX_BORROW_LIMIT + " books.");
        }

        // 3. Validate book and find an available copy
        Book book = bookDAO.findBookById(bookId);
        if (book == null) {
            throw new BookNotFoundException(
                    "Book not found with ID: " + bookId);
        }

        expireOldReservations();
        Reservation waitingReservation = null;
        List<Reservation> pendingReservations =
                reservationDAO.findPendingReservationsByBook(bookId);
        if (!pendingReservations.isEmpty()) {
            waitingReservation = pendingReservations.get(0);
            if (!waitingReservation.getStudentId().equalsIgnoreCase(studentId)) {
                throw new BookUnavailableException(
                        "This book is reserved for another student.");
            }
        }

        BookCopy availableCopy = null;
        for (BookCopy copy : book.getCopies()) {
            boolean reservedForStudent = waitingReservation != null
                    && waitingReservation.getStudentId().equalsIgnoreCase(studentId)
                    && BookCopy.RESERVED.equalsIgnoreCase(copy.getStatus());
            if (copy.isAvailable() || reservedForStudent) {
                availableCopy = copy;
                break;
            }
        }

        if (availableCopy == null) {
            throw new BookUnavailableException(
                    "No available copy for book: " + book.getTitle()
                    + " (ID: " + bookId + ").");
        }

        // 4. Create the loan before changing saved inventory or student data.
        String loanId = "LN-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        Loan loan = new Loan(
                loanId,
                studentId,
                bookId,
                availableCopy.getCopyId(),
                LocalDate.now()
        );

        String previousCopyStatus = availableCopy.getStatus();
        int previousBorrowedCount = student.getBorrowedBookCount();
        boolean bookSaved = false;
        boolean studentSaved = false;
        boolean loanSaved = false;
        boolean reservationSaved = false;

        try {
            availableCopy.setStatus(BookCopy.ISSUED);
            if (!bookDAO.updateBook(book)) {
                throw new DataAccessException("Could not update book inventory.");
            }
            bookSaved = true;

            student.setBorrowedBookCount(activeLoans.size() + 1);
            if (!studentDAO.updateStudent(student)) {
                throw new DataAccessException("Could not update the student's borrow count.");
            }
            studentSaved = true;

            if (!loanDAO.saveLoan(loan)) {
                throw new DataAccessException("Could not save the loan record.");
            }
            loanSaved = true;

            if (waitingReservation != null) {
                waitingReservation.setStatus(Reservation.FULFILLED);
                if (!reservationDAO.updateReservation(waitingReservation)) {
                    throw new DataAccessException(
                            "Could not update the reservation record.");
                }
                reservationSaved = true;
            }
        } catch (DataAccessException e) {
            rollbackBorrow(book, availableCopy, previousCopyStatus, bookSaved,
                    student, previousBorrowedCount, studentSaved, loan,
                    loanSaved, waitingReservation, reservationSaved, e);
            throw e;
        } catch (RuntimeException e) {
            rollbackBorrow(book, availableCopy, previousCopyStatus, bookSaved,
                    student, previousBorrowedCount, studentSaved, loan,
                    loanSaved, waitingReservation, reservationSaved, e);
            throw e;
        }

        notifyReservationAvailability(book.getBookId());
        return loan;
    }

    // ── Return a book ─────────────────────────────────────────────────────────

    /**
     * Processes the return of a borrowed book.
     *
     * @param loanId the ID of the loan to close
     * @return the updated Loan record
     */
    public Loan returnBook(String loanId)
            throws BookNotFoundException, StudentNotFoundException,
                   DataAccessException {

        // 1. Find the loan
        Loan loan = loanDAO.findLoanById(loanId);
        if (loan == null || !loan.isActive()) {
            throw new IllegalArgumentException(
                    "No active loan found with ID: " + loanId);
        }

        // Validate every related record before changing persisted data.
        Book book = bookDAO.findBookById(loan.getBookId());
        if (book == null) {
            throw new BookNotFoundException(
                    "Book not found with ID: " + loan.getBookId());
        }
        BookCopy returnedCopy = null;
        for (BookCopy copy : book.getCopies()) {
            if (copy.getCopyId().equalsIgnoreCase(loan.getCopyId())) {
                returnedCopy = copy;
                break;
            }
        }
        Student student = studentDAO.findStudentById(loan.getStudentId());
        if (returnedCopy == null) {
            throw new DataAccessException(
                    "Copy not found for loan: " + loan.getLoanId());
        }
        if (student == null) {
            throw new StudentNotFoundException(
                    "No student found with ID: " + loan.getStudentId());
        }

        String previousCopyStatus = returnedCopy.getStatus();
        int previousBorrowedCount = student.getBorrowedBookCount();
        String previousLoanStatus = loan.getStatus();
        LocalDate previousReturnDate = loan.getReturnDate();
        boolean bookSaved = false;
        boolean studentSaved = false;
        boolean loanSaved = false;

        try {
            returnedCopy.setStatus(BookCopy.AVAILABLE);
            if (!bookDAO.updateBook(book)) {
                throw new DataAccessException("Could not update book inventory.");
            }
            bookSaved = true;

            List<Loan> activeLoans = loanDAO.findActiveLoansByStudent(
                    student.getUserId());
            student.setBorrowedBookCount(Math.max(0, activeLoans.size() - 1));
            if (!studentDAO.updateStudent(student)) {
                throw new DataAccessException("Could not update the student's borrow count.");
            }
            studentSaved = true;

            loan.setReturnDate(LocalDate.now());
            loan.setStatus(Loan.RETURNED);
            if (!loanDAO.updateLoan(loan)) {
                throw new DataAccessException("Could not update the loan record.");
            }
            loanSaved = true;
        } catch (DataAccessException e) {
            rollbackReturn(loan, previousLoanStatus, previousReturnDate, loanSaved,
                    student, previousBorrowedCount, studentSaved,
                    book, returnedCopy, previousCopyStatus, bookSaved, e);
            throw e;
        } catch (RuntimeException e) {
            rollbackReturn(loan, previousLoanStatus, previousReturnDate, loanSaved,
                    student, previousBorrowedCount, studentSaved,
                    book, returnedCopy, previousCopyStatus, bookSaved, e);
            throw e;
        }

        expireOldReservations();
        notifyReservationAvailability(loan.getBookId());
        return loan;
    }

    private void notifyReservationAvailability(String bookId) {
        try {
            notificationService.notifyReservationAvailability(
                    bookId, bookDAO, reservationDAO);
        } catch (DataAccessException e) {
            System.err.println("Could not save reservation notification: " + e.getMessage());
        }
    }

    private void rollbackBorrow(Book book, BookCopy copy, String oldCopyStatus,
                                boolean bookSaved, Student student,
                                int oldBorrowedCount, boolean studentSaved,
                                Loan loan, boolean loanSaved,
                                Reservation reservation, boolean reservationSaved,
                                Throwable originalFailure) {
        if (reservationSaved && reservation != null) {
            try {
                reservation.setStatus(Reservation.PENDING);
                if (!reservationDAO.updateReservation(reservation)) {
                    throw new DataAccessException("Could not restore reservation data.");
                }
            } catch (Exception rollbackFailure) {
                originalFailure.addSuppressed(rollbackFailure);
            }
        }
        if (loanSaved) {
            try {
                if (!loanDAO.deleteLoan(loan.getLoanId())) {
                    throw new DataAccessException("Could not remove the unsaved loan.");
                }
            } catch (Exception rollbackFailure) {
                originalFailure.addSuppressed(rollbackFailure);
            }
        }
        if (studentSaved) {
            try {
                student.setBorrowedBookCount(oldBorrowedCount);
                if (!studentDAO.updateStudent(student)) {
                    throw new DataAccessException("Could not restore student data.");
                }
            } catch (Exception rollbackFailure) {
                originalFailure.addSuppressed(rollbackFailure);
            }
        }
        if (bookSaved) {
            try {
                copy.setStatus(oldCopyStatus);
                if (!bookDAO.updateBook(book)) {
                    throw new DataAccessException("Could not restore book inventory.");
                }
            } catch (Exception rollbackFailure) {
                originalFailure.addSuppressed(rollbackFailure);
            }
        }
    }

    private void expireOldReservations() throws DataAccessException {
        for (Reservation reservation : reservationDAO.getAllReservations()) {
            if (reservation.isExpired()) {
                reservation.setStatus(Reservation.EXPIRED);
                if (!reservationDAO.updateReservation(reservation)) {
                    throw new DataAccessException(
                            "Could not update reservation: "
                            + reservation.getReservationId());
                }
            }
        }
    }

    private void rollbackReturn(Loan loan, String oldLoanStatus,
                                LocalDate oldReturnDate, boolean loanSaved,
                                Student student, int oldBorrowedCount,
                                boolean studentSaved, Book book, BookCopy copy,
                                String oldCopyStatus, boolean bookSaved,
                                Throwable originalFailure) {
        if (loanSaved) {
            try {
                loan.setStatus(oldLoanStatus);
                loan.setReturnDate(oldReturnDate);
                if (!loanDAO.updateLoan(loan)) {
                    throw new DataAccessException("Could not restore loan data.");
                }
            } catch (Exception rollbackFailure) {
                originalFailure.addSuppressed(rollbackFailure);
            }
        }
        if (studentSaved) {
            try {
                student.setBorrowedBookCount(oldBorrowedCount);
                if (!studentDAO.updateStudent(student)) {
                    throw new DataAccessException("Could not restore student data.");
                }
            } catch (Exception rollbackFailure) {
                originalFailure.addSuppressed(rollbackFailure);
            }
        }
        if (bookSaved) {
            try {
                copy.setStatus(oldCopyStatus);
                if (!bookDAO.updateBook(book)) {
                    throw new DataAccessException("Could not restore book inventory.");
                }
            } catch (Exception rollbackFailure) {
                originalFailure.addSuppressed(rollbackFailure);
            }
        }
    }

    // ── Loan queries ──────────────────────────────────────────────────────────

    // Get all loans for a student
    public List<Loan> getLoansByStudent(String studentId)
            throws DataAccessException {
        return loanDAO.findLoansByStudent(studentId);
    }

    // Get active loans for a student
    public List<Loan> getActiveLoansByStudent(String studentId)
            throws DataAccessException {
        return loanDAO.findActiveLoansByStudent(studentId);
    }

    // Get all overdue loans in the system
    public List<Loan> getOverdueLoans()
            throws DataAccessException {

        List<Loan> overdueActiveLoans = loanDAO.getAllLoans().stream()
                .filter(loan -> loan.isOverdue()
                        && Loan.ACTIVE.equalsIgnoreCase(loan.getStatus()))
                .collect(Collectors.toList());

        // Sync OVERDUE status before returning
        for (Loan loan : overdueActiveLoans) {
            loan.setStatus(Loan.OVERDUE);
            if (!loanDAO.updateLoan(loan)) {
                throw new DataAccessException(
                        "Could not update overdue loan: " + loan.getLoanId());
            }
        }

        return loanDAO.findAllOverdueLoans();
    }

    // Get a loan by its ID
    public Loan getLoanById(String loanId)
            throws DataAccessException {
        return loanDAO.findLoanById(loanId);
    }

    // Get all loans in the system
    public List<Loan> getAllLoans()
            throws DataAccessException {
        return loanDAO.getAllLoans();
    }
}
