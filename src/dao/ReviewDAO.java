
package dao;

import exception.DataAccessException;
import model.BookReview;

import java.util.ArrayList;
import java.util.List;

public class ReviewDAO {

    private static final String FILE_NAME = "reviews.dat";

    private final FileStorageDAO fileStorageDAO;

    // Constructor
    public ReviewDAO() {
        fileStorageDAO = new FileStorageDAO();
    }

    // Get all reviews
    public List<BookReview> getAllReviews()
            throws DataAccessException {

        if (!fileStorageDAO.fileExists(FILE_NAME)) {
            return new ArrayList<>();
        }

        List<?> savedReviews =
                fileStorageDAO.loadData(FILE_NAME, List.class);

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

        // Save reviews in file
        fileStorageDAO.saveData(
                FILE_NAME,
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
