package service;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import dao.BookDAO;
import dao.ReservationDAO;
import dao.StudentDAO;
import exception.BookNotFoundException;
import exception.BookUnavailableException;
import exception.DataAccessException;
import exception.StudentNotFoundException;
import model.Book;
import model.BookCopy;
import model.Reservation;

public class ReservationService {

    private final ReservationDAO reservationDAO;
    private final BookDAO bookDAO;
    private final StudentDAO studentDAO;
    private final NotificationService notificationService;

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

    public Reservation placeReservation(String studentId, String bookId)
            throws StudentNotFoundException, BookNotFoundException,
                   BookUnavailableException, DataAccessException {

        if (studentDAO.findStudentById(studentId) == null) {
            throw new StudentNotFoundException(
                    "No student found with ID: " + studentId);
        }

        Book book = bookDAO.findBookById(bookId);
        if (book == null) {
            throw new BookNotFoundException(
                    "Book not found with ID: " + bookId);
        }
        expireOldReservations();

        if (reservationDAO.hasPendingReservation(studentId, bookId)) {
            throw new IllegalStateException(
                    "Student " + studentId
                    + " already has a pending reservation for book: "
                    + bookId);
        }

        if (book.getAvailableCopies() > 0) {
            throw new BookUnavailableException(
                    "Book '" + book.getTitle()
                    + "' has available copies. Please borrow it instead of reserving.");
        }

        String reservationId =
                "RV-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();

        Reservation reservation = new Reservation(reservationId, studentId, bookId, LocalDate.now());

        if (!reservationDAO.saveReservation(reservation)) {
            throw new DataAccessException("Could not save the reservation.");
        }

        return reservation;
    }

    public boolean cancelReservation(String reservationId) throws DataAccessException {
        Reservation reservation = reservationDAO.findReservationById(reservationId);
        if (reservation == null) {
            throw new IllegalArgumentException("No reservation found with ID: " + reservationId);
        }
        if (!reservation.isPending()) {
            throw new IllegalStateException("Reservation " + reservationId
                    + " cannot be cancelled (status: " + reservation.getStatus() + ").");
        }
        return closeReservation(reservation, Reservation.CANCELLED);
    }

    public int expireOldReservations() throws DataAccessException {
        int count = 0;
        for (Reservation reservation : reservationDAO.getAllReservations()) {
            if (!reservation.isExpired()) {
                continue;
            }
            if (!closeReservation(reservation, Reservation.EXPIRED)) {
                throw new DataAccessException(
                        "Could not update reservation: " + reservation.getReservationId());
            }
            count++;
        }
        return count;
    }

    // Cancellation and expiry both remove a student from the waiting list.
    private boolean closeReservation(Reservation reservation, String status)
            throws DataAccessException {
        reservation.setStatus(status);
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
                copy.setStatus(BookCopy.AVAILABLE);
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

    public List<Reservation> getReservationsByStudent(String studentId)
            throws DataAccessException {
        return reservationDAO.findReservationsByStudent(studentId);
    }

    public List<Reservation> getPendingReservationsByStudent(String studentId)
            throws DataAccessException {
        return reservationDAO.findPendingReservationsByStudent(studentId);
    }

    public List<Reservation> getPendingReservationsByBook(String bookId)
            throws DataAccessException {
        return reservationDAO.findPendingReservationsByBook(bookId);
    }

    public Reservation getReservationById(String reservationId)
            throws DataAccessException {
        return reservationDAO.findReservationById(reservationId);
    }

    public List<Reservation> getAllReservations()
            throws DataAccessException {
        return reservationDAO.getAllReservations();
    }
}
