
package service;

import dao.BookDAO;
import dao.ReviewDAO;
import exception.DataAccessException;
import model.Book;

import java.util.ArrayList;
import java.util.List;

public class RecommendationService {

    private final BookDAO bookDAO;
    private final ReviewDAO reviewDAO;

    // Constructor
    public RecommendationService() {
        bookDAO = new BookDAO();
        reviewDAO = new ReviewDAO();
    }

    // Get recommended books
    public List<Book> getRecommendedBooks()
            throws DataAccessException {

        List<Book> recommendedBooks = new ArrayList<>();

        List<Book> allBooks = bookDAO.getAllBooks();

        for (Book book : allBooks) {

            double rating =
                    reviewDAO.getAverageRating(book.getBookId());

            // Recommend books with rating 4 or more
            if (rating >= 4.0) {
                recommendedBooks.add(book);
            }
        }

        return recommendedBooks;
    }
}
