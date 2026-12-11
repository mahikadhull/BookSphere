package service;

import dao.JdbcStorageDAO;
import exception.DataAccessException;
import model.AuditLog;
import java.util.ArrayList;
import java.util.List;

public class AuditService {
    private static final String BUCKET = "audit_logs";
    private final JdbcStorageDAO storage;

    public AuditService() { storage = new JdbcStorageDAO(); }

    @SuppressWarnings("unchecked")
    public List<AuditLog> getAllLogs() throws DataAccessException {
        if (!storage.bucketExists(BUCKET)) return new ArrayList<>();
        List<?> saved = storage.loadData(BUCKET, List.class);
        return new ArrayList<>((List<AuditLog>) saved);
    }

    public AuditLog log(String userId, String action, String entityType,
                        String entityId, String details) throws DataAccessException {
        AuditLog entry = new AuditLog(userId, action, entityType, entityId, details);
        List<AuditLog> logs = getAllLogs();
        logs.add(entry);
        storage.saveData(BUCKET, new ArrayList<>(logs));
        return entry;
    }

    public List<AuditLog> getLogsByUser(String userId) throws DataAccessException {
        List<AuditLog> result = new ArrayList<>();
        for (AuditLog log : getAllLogs())
            if (log.getUserId() != null && log.getUserId().equalsIgnoreCase(userId))
                result.add(log);
        return result;
    }

    public List<AuditLog> getLogsByAction(String action) throws DataAccessException {
        List<AuditLog> result = new ArrayList<>();
        for (AuditLog log : getAllLogs())
            if (log.getAction() != null && log.getAction().equalsIgnoreCase(action))
                result.add(log);
        return result;
    }
}
