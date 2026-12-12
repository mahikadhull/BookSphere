package service;

import dao.BookDAO;
import dao.ReservationDAO;
import dao.StudentDAO;
import exception.BookNotFoundException;
import exception.BookUnavailableException;
import exception.DataAccessException;
import exception.StudentNotFoundException;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import model.Book;
import model.BookCopy;
import model.Reservation;
import model.Student;

public class ReservationService {

    private final ReservationDAO reservationDAO;
    private final BookDAO        bookDAO;
    private final StudentDAO     studentDAO;
    private final NotificationService notificationService;

    // Constructor
    public ReservationService() {
        this(new ReservationDAO(), new BookDAO(), new StudentDAO(),
                new NotificationService());
    }

    public ReservationService(ReservationDAO reservationDAO, BookDAO bookDAO,
                              StudentDAO studentDAO) {
        this(reservationDAO, bookDAO, studentDAO, new NotificationService());
    }

    public ReservationService(ReservationDAO reservationDAO, BookDAO bookDAO,
                              StudentDAO studentDAO,
                              NotificationService notificationService) {
        if (reservationDAO == null || bookDAO == null || studentDAO == null
                || notificationService == null) {
            throw new IllegalArgumentException("DAOs cannot be null.");
        }
        this.reservationDAO = reservationDAO;
        this.bookDAO = bookDAO;
        this.studentDAO = studentDAO;
        this.notificationService = notificationService;
    }

    // ── Place a reservation ───────────────────────────────────────────────────

    /**
     * Places a hold/reservation on a book for a student.
     * A reservation is only allowed when no copy is currently available
     * (otherwise the student should simply borrow it).
     *
     * @param studentId the student's user ID
     * @param bookId    the book to reserve
     * @return the created Reservation record
     */
    public Reservation placeReservation(String studentId, String bookId)
            throws StudentNotFoundException, BookNotFoundException,
                   BookUnavailableException, DataAccessException {

        // 1. Validate student
        Student student = studentDAO.findStudentById(studentId);
        if (student == null) {
            throw new StudentNotFoundException(
                    "No student found with ID: " + studentId);
        }

        // 2. Validate book
        Book book = bookDAO.findBookById(bookId);
        if (book == null) {
            throw new BookNotFoundException(
                    "Book not found with ID: " + bookId);
        }

        // Expired reservations should not prevent a new reservation.
        expireOldReservations();

        // 3. Reject duplicate pending reservation
        if (reservationDAO.hasPendingReservation(studentId, bookId)) {
            throw new IllegalStateException(
                    "Student " + studentId
                    + " already has a pending reservation for book: "
                    + bookId);
        }

        // 4. If book is available right now, the student should borrow, not reserve
        if (book.getAvailableCopies() > 0) {
            throw new BookUnavailableException(
                    "Book '" + book.getTitle()
                    + "' has available copies. Please borrow it instead of reserving.");
        }

        // 5. Create and persist reservation
        String reservationId =
                "RV-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();

        Reservation reservation = new Reservation(
                reservationId,
                studentId,
                bookId,
                LocalDate.now()
        );

        if (!reservationDAO.saveReservation(reservation)) {
            throw new DataAccessException("Could not save the reservation.");
        }

        return reservation;
    }

    // ── Cancel a reservation ──────────────────────────────────────────────────

    /**
     * Cancels a pending reservation.
     *
     * @param reservationId the ID of the reservation to cancel
     * @return true if cancelled successfully
     */
    public boolean cancelReservation(String reservationId)
            throws DataAccessException {

        Reservation reservation =
                reservationDAO.findReservationById(reservationId);

        if (reservation == null) {
            throw new IllegalArgumentException(
                    "No reservation found with ID: " + reservationId);
        }

        if (!reservation.isPending()) {
            throw new IllegalStateException(
                    "Reservation " + reservationId
                    + " cannot be cancelled (status: " + reservation.getStatus() + ").");
        }

        reservation.setStatus(Reservation.CANCELLED);
        if (!reservationDAO.updateReservation(reservation)) {
            return false;
        }
        try {
            releaseReservedCopiesIfNoPending(reservation.getBookId());
            notifyReservationAvailability(reservation.getBookId());
        } catch (DataAccessException e) {
            reservation.setStatus(Reservation.PENDING);
            try {
                if (!reservationDAO.updateReservation(reservation)) {
                    throw new DataAccessException(
                            "Could not restore reservation data.");
                }
            } catch (DataAccessException rollbackFailure) {
                e.addSuppressed(rollbackFailure);
            }
            throw e;
        }
        return true;
    }

    // ── Fulfil a reservation ──────────────────────────────────────────────────

    // ── Expire stale reservations ─────────────────────────────────────────────

    /**
     * Scans all PENDING reservations and marks expired ones as EXPIRED.
     *
     * @return the number of reservations that were expired
     */
    public int expireOldReservations()
            throws DataAccessException {

        List<Reservation> expiredReservations = reservationDAO.getAllReservations()
                .stream()
                .filter(reservation -> reservation.isExpired())
                .collect(Collectors.toList());
        int count = 0;

        for (Reservation reservation : expiredReservations) {
            reservation.setStatus(Reservation.EXPIRED);
            if (!reservationDAO.updateReservation(reservation)) {
                throw new DataAccessException(
                        "Could not update reservation: "
                        + reservation.getReservationId());
            }
            try {
                releaseReservedCopiesIfNoPending(reservation.getBookId());
                notifyReservationAvailability(reservation.getBookId());
            } catch (DataAccessException e) {
                reservation.setStatus(Reservation.PENDING);
                try {
                    if (!reservationDAO.updateReservation(reservation)) {
                        throw new DataAccessException(
                                "Could not restore reservation data.");
                    }
                } catch (DataAccessException rollbackFailure) {
                    e.addSuppressed(rollbackFailure);
                }
                throw e;
            }
            count++;
        }

        return count;
    }

    private void releaseReservedCopiesIfNoPending(String bookId)
            throws DataAccessException {
        if (!reservationDAO.findPendingReservationsByBook(bookId).isEmpty()) {
            return;
        }

        Book book = bookDAO.findBookById(bookId);
        if (book == null) {
            return;
        }

        boolean changed = false;
        for (BookCopy copy : book.getCopies()) {
            if (BookCopy.RESERVED.equalsIgnoreCase(copy.getStatus())) {
                copy.setStatus(model.BookCopy.AVAILABLE);
                changed = true;
            }
        }
        if (changed && !bookDAO.updateBook(book)) {
            throw new DataAccessException(
                    "Could not release reserved copies for book: " + bookId);
        }
    }

    private void notifyReservationAvailability(String bookId) {
        try {
            notificationService.notifyReservationAvailability(
                    bookId, bookDAO, reservationDAO);
        } catch (DataAccessException e) {
            System.err.println("Could not save reservation notification: " + e.getMessage());
        }
    }

    // ── Queries ───────────────────────────────────────────────────────────────

    // Get all reservations for a student
    public List<Reservation> getReservationsByStudent(String studentId)
            throws DataAccessException {
        return reservationDAO.findReservationsByStudent(studentId);
    }

    // Get pending reservations for a student
    public List<Reservation> getPendingReservationsByStudent(String studentId)
            throws DataAccessException {
        return reservationDAO.findPendingReservationsByStudent(studentId);
    }

    // Get all pending reservations for a specific book (waiting queue)
    public List<Reservation> getPendingReservationsByBook(String bookId)
            throws DataAccessException {
        return reservationDAO.findPendingReservationsByBook(bookId);
    }

    // Get a reservation by its ID
    public Reservation getReservationById(String reservationId)
            throws DataAccessException {
        return reservationDAO.findReservationById(reservationId);
    }

    // Get all reservations in the system
    public List<Reservation> getAllReservations()
            throws DataAccessException {
        return reservationDAO.getAllReservations();
    }
}
