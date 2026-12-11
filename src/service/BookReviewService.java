
package service;

import dao.BookDAO;
import dao.ReviewDAO;
import exception.DataAccessException;
import model.BookReview;

import java.util.List;

public class BookReviewService {

    private final ReviewDAO reviewDAO;
    private final BookDAO bookDAO;

    // Constructor
    public BookReviewService() {
        reviewDAO = new ReviewDAO();
        bookDAO = new BookDAO();
    }

    // Add a new review
    public boolean addReview(BookReview review)
            throws DataAccessException {

        if (review == null) {
            throw new IllegalArgumentException(
                    "Review cannot be empty.");
        }

        if (review.getRating() < 1 || review.getRating() > 5) {
            throw new IllegalArgumentException(
                    "Rating must be between 1 and 5.");
        }

        if (review.getBookId() == null
                || review.getBookId().trim().isEmpty()) {
            throw new IllegalArgumentException(
                    "Book ID is required.");
        }

        // Check whether book exists
        if (bookDAO.findBookById(review.getBookId()) == null) {
            throw new IllegalArgumentException(
                    "Book does not exist.");
        }

        return reviewDAO.addReview(review);
    }

    // View all reviews
    public List<BookReview> getAllReviews()
            throws DataAccessException {

        return reviewDAO.getAllReviews();
    }

    // View reviews of a particular book
    public List<BookReview> getBookReviews(String bookId)
            throws DataAccessException {

        return reviewDAO.getReviewsByBookId(bookId);
    }

    // Get average rating
    public double getAverageRating(String bookId)
            throws DataAccessException {

        return reviewDAO.getAverageRating(bookId);
    }
}
