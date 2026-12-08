package service;

import dao.FileStorageDAO;
import exception.DataAccessException;
import model.Notification;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/** Creates, retrieves and updates persisted user notifications. */
public class NotificationService {

    private static final String FILE_NAME = "notifications.dat";

    private final FileStorageDAO storage;

    public NotificationService() {
        this(new FileStorageDAO());
    }

    public NotificationService(FileStorageDAO storage) {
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

    /** Returns every saved notification. */
    public List<Notification> getAllNotifications()
            throws DataAccessException {
        if (!storage.fileExists(FILE_NAME)) {
            return new ArrayList<>();
        }

        List<?> saved = storage.loadData(FILE_NAME, List.class);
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
        storage.saveData(FILE_NAME, new ArrayList<>(notifications));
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
