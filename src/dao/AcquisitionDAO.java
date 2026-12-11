package dao;

import exception.DataAccessException;
import model.AcquisitionRequest;
import java.util.ArrayList;
import java.util.List;

public class AcquisitionDAO {
    private static final String BUCKET = "acquisition_requests";
    private final JdbcStorageDAO storage;

    public AcquisitionDAO() { storage = new JdbcStorageDAO(); }

    @SuppressWarnings("unchecked")
    public List<AcquisitionRequest> getAllRequests() throws DataAccessException {
        if (!storage.bucketExists(BUCKET)) return new ArrayList<>();
        List<?> saved = storage.loadData(BUCKET, List.class);
        return new ArrayList<>((List<AcquisitionRequest>) saved);
    }

    public boolean saveRequest(AcquisitionRequest request) throws DataAccessException {
        if (request == null || findById(request.getRequestId()) != null) return false;
        List<AcquisitionRequest> requests = getAllRequests();
        requests.add(request);
        save(requests);
        return true;
    }

    public AcquisitionRequest findById(String requestId) throws DataAccessException {
        if (requestId == null) return null;
        for (AcquisitionRequest request : getAllRequests()) {
            if (request.getRequestId().equalsIgnoreCase(requestId)) return request;
        }
        return null;
    }

    public List<AcquisitionRequest> findByStatus(String status) throws DataAccessException {
        List<AcquisitionRequest> result = new ArrayList<>();
        for (AcquisitionRequest request : getAllRequests()) {
            if (request.getStatus().equalsIgnoreCase(status)) result.add(request);
        }
        return result;
    }

    public boolean updateRequest(AcquisitionRequest updated) throws DataAccessException {
        if (updated == null) return false;
        List<AcquisitionRequest> requests = getAllRequests();
        for (int i = 0; i < requests.size(); i++) {
            if (requests.get(i).getRequestId().equalsIgnoreCase(updated.getRequestId())) {
                requests.set(i, updated);
                save(requests);
                return true;
            }
        }
        return false;
    }

    public boolean deleteRequest(String requestId) throws DataAccessException {
        if (requestId == null) return false;
        List<AcquisitionRequest> requests = getAllRequests();
        for (int i = 0; i < requests.size(); i++) {
            if (requests.get(i).getRequestId().equalsIgnoreCase(requestId.trim())) {
                requests.remove(i);
                save(requests);
                return true;
            }
        }
        return false;
    }

    private void save(List<AcquisitionRequest> requests) throws DataAccessException {
        storage.saveData(BUCKET, new ArrayList<>(requests));
    }
}
