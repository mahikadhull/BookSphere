package model;

import java.io.Serializable;
import java.time.LocalDate;
import java.util.UUID;

/** Represents a request to purchase/add copies of a book to the library. */
public class AcquisitionRequest implements Serializable {
    private static final long serialVersionUID = 1L;

    public static final String PENDING = "PENDING";
    public static final String APPROVED = "APPROVED";
    public static final String REJECTED = "REJECTED";

    private String requestId;
    private String title;
    private String author;
    private String isbn;
    private String publisher;
    private int publicationYear;
    private String category;
    private String shelfLocation;
    private int quantity;
    private String requestedBy;
    private LocalDate requestDate;
    private String status;
    private String remarks;

    public AcquisitionRequest(String title, String author, String isbn,
            String publisher, int publicationYear, String category,
            String shelfLocation, int quantity, String requestedBy) {
        this("AR-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(),
             title, author, isbn, publisher, publicationYear, category,
             shelfLocation, quantity, requestedBy, LocalDate.now(), PENDING, "");
    }

    public AcquisitionRequest(String requestId, String title, String author,
            String isbn, String publisher, int publicationYear,
            String category, String shelfLocation, int quantity,
            String requestedBy, LocalDate requestDate, String status,
            String remarks) {
        if (isBlank(title) || isBlank(author) || quantity <= 0) {
            throw new IllegalArgumentException("Title, author and a positive quantity are required.");
        }
        this.requestId = requestId;
        this.title = title;
        this.author = author;
        this.isbn = isbn;
        this.publisher = publisher;
        this.publicationYear = publicationYear;
        this.category = category;
        this.shelfLocation = shelfLocation;
        this.quantity = quantity;
        this.requestedBy = requestedBy;
        this.requestDate = requestDate == null ? LocalDate.now() : requestDate;
        this.status = status == null ? PENDING : status;
        this.remarks = remarks == null ? "" : remarks;
    }

    private static boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }

    public String getRequestId() { return requestId; }
    public String getTitle() { return title; }
    public String getAuthor() { return author; }
    public String getIsbn() { return isbn; }
    public String getPublisher() { return publisher; }
    public int getPublicationYear() { return publicationYear; }
    public String getCategory() { return category; }
    public String getShelfLocation() { return shelfLocation; }
    public int getQuantity() { return quantity; }
    public String getRequestedBy() { return requestedBy; }
    public LocalDate getRequestDate() { return requestDate; }
    public String getStatus() { return status; }
    public String getRemarks() { return remarks; }

    public void setStatus(String status) {
        if (!PENDING.equals(status) && !APPROVED.equals(status) && !REJECTED.equals(status)) {
            throw new IllegalArgumentException("Status must be PENDING, APPROVED or REJECTED.");
        }
        this.status = status;
    }
    public void setRemarks(String remarks) { this.remarks = remarks == null ? "" : remarks; }

    @Override
    public String toString() {
        return "Request ID: " + requestId + "\nTitle: " + title
                + "\nAuthor: " + author + "\nISBN: " + isbn
                + "\nPublisher: " + publisher + "\nYear: " + publicationYear
                + "\nCategory: " + category + "\nShelf: " + shelfLocation
                + "\nQuantity: " + quantity + "\nRequested By: " + requestedBy
                + "\nRequest Date: " + requestDate + "\nStatus: " + status
                + "\nRemarks: " + remarks;
    }
}
