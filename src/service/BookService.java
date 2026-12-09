package service;

import dao.BookDAO;
import dao.LoanDAO;
import dao.ReviewDAO;
import dao.ReservationDAO;
import exception.DataAccessException;
import model.Book;
import model.BookCopy;
import model.Category;
import model.Loan;
import model.Reservation;
import model.ShelfLocation;

import java.util.ArrayList;
import java.util.List;

/** Applies book operations through the book data access layer. */
public class BookService {

    private final BookDAO bookDAO;
    private final LoanDAO loanDAO;
    private final ReservationDAO reservationDAO;
    private final ReviewDAO reviewDAO;

    public BookService() {
        this(new BookDAO());
    }

    public BookService(BookDAO bookDAO) {
        this(bookDAO, new LoanDAO(), new ReservationDAO(), new ReviewDAO());
    }

    public BookService(BookDAO bookDAO, LoanDAO loanDAO,
                       ReservationDAO reservationDAO) {
        this(bookDAO, loanDAO, reservationDAO, new ReviewDAO());
    }

    public BookService(BookDAO bookDAO, LoanDAO loanDAO,
                       ReservationDAO reservationDAO, ReviewDAO reviewDAO) {
        if (bookDAO == null || loanDAO == null || reservationDAO == null
                || reviewDAO == null) {
            throw new IllegalArgumentException("Storage cannot be null.");
        }
        this.bookDAO = bookDAO;
        this.loanDAO = loanDAO;
        this.reservationDAO = reservationDAO;
        this.reviewDAO = reviewDAO;
    }

    /** Creates a book record and its initial physical copies. */
    public boolean addBook(String bookId, String title, String author,
                           String isbn, String publisher, int publicationYear,
                           String categoryName, String floor, String rackNumber,
                           String shelfNumber, int copyCount)
            throws DataAccessException {
        requireValue(bookId, "Book ID");
        requireValue(title, "Title");
        requireValue(author, "Author");
        requireValue(isbn, "ISBN");
        requireValue(publisher, "Publisher");
        requireValue(categoryName, "Category");
        requireValue(floor, "Floor");
        requireValue(rackNumber, "Rack number");
        requireValue(shelfNumber, "Shelf number");
        requirePositiveYear(publicationYear);
        if (copyCount <= 0) {
            throw new IllegalArgumentException("Number of copies must be positive.");
        }

        Category category = new Category("CAT-" + bookId, categoryName, "");
        ShelfLocation location = new ShelfLocation(
                "LOC-" + bookId, rackNumber, shelfNumber, floor);
        Book book = new Book(bookId, title, author, isbn, publisher,
                publicationYear, category, location);
        for (int i = 1; i <= copyCount; i++) {
            book.addCopy(new BookCopy(bookId + "-C" + i));
        }
        return bookDAO.addBook(book);
    }

    /** Updates the descriptive details of an existing book. */
    public boolean updateBook(String bookId, String title, String author,
                              String isbn, String publisher, int publicationYear)
            throws DataAccessException {
        requireValue(bookId, "Book ID");
        requireValue(title, "Title");
        requireValue(author, "Author");
        requireValue(isbn, "ISBN");
        requireValue(publisher, "Publisher");
        requirePositiveYear(publicationYear);

        Book book = bookDAO.findBookById(bookId.trim());
        if (book == null) {
            return false;
        }
        book.setTitle(title.trim());
        book.setAuthor(author.trim());
        book.setIsbn(isbn.trim());
        book.setPublisher(publisher.trim());
        book.setPublicationYear(publicationYear);
        return bookDAO.updateBook(book);
    }

    public boolean deleteBook(String bookId) throws DataAccessException {
        requireValue(bookId, "Book ID");
        String id = bookId.trim();
        if (bookDAO.findBookById(id) == null) {
            return false;
        }
        for (Loan loan : loanDAO.getAllLoans()) {
            if (loan.getBookId().equalsIgnoreCase(id)) {
                throw new IllegalArgumentException(
                        "Book has loan records and cannot be deleted.");
            }
        }
        for (Reservation reservation : reservationDAO.getAllReservations()) {
            if (reservation.getBookId().equalsIgnoreCase(id)) {
                throw new IllegalArgumentException(
                        "Book has reservation records and cannot be deleted.");
            }
        }
        if (!reviewDAO.getReviewsByBookId(id).isEmpty()) {
            throw new IllegalArgumentException(
                    "Book has review records and cannot be deleted.");
        }
        return bookDAO.deleteBook(id);
    }

    public Book getBookById(String bookId) throws DataAccessException {
        requireValue(bookId, "Book ID");
        return bookDAO.findBookById(bookId.trim());
    }

    public List<Book> searchBooks(String keyword) throws DataAccessException {
        return bookDAO.searchBooks(keyword);
    }

    public List<Book> searchBooksByTitle(String title) throws DataAccessException {
        String keyword = requireSearchValue(title, "Title");
        List<Book> matches = new ArrayList<>();
        for (Book book : bookDAO.getAllBooks()) {
            if (book.getTitle() != null
                    && book.getTitle().toLowerCase().contains(keyword)) {
                matches.add(book);
            }
        }
        return matches;
    }

    public List<Book> searchBooksByAuthor(String author) throws DataAccessException {
        String keyword = requireSearchValue(author, "Author");
        List<Book> matches = new ArrayList<>();
        for (Book book : bookDAO.getAllBooks()) {
            if (book.getAuthor() != null
                    && book.getAuthor().toLowerCase().contains(keyword)) {
                matches.add(book);
            }
        }
        return matches;
    }

    public List<Book> searchBooksByCategory(String category)
            throws DataAccessException {
        String keyword = requireSearchValue(category, "Category");
        List<Book> matches = new ArrayList<>();
        for (Book book : bookDAO.getAllBooks()) {
            if (book.getCategory() != null
                    && book.getCategory().getCategoryName() != null
                    && book.getCategory().getCategoryName().toLowerCase()
                            .contains(keyword)) {
                matches.add(book);
            }
        }
        return matches;
    }

    public List<Book> searchBooksByPublicationYear(int year)
            throws DataAccessException {
        List<Book> matches = new ArrayList<>();
        for (Book book : bookDAO.getAllBooks()) {
            if (book.getPublicationYear() == year) {
                matches.add(book);
            }
        }
        return matches;
    }

    public List<Book> getAllBooks() throws DataAccessException {
        return bookDAO.getAllBooks();
    }

    private void requireValue(String value, String fieldName) {
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException(fieldName + " is required.");
        }
    }

    private void requirePositiveYear(int publicationYear) {
        if (publicationYear <= 0) {
            throw new IllegalArgumentException(
                    "Publication year must be positive.");
        }
    }

    private String requireSearchValue(String value, String fieldName) {
        requireValue(value, fieldName);
        return value.trim().toLowerCase();
    }
}
