
package service;

import dao.BookDAO;
import exception.BookNotFoundException;
import exception.DataAccessException;
import model.Book;
import model.BookCopy;

import java.util.ArrayList;
import java.util.List;

public class InventoryService {

    private BookDAO bookDAO;

    public InventoryService() {
        bookDAO = new BookDAO();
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

        return bookDAO.updateBook(book);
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

            if (copy.getStatus().equalsIgnoreCase(BookCopy.ISSUED)) {
                count++;
            }
        }

        return count;
    }

    // Update status of a physical copy
    public boolean updateCopyStatus(String bookId, String copyId,
                                    String newStatus)
            throws DataAccessException, BookNotFoundException {

        if (!newStatus.equalsIgnoreCase(BookCopy.AVAILABLE)
                && !newStatus.equalsIgnoreCase(BookCopy.ISSUED)
                && !newStatus.equalsIgnoreCase(BookCopy.RESERVED)) {

            return false;
        }

        Book book = bookDAO.findBookById(bookId);

        if (book == null) {
            throw new BookNotFoundException(
                    "Book not found with ID: " + bookId);
        }

        for (BookCopy copy : book.getCopies()) {

            if (copy.getCopyId().equalsIgnoreCase(copyId)) {

                copy.setStatus(newStatus.toUpperCase());

                return bookDAO.updateBook(book);
            }
        }

        return false;
    }
}
