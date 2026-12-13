package service;

import dao.BookDAO;
import dao.JdbcStorageDAO;
import dao.ReservationDAO;
import exception.DataAccessException;
import model.Book;
import model.BookCopy;
import model.AcquisitionRequest;
import model.Fine;
import model.Loan;
import model.Notification;
import model.Reservation;
import model.StudentRequest;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/** Creates, retrieves and updates persisted user notifications. */
public class NotificationService {

    private static final String BUCKET = "notifications";
    private static final String EVENTS_BUCKET = "notification_events";

    private final JdbcStorageDAO storage;

    public NotificationService() {
        this(new JdbcStorageDAO());
    }

    public NotificationService(JdbcStorageDAO storage) {
        if (storage == null) {
            throw new IllegalArgumentException("Storage cannot be null.");
        }
        this.storage = storage;
    }

    /** Creates and saves a notification for a user. */
    public Notification sendNotification(String userId, String message)
            throws DataAccessException {
        Notification notification = new Notification(userId, message);
        List<Notification> notifications = getAllNotifications();
        notifications.add(notification);
        saveNotifications(notifications);
        return notification;
    }

    /** Saves a notification once for the same user and event reference. */
    public Notification sendNotificationOnce(String userId, String referenceId,
                                             String message)
            throws DataAccessException {
        requireUserId(userId);
        requireNotificationId(referenceId);
        List<String> sentReferences = getSentReferences();
        for (String sentReference : sentReferences) {
            if (referenceId.equalsIgnoreCase(sentReference)) {
                for (Notification oldNotification : getAllNotifications()) {
                    if (referenceId.equalsIgnoreCase(oldNotification.getReferenceId())
                            && oldNotification.getUserId().equalsIgnoreCase(userId.trim())) {
                        return oldNotification;
                    }
                }
                return null;
            }
        }
        for (Notification notification : getAllNotifications()) {
            if (notification.getUserId().equalsIgnoreCase(userId.trim())
                    && referenceId.equalsIgnoreCase(notification.getReferenceId())) {
                sentReferences.add(referenceId);
                storage.saveData(EVENTS_BUCKET,
                        new ArrayList<>(sentReferences));
                return notification;
            }
        }

        Notification notification = new Notification(userId, message, referenceId);
        List<Notification> notifications = getAllNotifications();
        notifications.add(notification);
        saveNotifications(notifications);
        sentReferences.add(referenceId);
        storage.saveData(EVENTS_BUCKET, new ArrayList<>(sentReferences));
        return notification;
    }

    /** Sends one private alert to the student who owes an overdue fine. */
    public void notifyFineIssued(Fine fine) throws DataAccessException {
        if (fine == null || !fine.isUnpaid()) {
            return;
        }
        sendNotificationOnce(fine.getStudentId(), "FINE:" + fine.getFineId(),
                "An overdue fine has been issued for loan " + fine.getLoanId()
                + ". Fine ID: " + fine.getFineId() + ". Amount: Rs. "
                + String.format("%.2f", fine.getAmount())
                + ". Sign in to view or pay the fine.");
    }

    /** Creates a reminder when a student's active loan is due today or tomorrow. */
    public void notifyDueSoon(String userId, List<Loan> activeLoans)
            throws DataAccessException {
        LocalDate today = LocalDate.now();
        for (Loan loan : activeLoans) {
            if (loan == null || !loan.isActive() || loan.getDueDate() == null) {
                continue;
            }
            long daysLeft = ChronoUnit.DAYS.between(today, loan.getDueDate());
            if (daysLeft >= 0 && daysLeft <= 1) {
                String dueText = daysLeft == 0 ? "today" : "tomorrow";
                sendNotificationOnce(userId,
                        "DUE:" + loan.getLoanId() + ":" + loan.getDueDate(),
                        "Your loan " + loan.getLoanId() + " is due " + dueText
                        + " (" + loan.getDueDate() + "). Please return the book.");
            }
        }
    }

    /** Recreates a missing notification from a student's saved request status. */
    public void notifyStudentRequestStatus(StudentRequest request)
            throws DataAccessException {
        if (request == null) {
            return;
        }
        String status = request.getStatus();
        String message;
        if (StudentRequest.PENDING.equalsIgnoreCase(status)) {
            message = "Your " + request.getType().toLowerCase().replace('_', ' ')
                    + " request is waiting for admin approval.";
        } else if (StudentRequest.APPROVED.equalsIgnoreCase(status)) {
            message = approvedRequestMessage(request);
        } else if (StudentRequest.REJECTED.equalsIgnoreCase(status)) {
            message = "Your student request was rejected. "
                    + request.getDecisionNote();
        } else {
            return;
        }
        sendNotificationOnce(request.getStudentId(),
                "STUDENT-REQUEST:" + request.getRequestId() + ":" + status,
                message);
    }

    /** Recreates a missing notification from a saved acquisition status. */
    public void notifyAcquisitionStatus(AcquisitionRequest request)
            throws DataAccessException {
        if (request == null || request.getRequestedBy() == null
                || request.getRequestedBy().trim().isEmpty()) {
            return;
        }
        String status = request.getStatus();
        String message;
        if (AcquisitionRequest.PENDING.equalsIgnoreCase(status)) {
            message = "Your acquisition request for '" + request.getTitle()
                    + "' is waiting for admin approval.";
        } else if (AcquisitionRequest.APPROVED.equalsIgnoreCase(status)) {
            message = "Your acquisition request for '" + request.getTitle()
                    + "' was approved. " + request.getRemarks();
        } else if (AcquisitionRequest.REJECTED.equalsIgnoreCase(status)) {
            message = "Your acquisition request for '" + request.getTitle()
                    + "' was rejected. " + request.getRemarks();
        } else {
            return;
        }
        sendNotificationOnce(request.getRequestedBy(),
                "ACQUISITION:" + request.getRequestId() + ":" + status,
                message);
    }

    private String approvedRequestMessage(StudentRequest request) {
        switch (request.getType()) {
            case StudentRequest.BORROW:
                return "Your borrow request was approved. The book has been issued to you.";
            case StudentRequest.RESERVE:
                return "Your reservation request was approved. You will be notified when a copy is available.";
            case StudentRequest.RETURN:
                return "Your book return request was approved.";
            case StudentRequest.CANCEL_RESERVATION:
                return "Your reservation cancellation request was approved.";
            default:
                return "Your library request was approved.";
        }
    }

    /** Notifies the first waiting student when a copy becomes available. */
    public void notifyReservationAvailability(String bookId, BookDAO bookDAO,
                                               ReservationDAO reservationDAO)
            throws DataAccessException {
        Book book = bookDAO.findBookById(bookId);
        if (book == null) {
            return;
        }
        List<Reservation> pending =
                reservationDAO.findPendingReservationsByBook(bookId);
        if (pending.isEmpty()) {
            return;
        }

        boolean copyAvailable = false;
        for (BookCopy copy : book.getCopies()) {
            if (copy.isAvailable()
                    || BookCopy.RESERVED.equalsIgnoreCase(copy.getStatus())) {
                copyAvailable = true;
                break;
            }
        }
        if (!copyAvailable) {
            return;
        }

        Reservation first = pending.get(0);
        sendNotificationOnce(first.getStudentId(),
                "RESERVATION-AVAILABLE:" + first.getReservationId(),
                "A copy of '" + book.getTitle()
                + "' is available for your reservation. Please submit a borrow request.");
    }

    /** Returns every saved notification. */
    public List<Notification> getAllNotifications()
            throws DataAccessException {
        if (!storage.bucketExists(BUCKET)) {
            return new ArrayList<>();
        }

        List<?> saved = storage.loadData(BUCKET, List.class);
        List<Notification> notifications = new ArrayList<>();
        for (Object item : saved) {
            if (item instanceof Notification) {
                notifications.add((Notification) item);
            }
        }
        return notifications;
    }

    /** Returns notifications for a user, newest first. */
    public List<Notification> getNotificationsForUser(String userId)
            throws DataAccessException {
        requireUserId(userId);
        List<Notification> result = new ArrayList<>();
        for (Notification notification : getAllNotifications()) {
            if (notification.getUserId().equalsIgnoreCase(userId.trim())) {
                result.add(notification);
            }
        }
        Collections.sort(result, new Comparator<Notification>() {
            @Override
            public int compare(Notification first, Notification second) {
                return second.getCreatedAt().compareTo(first.getCreatedAt());
            }
        });
        return result;
    }

    /** Returns only unread notifications for a user, newest first. */
    public List<Notification> getUnreadNotifications(String userId)
            throws DataAccessException {
        List<Notification> result = new ArrayList<>();
        for (Notification notification : getNotificationsForUser(userId)) {
            if (!notification.isRead()) {
                result.add(notification);
            }
        }
        return result;
    }

    /** Marks one of the user's notifications as read. */
    public boolean markAsRead(String userId, String notificationId)
            throws DataAccessException {
        requireUserId(userId);
        requireNotificationId(notificationId);
        List<Notification> notifications = getAllNotifications();
        for (Notification notification : notifications) {
            if (notification.getUserId().equalsIgnoreCase(userId.trim())
                    && notification.getNotificationId()
                            .equalsIgnoreCase(notificationId.trim())) {
                if (!notification.isRead()) {
                    notification.markAsRead();
                    saveNotifications(notifications);
                }
                return true;
            }
        }
        return false;
    }

    /** Marks every notification for a user as read. Returns how many changed. */
    public int markAllAsRead(String userId) throws DataAccessException {
        requireUserId(userId);
        List<Notification> notifications = getAllNotifications();
        int updated = 0;
        for (Notification notification : notifications) {
            if (notification.getUserId().equalsIgnoreCase(userId.trim())
                    && !notification.isRead()) {
                notification.markAsRead();
                updated++;
            }
        }
        if (updated > 0) {
            saveNotifications(notifications);
        }
        return updated;
    }

    /** Deletes all notifications belonging to one user. */
    public int clearAllNotifications(String userId) throws DataAccessException {
        requireUserId(userId);
        List<Notification> notifications = getAllNotifications();
        int oldSize = notifications.size();
        notifications.removeIf(notification ->
                notification.getUserId().equalsIgnoreCase(userId.trim()));
        int deleted = oldSize - notifications.size();
        if (deleted > 0) {
            saveNotifications(notifications);
        }
        return deleted;
    }

    /** Deletes one of the user's notifications. */
    public boolean deleteNotification(String userId, String notificationId)
            throws DataAccessException {
        requireUserId(userId);
        requireNotificationId(notificationId);
        List<Notification> notifications = getAllNotifications();
        for (int i = 0; i < notifications.size(); i++) {
            Notification notification = notifications.get(i);
            if (notification.getUserId().equalsIgnoreCase(userId.trim())
                    && notification.getNotificationId()
                            .equalsIgnoreCase(notificationId.trim())) {
                notifications.remove(i);
                saveNotifications(notifications);
                return true;
            }
        }
        return false;
    }

    private void saveNotifications(List<Notification> notifications)
            throws DataAccessException {
        storage.saveData(BUCKET, new ArrayList<>(notifications));
    }

    private List<String> getSentReferences() throws DataAccessException {
        if (!storage.bucketExists(EVENTS_BUCKET)) {
            return new ArrayList<>();
        }
        List<?> saved = storage.loadData(EVENTS_BUCKET, List.class);
        List<String> references = new ArrayList<>();
        for (Object item : saved) {
            if (item instanceof String) {
                references.add((String) item);
            }
        }
        return references;
    }

    private void requireUserId(String userId) {
        if (userId == null || userId.trim().isEmpty()) {
            throw new IllegalArgumentException("User ID is required.");
        }
    }

    private void requireNotificationId(String notificationId) {
        if (notificationId == null || notificationId.trim().isEmpty()) {
            throw new IllegalArgumentException("Notification ID is required.");
        }
    }
}
