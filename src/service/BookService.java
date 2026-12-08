package service;

import dao.BookDAO;
import exception.DataAccessException;
import model.Book;
import model.BookCopy;
import model.Category;
import model.ShelfLocation;

import java.util.List;

/** Applies book operations through the book data access layer. */
public class BookService {

    private final BookDAO bookDAO;

    public BookService() {
        this(new BookDAO());
    }

    public BookService(BookDAO bookDAO) {
        if (bookDAO == null) {
            throw new IllegalArgumentException("Book storage cannot be null.");
        }
        this.bookDAO = bookDAO;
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
        return bookDAO.deleteBook(bookId.trim());
    }

    public Book getBookById(String bookId) throws DataAccessException {
        requireValue(bookId, "Book ID");
        return bookDAO.findBookById(bookId.trim());
    }

    public List<Book> searchBooks(String keyword) throws DataAccessException {
        return bookDAO.searchBooks(keyword);
    }

    public List<Book> getAllBooks() throws DataAccessException {
        return bookDAO.getAllBooks();
    }

    private void requireValue(String value, String fieldName) {
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException(fieldName + " is required.");
        }
    }
}
