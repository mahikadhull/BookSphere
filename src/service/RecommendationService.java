
package service;

import dao.BookDAO;
import dao.LoanDAO;
import dao.ReviewDAO;
import exception.DataAccessException;
import model.Book;
import model.BookReview;
import model.Loan;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class RecommendationService {

    private final BookDAO bookDAO;
    private final ReviewDAO reviewDAO;
    private final LoanDAO loanDAO;

    // Constructor
    public RecommendationService() {
        this(new BookDAO(), new ReviewDAO(), new LoanDAO());
    }

    public RecommendationService(BookDAO bookDAO, ReviewDAO reviewDAO,
                                 LoanDAO loanDAO) {
        if (bookDAO == null || reviewDAO == null || loanDAO == null) {
            throw new IllegalArgumentException("Recommendation storage cannot be null.");
        }
        this.bookDAO = bookDAO;
        this.reviewDAO = reviewDAO;
        this.loanDAO = loanDAO;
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

    public List<Book> getRecommendedBooksForStudent(String studentId,
                                                     String studentName)
            throws DataAccessException {
        if (studentId == null || studentId.trim().isEmpty()) {
            throw new IllegalArgumentException("Student ID is required.");
        }

        Map<String, Integer> categoryScores = new HashMap<>();
        Set<String> borrowedBookIds = new HashSet<>();
        for (Loan loan : loanDAO.findLoansByStudent(studentId.trim())) {
            if (loan.getBookId() == null) {
                continue;
            }
            borrowedBookIds.add(loan.getBookId().toLowerCase());
            Book borrowedBook = bookDAO.findBookById(loan.getBookId());
            if (borrowedBook != null) {
                addCategoryScore(categoryScores, borrowedBook, 2);
            }
        }

        if (studentName != null && !studentName.trim().isEmpty()) {
            for (BookReview review : reviewDAO.getAllReviews()) {
                if (review.getStudentName() != null
                        && review.getStudentName().equalsIgnoreCase(studentName.trim())
                        && review.getRating() >= 4) {
                    Book reviewedBook = bookDAO.findBookById(review.getBookId());
                    if (reviewedBook != null) {
                        addCategoryScore(categoryScores, reviewedBook,
                                review.getRating());
                    }
                }
            }
        }

        List<Book> allBooks = bookDAO.getAllBooks();
        List<Book> recommendations = new ArrayList<>();
        for (Book book : allBooks) {
            if (book.getBookId() != null
                    && !borrowedBookIds.contains(book.getBookId().toLowerCase())
                    && (categoryScores.isEmpty()
                    || hasPreferredCategory(book, categoryScores))) {
                recommendations.add(book);
            }
        }

        // Fall back to other books if there are no titles in the preferred categories.
        if (recommendations.isEmpty() && !categoryScores.isEmpty()) {
            for (Book book : allBooks) {
                if (book.getBookId() != null
                        && !borrowedBookIds.contains(book.getBookId().toLowerCase())) {
                    recommendations.add(book);
                }
            }
        }

        final Map<String, Integer> bookScores = new HashMap<>();
        for (Book book : recommendations) {
            int score = getCategoryScore(book, categoryScores) * 10
                    + (int) Math.round(reviewDAO.getAverageRating(book.getBookId()) * 2);
            bookScores.put(book.getBookId().toLowerCase(), score);
        }
        Collections.sort(recommendations, new Comparator<Book>() {
            @Override
            public int compare(Book first, Book second) {
                return Integer.compare(
                        bookScores.get(second.getBookId().toLowerCase()),
                        bookScores.get(first.getBookId().toLowerCase()));
            }
        });
        if (recommendations.size() > 5) {
            return new ArrayList<>(recommendations.subList(0, 5));
        }
        return recommendations;
    }

    private boolean hasPreferredCategory(Book book,
                                         Map<String, Integer> categoryScores) {
        return getCategoryScore(book, categoryScores) > 0;
    }

    private int getCategoryScore(Book book,
                                 Map<String, Integer> categoryScores) {
        if (book.getCategory() == null
                || book.getCategory().getCategoryName() == null) {
            return 0;
        }
        return categoryScores.getOrDefault(
                book.getCategory().getCategoryName().trim().toLowerCase(), 0);
    }

    private void addCategoryScore(Map<String, Integer> scores, Book book,
                                  int points) {
        if (book.getCategory() == null
                || book.getCategory().getCategoryName() == null) {
            return;
        }
        String category = book.getCategory().getCategoryName()
                .trim().toLowerCase();
        if (!category.isEmpty()) {
            scores.put(category, scores.getOrDefault(category, 0) + points);
        }
    }
}
