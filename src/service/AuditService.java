package service;

import dao.FileStorageDAO;
import exception.DataAccessException;
import model.AuditLog;
import java.util.ArrayList;
import java.util.List;

public class AuditService {
    private static final String FILE_NAME = "audit_logs.dat";
    private final FileStorageDAO storage;

    public AuditService() { storage = new FileStorageDAO(); }

    @SuppressWarnings("unchecked")
    public List<AuditLog> getAllLogs() throws DataAccessException {
        if (!storage.fileExists(FILE_NAME)) return new ArrayList<>();
        List<?> saved = storage.loadData(FILE_NAME, List.class);
        return new ArrayList<>((List<AuditLog>) saved);
    }

    public AuditLog log(String userId, String action, String entityType,
                        String entityId, String details) throws DataAccessException {
        AuditLog entry = new AuditLog(userId, action, entityType, entityId, details);
        List<AuditLog> logs = getAllLogs();
        logs.add(entry);
        storage.saveData(FILE_NAME, new ArrayList<>(logs));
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
