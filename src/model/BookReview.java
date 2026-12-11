
package model;

import java.io.Serializable;

public class BookReview implements Serializable {

    private static final long serialVersionUID = 1L;

    private String reviewId;
    private String bookId;
    private String studentName;
    private int rating;
    private String comment;

    public BookReview(String reviewId, String bookId,
                      String studentName, int rating, String comment) {

        this.reviewId = reviewId;
        this.bookId = bookId;
        this.studentName = studentName;
        this.rating = rating;
        this.comment = comment;
    }

    public String getReviewId() {
        return reviewId;
    }

    public String getBookId() {
        return bookId;
    }

    public String getStudentName() {
        return studentName;
    }

    public int getRating() {
        return rating;
    }

    public String getComment() {
        return comment;
    }

    public void setRating(int rating) {
        this.rating = rating;
    }

    public void setComment(String comment) {
        this.comment = comment;
    }

    @Override
    public String toString() {
        return "Review ID: " + reviewId
                + ", Book ID: " + bookId
                + ", Student: " + studentName
                + ", Rating: " + rating + "/5"
                + ", Comment: " + comment;
    }
}
