
package dao;

import exception.DataAccessException;
import model.BookReview;

import java.util.ArrayList;
import java.util.List;

public class ReviewDAO {

    private static final String BUCKET = "reviews";

    private final JdbcStorageDAO storage;

    // Constructor
    public ReviewDAO() {
        storage = new JdbcStorageDAO();
    }

    // Get all reviews
    public List<BookReview> getAllReviews()
            throws DataAccessException {

        if (!storage.bucketExists(BUCKET)) {
            return new ArrayList<>();
        }

        List<?> savedReviews =
                storage.loadData(BUCKET, List.class);

        List<BookReview> reviews = new ArrayList<>();

        for (Object item : savedReviews) {

            if (!(item instanceof BookReview)) {
                throw new DataAccessException(
                        "Invalid review record.");
            }

            reviews.add((BookReview) item);
        }

        return reviews;
    }

    // Add a new review
    public boolean addReview(BookReview review)
            throws DataAccessException {

        if (review == null) {
            return false;
        }

        List<BookReview> reviews = getAllReviews();

        // Check duplicate review ID
        for (BookReview oldReview : reviews) {

            if (oldReview.getReviewId() != null
                    && oldReview.getReviewId().equalsIgnoreCase(
                            review.getReviewId())) {
                return false;
            }
        }

        reviews.add(review);

        storage.saveData(
                BUCKET,
                new ArrayList<BookReview>(reviews)
        );

        return true;
    }

    // Get reviews by book ID
    public List<BookReview> getReviewsByBookId(String bookId)
            throws DataAccessException {

        List<BookReview> result = new ArrayList<>();

        for (BookReview review : getAllReviews()) {

            if (review.getBookId() != null
                    && review.getBookId().equalsIgnoreCase(bookId)) {

                result.add(review);
            }
        }

        return result;
    }

    // Calculate average rating
    public double getAverageRating(String bookId)
            throws DataAccessException {

        List<BookReview> reviews =
                getReviewsByBookId(bookId);

        if (reviews.isEmpty()) {
            return 0;
        }

        int total = 0;

        for (BookReview review : reviews) {
            total = total + review.getRating();
        }

        return (double) total / reviews.size();
    }
}
