
package service;

import dao.BookDAO;
import dao.LoanDAO;
import dao.ReservationDAO;
import exception.BookNotFoundException;
import exception.DataAccessException;
import model.Book;
import model.BookCopy;

import java.util.ArrayList;
import java.util.List;

public class InventoryService {

    private final BookDAO bookDAO;
    private final LoanDAO loanDAO;
    private final ReservationDAO reservationDAO;
    private final NotificationService notificationService;

    public InventoryService() {
        this(new BookDAO(), new LoanDAO(), new ReservationDAO(),
                new NotificationService());
    }

    public InventoryService(BookDAO bookDAO, LoanDAO loanDAO,
                            ReservationDAO reservationDAO) {
        this(bookDAO, loanDAO, reservationDAO, new NotificationService());
    }

    public InventoryService(BookDAO bookDAO, LoanDAO loanDAO,
                            ReservationDAO reservationDAO,
                            NotificationService notificationService) {
        if (bookDAO == null || loanDAO == null || reservationDAO == null) {
            throw new IllegalArgumentException("Storage cannot be null.");
        }
        if (notificationService == null) {
            throw new IllegalArgumentException("Notification service cannot be null.");
        }
        this.bookDAO = bookDAO;
        this.loanDAO = loanDAO;
        this.reservationDAO = reservationDAO;
        this.notificationService = notificationService;
    }

    // Add physical copies of an existing book
    public boolean addCopies(String bookId, int numberOfCopies)
            throws DataAccessException, BookNotFoundException {

        if (numberOfCopies <= 0) {
            return false;
        }

        Book book = bookDAO.findBookById(bookId);

        if (book == null) {
            throw new BookNotFoundException(
                    "Book not found with ID: " + bookId);
        }

        int copyNumber = book.getTotalCopies() + 1;

        for (int i = 0; i < numberOfCopies; i++) {

            String copyId = bookId + "-C" + copyNumber;

            BookCopy copy = new BookCopy(copyId);

            book.addCopy(copy);

            copyNumber++;
        }

        boolean updated = bookDAO.updateBook(book);
        if (updated) {
            notifyReservationAvailability(bookId);
        }
        return updated;
    }

    // Get all copies of a book
    public List<BookCopy> getBookCopies(String bookId)
            throws DataAccessException, BookNotFoundException {

        Book book = bookDAO.findBookById(bookId);

        if (book == null) {
            throw new BookNotFoundException(
                    "Book not found with ID: " + bookId);
        }

        return new ArrayList<>(book.getCopies());
    }

    // Count available copies
    public int getAvailableCopies(String bookId)
            throws DataAccessException, BookNotFoundException {

        Book book = bookDAO.findBookById(bookId);

        if (book == null) {
            throw new BookNotFoundException(
                    "Book not found with ID: " + bookId);
        }

        return book.getAvailableCopies();
    }

    // Count issued copies
    public int getIssuedCopies(String bookId)
            throws DataAccessException, BookNotFoundException {

        List<BookCopy> copies = getBookCopies(bookId);

        int count = 0;

        for (BookCopy copy : copies) {

            if (BookCopy.ISSUED.equalsIgnoreCase(copy.getStatus())) {
                count++;
            }
        }

        return count;
    }

    // Update status of a physical copy
    public boolean updateCopyStatus(String bookId, String copyId,
                                    String newStatus)
            throws DataAccessException, BookNotFoundException {

        if (newStatus == null
                || !newStatus.equalsIgnoreCase(BookCopy.AVAILABLE)
                && !newStatus.equalsIgnoreCase(BookCopy.ISSUED)
                && !newStatus.equalsIgnoreCase(BookCopy.RESERVED)) {

            return false;
        }

        if (bookId == null || copyId == null) {
            return false;
        }

        Book book = bookDAO.findBookById(bookId);

        if (book == null) {
            throw new BookNotFoundException(
                    "Book not found with ID: " + bookId);
        }

        for (BookCopy copy : book.getCopies()) {

            if (copy.getCopyId().equalsIgnoreCase(copyId)) {

                model.Loan activeLoan = loanDAO.findActiveLoanByCopyId(copyId);
                boolean hasActiveLoan = activeLoan != null
                        && activeLoan.getBookId().equalsIgnoreCase(bookId);
                if (BookCopy.AVAILABLE.equalsIgnoreCase(newStatus)
                        && hasActiveLoan) {
                    return false;
                }
                if (BookCopy.ISSUED.equalsIgnoreCase(newStatus)
                        && !hasActiveLoan) {
                    return false;
                }
                if (BookCopy.RESERVED.equalsIgnoreCase(newStatus)
                        && (hasActiveLoan
                        || reservationDAO.findPendingReservationsByBook(bookId).isEmpty())) {
                    return false;
                }

                copy.setStatus(newStatus.toUpperCase());

                boolean updated = bookDAO.updateBook(book);
                if (updated && (BookCopy.AVAILABLE.equalsIgnoreCase(newStatus)
                        || BookCopy.RESERVED.equalsIgnoreCase(newStatus))) {
                    notifyReservationAvailability(bookId);
                }
                return updated;
            }
        }

        return false;
    }

    private void notifyReservationAvailability(String bookId) {
        try {
            notificationService.notifyReservationAvailability(
                    bookId, bookDAO, reservationDAO);
        } catch (DataAccessException e) {
            System.err.println("Could not save reservation notification: " + e.getMessage());
        }
    }
}
