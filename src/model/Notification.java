package model;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.UUID;

/** A message saved for a BookSphere user. */
public class Notification implements Serializable {

    private static final long serialVersionUID = 1L;

    private String notificationId;
    private String userId;
    private String message;
    private LocalDateTime createdAt;
    private boolean read;

    public Notification(String userId, String message) {
        this("NTF-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(),
                userId, message, LocalDateTime.now(), false);
    }

    public Notification(String notificationId, String userId, String message,
                        LocalDateTime createdAt, boolean read) {
        if (isBlank(notificationId) || isBlank(userId) || isBlank(message)) {
            throw new IllegalArgumentException(
                    "Notification ID, user ID and message are required.");
        }
        this.notificationId = notificationId.trim();
        this.userId = userId.trim();
        this.message = message.trim();
        this.createdAt = createdAt == null ? LocalDateTime.now() : createdAt;
        this.read = read;
    }

    private static boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }

    public String getNotificationId() { return notificationId; }
    public String getUserId() { return userId; }
    public String getMessage() { return message; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public boolean isRead() { return read; }

    public void setMessage(String message) {
        if (isBlank(message)) {
            throw new IllegalArgumentException("Notification message is required.");
        }
        this.message = message.trim();
    }

    public void markAsRead() { read = true; }
    public void markAsUnread() { read = false; }

    @Override
    public String toString() {
        return "Notification ID: " + notificationId
                + "\nDate: " + createdAt
                + "\nStatus: " + (read ? "Read" : "Unread")
                + "\nMessage: " + message;
    }
}
