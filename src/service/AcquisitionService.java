package service;

import dao.AcquisitionDAO;
import dao.BookDAO;
import dao.ReservationDAO;
import exception.DataAccessException;
import model.AcquisitionRequest;
import model.Book;
import model.BookCopy;
import model.Category;
import model.ShelfLocation;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class AcquisitionService {
    private final AcquisitionDAO acquisitionDAO;
    private final BookDAO bookDAO;
    private final AuditService auditService;
    private final ReservationDAO reservationDAO;
    private final NotificationService notificationService;

    public AcquisitionService() {
        this(new AcquisitionDAO(), new BookDAO(), new AuditService(),
                new ReservationDAO(), new NotificationService());
    }

    public AcquisitionService(AcquisitionDAO acquisitionDAO, BookDAO bookDAO,
                              AuditService auditService) {
        this(acquisitionDAO, bookDAO, auditService, new ReservationDAO(),
                new NotificationService());
    }

    public AcquisitionService(AcquisitionDAO acquisitionDAO, BookDAO bookDAO,
                              AuditService auditService,
                              ReservationDAO reservationDAO,
                              NotificationService notificationService) {
        if (acquisitionDAO == null || bookDAO == null || auditService == null
                || reservationDAO == null || notificationService == null) {
            throw new IllegalArgumentException("Request services cannot be null.");
        }
        this.acquisitionDAO = acquisitionDAO;
        this.bookDAO = bookDAO;
        this.auditService = auditService;
        this.reservationDAO = reservationDAO;
        this.notificationService = notificationService;
    }

    public AcquisitionRequest submitRequest(AcquisitionRequest request)
            throws DataAccessException {
        if (request == null) throw new IllegalArgumentException("Request cannot be null.");
        if (!acquisitionDAO.saveRequest(request))
            throw new IllegalArgumentException("Request already exists.");
        try {
            auditService.log(request.getRequestedBy(), "SUBMIT", "ACQUISITION",
                    request.getRequestId(), "Submitted acquisition request for " + request.getTitle());
        } catch (DataAccessException e) {
            try {
                if (!acquisitionDAO.deleteRequest(request.getRequestId())) {
                    throw new DataAccessException("Could not remove the unsaved request.");
                }
            } catch (DataAccessException rollbackFailure) {
                e.addSuppressed(rollbackFailure);
            }
            throw e;
        }
        notifyRequester(request, AcquisitionRequest.PENDING,
                "Your acquisition request for '" + request.getTitle()
                + "' has been submitted for admin approval.");
        return request;
    }

    public List<AcquisitionRequest> getAllRequests() throws DataAccessException {
        return acquisitionDAO.getAllRequests();
    }

    public List<AcquisitionRequest> getPendingRequests() throws DataAccessException {
        return acquisitionDAO.findByStatus(AcquisitionRequest.PENDING);
    }

    public AcquisitionRequest getRequest(String requestId) throws DataAccessException {
        return acquisitionDAO.findById(requestId);
    }

    /** Approves a request and adds the requested number of copies to inventory. */
    public boolean approveRequest(String requestId, String librarianId)
            throws DataAccessException {
        AcquisitionRequest request = requirePending(requestId);
        String previousRemarks = request.getRemarks();
        Book book = findMatchingBook(request);
        boolean newBook = book == null;
        List<BookCopy> previousCopies = newBook
                ? null : new ArrayList<>(book.getCopies());
        if (book == null) {
            String bookId = "BK-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
            Category category = new Category("CAT-" + bookId,
                    safe(request.getCategory(), "Uncategorised"), "");
            ShelfLocation location = new ShelfLocation("LOC-" + bookId,
                    safe(request.getShelfLocation(), "N/A"), "N/A", "N/A");
            book = new Book(bookId, request.getTitle(), request.getAuthor(),
                    safe(request.getIsbn(), bookId), safe(request.getPublisher(), "N/A"),
                    request.getPublicationYear(), category, location);
            for (int i = 1; i <= request.getQuantity(); i++)
                book.addCopy(new BookCopy(bookId + "-C" + i));
            if (!bookDAO.addBook(book))
                throw new DataAccessException("Could not add the acquired book.");
        } else {
            int next = book.getTotalCopies() + 1;
            for (int i = 0; i < request.getQuantity(); i++)
                book.addCopy(new BookCopy(book.getBookId() + "-C" + (next + i)));
            if (!bookDAO.updateBook(book))
                throw new DataAccessException("Could not update book inventory.");
        }
        request.setStatus(AcquisitionRequest.APPROVED);
        request.setRemarks("Approved by " + librarianId + "; book ID: " + book.getBookId());
        if (!acquisitionDAO.updateRequest(request)) {
            DataAccessException failure = new DataAccessException(
                    "Could not update acquisition request.");
            try {
                restoreInventory(book, newBook, previousCopies);
            } catch (DataAccessException rollbackFailure) {
                failure.addSuppressed(rollbackFailure);
            }
            throw failure;
        }
        try {
            auditService.log(librarianId, "APPROVE", "ACQUISITION", requestId,
                    "Approved; added " + request.getQuantity() + " copies of " + book.getTitle());
        } catch (DataAccessException e) {
            request.setStatus(AcquisitionRequest.PENDING);
            request.setRemarks(previousRemarks);
            try {
                if (!acquisitionDAO.updateRequest(request)) {
                    throw new DataAccessException("Could not restore acquisition request.");
                }
            } catch (DataAccessException rollbackFailure) {
                e.addSuppressed(rollbackFailure);
            }
            try {
                restoreInventory(book, newBook, previousCopies);
            } catch (DataAccessException rollbackFailure) {
                e.addSuppressed(rollbackFailure);
            }
            throw e;
        }
        notifyRequester(request, "APPROVED",
                "Your acquisition request for '" + request.getTitle()
                + "' was approved and the book was added to the catalog.");
        if (!newBook) {
            notifyReservationAvailability(book.getBookId());
        }
        return true;
    }

    public boolean rejectRequest(String requestId, String librarianId, String reason)
            throws DataAccessException {
        AcquisitionRequest request = requirePending(requestId);
        String previousRemarks = request.getRemarks();
        request.setStatus(AcquisitionRequest.REJECTED);
        request.setRemarks(reason);
        if (!acquisitionDAO.updateRequest(request)) {
            throw new DataAccessException("Could not update acquisition request.");
        }
        try {
            auditService.log(librarianId, "REJECT", "ACQUISITION", requestId,
                    "Rejected: " + safe(reason, "No reason provided"));
        } catch (DataAccessException e) {
            request.setStatus(AcquisitionRequest.PENDING);
            request.setRemarks(previousRemarks);
            try {
                if (!acquisitionDAO.updateRequest(request)) {
                    throw new DataAccessException("Could not restore acquisition request.");
                }
            } catch (DataAccessException rollbackFailure) {
                e.addSuppressed(rollbackFailure);
            }
            throw e;
        }
        notifyRequester(request, "REJECTED",
                "Your acquisition request for '" + request.getTitle()
                + "' was rejected. " + safe(reason, ""));
        return true;
    }

    private void notifyRequester(AcquisitionRequest request, String result,
                                 String message) {
        if (request.getRequestedBy() == null
                || request.getRequestedBy().trim().isEmpty()) {
            return;
        }
        try {
            notificationService.sendNotificationOnce(request.getRequestedBy(),
                    "ACQUISITION:" + request.getRequestId() + ":" + result, message);
        } catch (DataAccessException e) {
            System.err.println("Could not save acquisition notification: " + e.getMessage());
        }
    }

    private void notifyReservationAvailability(String bookId) {
        try {
            notificationService.notifyReservationAvailability(
                    bookId, bookDAO, reservationDAO);
        } catch (DataAccessException e) {
            System.err.println("Could not save reservation notification: " + e.getMessage());
        }
    }

    private AcquisitionRequest requirePending(String id) throws DataAccessException {
        AcquisitionRequest request = acquisitionDAO.findById(id);
        if (request == null) throw new IllegalArgumentException("Acquisition request not found: " + id);
        if (!AcquisitionRequest.PENDING.equalsIgnoreCase(request.getStatus()))
            throw new IllegalStateException("Only pending requests can be processed.");
        return request;
    }

    private Book findMatchingBook(AcquisitionRequest request) throws DataAccessException {
        if (request.getIsbn() != null && !request.getIsbn().trim().isEmpty()) {
            for (Book book : bookDAO.getAllBooks())
                if (request.getIsbn().equalsIgnoreCase(book.getIsbn())) return book;
        }
        return null;
    }

    private void restoreInventory(Book book, boolean newBook,
                                  List<BookCopy> previousCopies)
            throws DataAccessException {
        if (newBook) {
            if (!bookDAO.deleteBook(book.getBookId())) {
                throw new DataAccessException("Could not remove the unapproved book.");
            }
        } else {
            book.setCopies(previousCopies);
            if (!bookDAO.updateBook(book)) {
                throw new DataAccessException("Could not restore book inventory.");
            }
        }
    }

    private String safe(String value, String fallback) {
        return value == null || value.trim().isEmpty() ? fallback : value.trim();
    }
}
