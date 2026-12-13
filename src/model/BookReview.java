
package model;

public class BookReview  {


    private String reviewId;
    private String bookId;
    private String studentName;
    private int rating;
    private String comment;

    public BookReview(String reviewId, String bookId,
                      String studentName, int rating, String comment) {

        if (rating < 1 || rating > 5) {
            throw new IllegalArgumentException("Rating must be between 1 and 5.");
        }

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
        if (rating < 1 || rating > 5) {
            throw new IllegalArgumentException("Rating must be between 1 and 5.");
        }
        this.rating = rating;
    }

    public void setComment(String comment) {
        this.comment = comment;
    }

    @Override
    public String toString() {
        return "Review ID: " + reviewId
                + "\nBook ID: " + bookId
                + "\nStudent: " + studentName
                + "\nRating: " + rating + "/5"
                + "\nComment: " + comment;
    }
}
