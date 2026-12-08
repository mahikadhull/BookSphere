package model;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.UUID;

/** Records an action performed in BookSphere. */
public class AuditLog implements Serializable {
    private static final long serialVersionUID = 1L;

    private String logId;
    private String userId;
    private String action;
    private String entityType;
    private String entityId;
    private String details;
    private LocalDateTime timestamp;

    public AuditLog(String userId, String action, String entityType,
                    String entityId, String details) {
        this("AUD-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(),
             userId, action, entityType, entityId, details, LocalDateTime.now());
    }

    public AuditLog(String logId, String userId, String action,
                    String entityType, String entityId, String details,
                    LocalDateTime timestamp) {
        this.logId = logId;
        this.userId = userId;
        this.action = action;
        this.entityType = entityType;
        this.entityId = entityId;
        this.details = details;
        this.timestamp = timestamp == null ? LocalDateTime.now() : timestamp;
    }

    public String getLogId() { return logId; }
    public String getUserId() { return userId; }
    public String getAction() { return action; }
    public String getEntityType() { return entityType; }
    public String getEntityId() { return entityId; }
    public String getDetails() { return details; }
    public LocalDateTime getTimestamp() { return timestamp; }

    @Override
    public String toString() {
        return "[" + timestamp + "] " + action + " | User: " + userId
                + " | " + entityType + ": " + entityId + " | " + details;
    }
}
