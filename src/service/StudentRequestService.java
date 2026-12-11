package service;

import dao.BookDAO;
import dao.LoanDAO;
import dao.ReservationDAO;
import dao.StudentRequestDAO;
import dao.StudentDAO;
import exception.BookNotFoundException;
import exception.BookUnavailableException;
import exception.BorrowLimitExceededException;
import exception.DataAccessException;
import exception.StudentNotFoundException;
import model.Book;
import model.Loan;
import model.Reservation;
import model.Student;
import model.StudentRequest;

import java.util.ArrayList;
import java.util.List;

/** Handles student requests that require administrator approval. */
public class StudentRequestService {

    private final StudentRequestDAO requestDAO;
    private final StudentDAO studentDAO;
    private final BookDAO bookDAO;
    private final LoanDAO loanDAO;
    private final ReservationDAO reservationDAO;
    private final CirculationService circulationService;
    private final ReservationService reservationService;
    private final NotificationService notificationService;

    public StudentRequestService(StudentRequestDAO requestDAO,
                                       StudentDAO studentDAO,
                                       BookDAO bookDAO, LoanDAO loanDAO,
                                       ReservationDAO reservationDAO,
                                       CirculationService circulationService,
                                       ReservationService reservationService) {
        this(requestDAO, studentDAO, bookDAO, loanDAO, reservationDAO,
                circulationService, reservationService, new NotificationService());
    }

    public StudentRequestService(StudentRequestDAO requestDAO,
                                 StudentDAO studentDAO,
                                 BookDAO bookDAO, LoanDAO loanDAO,
                                 ReservationDAO reservationDAO,
                                 CirculationService circulationService,
                                 ReservationService reservationService,
                                 NotificationService notificationService) {
        if (requestDAO == null || studentDAO == null || bookDAO == null
                || loanDAO == null || reservationDAO == null
                || circulationService == null || reservationService == null
                || notificationService == null) {
            throw new IllegalArgumentException("Request services cannot be null.");
        }
        this.requestDAO = requestDAO;
        this.studentDAO = studentDAO;
        this.bookDAO = bookDAO;
        this.loanDAO = loanDAO;
        this.reservationDAO = reservationDAO;
        this.circulationService = circulationService;
        this.reservationService = reservationService;
        this.notificationService = notificationService;
    }

    public StudentRequest submitRequest(String studentId, String type,
                                        String targetId)
            throws DataAccessException {
        Student student = studentDAO.findStudentById(studentId);
        if (student == null) {
            throw new IllegalArgumentException("Student does not exist.");
        }

        if (StudentRequest.BORROW.equals(type)
                || StudentRequest.RESERVE.equals(type)) {
            Book book = bookDAO.findBookById(targetId);
            if (book == null) {
                throw new IllegalArgumentException("Book does not exist.");
            }
        } else if (StudentRequest.RETURN.equals(type)) {
            Loan loan = loanDAO.findLoanById(targetId);
            if (loan == null || !loan.isActive()
                    || !loan.getStudentId().equalsIgnoreCase(studentId)) {
                throw new IllegalArgumentException(
                        "You can request a return only for your active loan.");
            }
        } else if (StudentRequest.CANCEL_RESERVATION.equals(type)) {
            Reservation reservation = reservationDAO.findReservationById(targetId);
            if (reservation == null || !reservation.isPending()
                    || !reservation.getStudentId().equalsIgnoreCase(studentId)) {
                throw new IllegalArgumentException(
                        "You can request cancellation only for your pending reservation.");
            }
        } else {
            throw new IllegalArgumentException("Unsupported student action.");
        }

        for (StudentRequest existing : requestDAO.getAllRequests()) {
            if (existing.isPending()
                    && existing.getStudentId().equalsIgnoreCase(studentId)
                    && existing.getType().equals(type)
                    && existing.getTargetId().equalsIgnoreCase(targetId)) {
                throw new IllegalArgumentException(
                        "You already have a pending request for this action.");
            }
        }

        StudentRequest request = new StudentRequest(studentId, type, targetId);
        if (!requestDAO.saveRequest(request)) {
            throw new DataAccessException("Could not save the student request.");
        }
        notifyStudent(studentId, "STUDENT-REQUEST:" + request.getRequestId()
                + ":PENDING", "Your " + type.toLowerCase().replace('_', ' ')
                + " request has been submitted for admin approval.");
        return request;
    }

    public StudentRequest submitOtherRequest(String studentId, String details)
            throws DataAccessException {
        if (studentDAO.findStudentById(studentId) == null) {
            throw new IllegalArgumentException("Student does not exist.");
        }
        StudentRequest request = new StudentRequest(
                studentId, StudentRequest.OTHER, null, details);
        if (!requestDAO.saveRequest(request)) {
            throw new DataAccessException("Could not save the student request.");
        }
        notifyStudent(studentId, "STUDENT-REQUEST:" + request.getRequestId()
                + ":PENDING", "Your other library request has been submitted"
                + " for admin approval.");
        return request;
    }

    public List<StudentRequest> getAllRequests()
            throws DataAccessException {
        return requestDAO.getAllRequests();
    }

    public List<StudentRequest> getPendingRequests()
            throws DataAccessException {
        List<StudentRequest> pending = new ArrayList<>();
        for (StudentRequest request : requestDAO.getAllRequests()) {
            if (request.isPending()) {
                pending.add(request);
            }
        }
        return pending;
    }

    public List<StudentRequest> getRequestsByStudent(String studentId)
            throws DataAccessException {
        List<StudentRequest> result = new ArrayList<>();
        for (StudentRequest request : requestDAO.getAllRequests()) {
            if (request.getStudentId().equalsIgnoreCase(studentId)) {
                result.add(request);
            }
        }
        return result;
    }

    public boolean cancelRequest(String studentId, String requestId)
            throws DataAccessException {
        StudentRequest request = requestDAO.findById(requestId);
        if (request == null || !request.isPending()
                || !request.getStudentId().equalsIgnoreCase(studentId)) {
            return false;
        }
        request.setStatus(StudentRequest.CANCELLED);
        request.setDecisionNote("Cancelled by student.");
        return requestDAO.updateRequest(request);
    }

    public boolean approveRequest(String requestId, String librarianId)
            throws DataAccessException {
        StudentRequest request = requirePending(requestId);
        String resultMessage;
        try {
            switch (request.getType()) {
                case StudentRequest.BORROW:
                    circulationService.borrowBook(
                            request.getStudentId(), request.getTargetId());
                    resultMessage = "Your borrow request was approved. The book has been issued to you.";
                    break;
                case StudentRequest.RESERVE:
                    reservationService.placeReservation(
                            request.getStudentId(), request.getTargetId());
                    resultMessage = "Your reservation request was approved. You will be notified when a copy is available.";
                    break;
                case StudentRequest.RETURN:
                    circulationService.returnBook(request.getTargetId());
                    resultMessage = "Your book return request was approved.";
                    break;
                case StudentRequest.CANCEL_RESERVATION:
                    if (!reservationService.cancelReservation(request.getTargetId())) {
                        throw new IllegalStateException(
                                "The reservation could not be cancelled.");
                    }
                    resultMessage = "Your reservation cancellation request was approved.";
                    break;
                case StudentRequest.OTHER:
                    resultMessage = "Your library request was approved.";
                    break;
                default:
                    throw new IllegalStateException("Unsupported request type.");
            }
        } catch (BookNotFoundException | BookUnavailableException
                 | BorrowLimitExceededException | StudentNotFoundException e) {
            throw new IllegalStateException(
                    "Request could not be approved: " + e.getMessage(), e);
        }

        request.setStatus(StudentRequest.APPROVED);
        request.setDecisionNote("Approved by " + librarianId + ".");
        if (!requestDAO.updateRequest(request)) {
            throw new DataAccessException("Could not update the request status.");
        }
        notifyStudent(request.getStudentId(),
                "STUDENT-REQUEST:" + request.getRequestId() + ":APPROVED",
                resultMessage);
        return true;
    }

    public boolean rejectRequest(String requestId, String librarianId,
                                 String reason) throws DataAccessException {
        StudentRequest request = requirePending(requestId);
        request.setStatus(StudentRequest.REJECTED);
        String note = reason == null || reason.trim().isEmpty()
                ? "Rejected by " + librarianId + "."
                : "Rejected by " + librarianId + ": " + reason.trim();
        request.setDecisionNote(note);
        if (!requestDAO.updateRequest(request)) {
            throw new DataAccessException("Could not update the request status.");
        }
        notifyStudent(request.getStudentId(),
                "STUDENT-REQUEST:" + request.getRequestId() + ":REJECTED",
                "Your student request was rejected. " + request.getDecisionNote());
        return true;
    }

    private void notifyStudent(String studentId, String referenceId, String message) {
        try {
            notificationService.sendNotificationOnce(studentId, referenceId, message);
        } catch (DataAccessException e) {
            System.err.println("Could not save student notification: " + e.getMessage());
        }
    }

    private StudentRequest requirePending(String requestId)
            throws DataAccessException {
        StudentRequest request = requestDAO.findById(requestId);
        if (request == null || !request.isPending()) {
            throw new IllegalArgumentException("Pending request not found.");
        }
        return request;
    }
}
