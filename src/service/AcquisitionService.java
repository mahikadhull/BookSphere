package service;

import dao.AcquisitionDAO;
import dao.BookDAO;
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

    public AcquisitionService() {
        this(new AcquisitionDAO(), new BookDAO(), new AuditService());
    }

    public AcquisitionService(AcquisitionDAO acquisitionDAO, BookDAO bookDAO,
                              AuditService auditService) {
        this.acquisitionDAO = acquisitionDAO;
        this.bookDAO = bookDAO;
        this.auditService = auditService;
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
        return true;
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
