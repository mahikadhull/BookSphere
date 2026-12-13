
package service;

import dao.BookDAO;
import dao.ReviewDAO;
import exception.DataAccessException;
import model.BookReview;

import java.util.List;
import java.util.UUID;

public class BookReviewService {

    private final ReviewDAO reviewDAO;
    private final BookDAO bookDAO;

    // Constructor
    public BookReviewService() {
        this(new ReviewDAO(), new BookDAO());
    }

    public BookReviewService(ReviewDAO reviewDAO, BookDAO bookDAO) {
        if (reviewDAO == null || bookDAO == null) {
            throw new IllegalArgumentException("Review storage cannot be null.");
        }
        this.reviewDAO = reviewDAO;
        this.bookDAO = bookDAO;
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

        if (review.getReviewId() == null || review.getReviewId().trim().isEmpty()
                || review.getStudentName() == null
                || review.getStudentName().trim().isEmpty()
                || review.getComment() == null || review.getComment().trim().isEmpty()) {
            throw new IllegalArgumentException(
                    "Review ID, student name and comment are required.");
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

    public BookReview createReview(String bookId, String studentName,
                                   int rating, String comment)
            throws DataAccessException {
        BookReview review = new BookReview(
                "REV-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(),
                bookId, studentName, rating, comment);
        if (!addReview(review)) {
            throw new DataAccessException("Could not save the book review.");
        }
        return review;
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
