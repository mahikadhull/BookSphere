package dao;

import exception.DataAccessException;
import model.Book;

import java.util.ArrayList;
import java.util.List;

public class BookDAO {

    private static final String BUCKET = "books";

    private final JdbcStorageDAO storage;

    // Constructor
    public BookDAO() {
        this.storage = new JdbcStorageDAO();
    }

    // Retrieve all books from MySQL
    public List<Book> getAllBooks()
            throws DataAccessException {

        if (!storage.bucketExists(BUCKET)) {
            return new ArrayList<>();
        }

        List<?> savedBooks =
                storage.loadData(BUCKET, List.class);

        List<Book> books = new ArrayList<>();
        for (Object item : savedBooks) {
            if (!(item instanceof Book)) {
                throw new DataAccessException(
                        "MySQL returned an invalid book record.");
            }
            books.add((Book) item);
        }
        return books;
    }

    // Add a new book
    public boolean addBook(Book book)
            throws DataAccessException {

        if (book == null || findBookById(book.getBookId()) != null) {
            return false;
        }

        List<Book> books = getAllBooks();

        books.add(book);

        saveBooks(books);

        return true;
    }

    // Find book using ID
    public Book findBookById(String bookId)
            throws DataAccessException {

        for (Book book : getAllBooks()) {

            if (book.getBookId().equalsIgnoreCase(bookId)) {
                return book;
            }
        }

        return null;
    }

    // Search by title, author or ISBN
    public List<Book> searchBooks(String keyword)
            throws DataAccessException {

        List<Book> matches = new ArrayList<>();

        String searchText = (keyword == null)
                ? "" : keyword.trim().toLowerCase();

        for (Book book : getAllBooks()) {

            boolean titleMatches =
                    book.getTitle() != null
                    && book.getTitle().toLowerCase()
                    .contains(searchText);

            boolean authorMatches =
                    book.getAuthor() != null
                    && book.getAuthor().toLowerCase()
                    .contains(searchText);

            boolean isbnMatches =
                    book.getIsbn() != null
                    && book.getIsbn().toLowerCase()
                    .contains(searchText);

            if (titleMatches || authorMatches || isbnMatches) {
                matches.add(book);
            }
        }

        return matches;
    }

    // Update existing book
    public boolean updateBook(Book updatedBook)
            throws DataAccessException {

        if (updatedBook == null) {
            return false;
        }

        List<Book> books = getAllBooks();

        for (int i = 0; i < books.size(); i++) {

            if (books.get(i).getBookId()
                    .equalsIgnoreCase(updatedBook.getBookId())) {

                books.set(i, updatedBook);

                saveBooks(books);

                return true;
            }
        }

        return false;
    }

    // Delete a book
    public boolean deleteBook(String bookId)
            throws DataAccessException {

        List<Book> books = getAllBooks();

        boolean removed = books.removeIf(
                book -> book.getBookId().equalsIgnoreCase(bookId)
        );

        if (removed) {
            saveBooks(books);
        }

        return removed;
    }

    // Save the updated list
    private void saveBooks(List<Book> books)
            throws DataAccessException {

        storage.saveData(
                BUCKET,
                new ArrayList<Book>(books)
        );
    }
}
