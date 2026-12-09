package dao;

import exception.DataAccessException;
import model.StudentRequest;

import java.util.ArrayList;
import java.util.List;

/** Stores student action requests in the application data folder. */
public class StudentRequestDAO {

    private static final String FILE_NAME = "student_action_requests.dat";
    private final FileStorageDAO storage = new FileStorageDAO();

    @SuppressWarnings("unchecked")
    public List<StudentRequest> getAllRequests()
            throws DataAccessException {
        if (!storage.fileExists(FILE_NAME)) {
            return new ArrayList<>();
        }
        List<?> saved = storage.loadData(FILE_NAME, List.class);
        List<StudentRequest> requests = new ArrayList<>();
        for (Object item : saved) {
            if (item instanceof StudentRequest) {
                requests.add((StudentRequest) item);
            } else if (item instanceof model.StudentActionRequest) {
                model.StudentActionRequest oldRequest =
                        (model.StudentActionRequest) item;
                requests.add(new StudentRequest(oldRequest.getRequestId(),
                        oldRequest.getStudentId(), oldRequest.getType(),
                        oldRequest.getTargetId(), null, oldRequest.getRequestDate(),
                        oldRequest.getStatus(), oldRequest.getDecisionNote()));
            } else {
                throw new DataAccessException("Invalid student request record.");
            }
        }
        return requests;
    }

    public boolean saveRequest(StudentRequest request)
            throws DataAccessException {
        if (request == null) {
            return false;
        }
        for (StudentRequest existing : getAllRequests()) {
            if (existing.getRequestId().equalsIgnoreCase(request.getRequestId())) {
                return false;
            }
        }
        List<StudentRequest> requests = getAllRequests();
        requests.add(request);
        save(requests);
        return true;
    }

    public StudentRequest findById(String requestId)
            throws DataAccessException {
        if (requestId == null) {
            return null;
        }
        for (StudentRequest request : getAllRequests()) {
            if (request.getRequestId().equalsIgnoreCase(requestId.trim())) {
                return request;
            }
        }
        return null;
    }

    public boolean updateRequest(StudentRequest updated)
            throws DataAccessException {
        if (updated == null) {
            return false;
        }
        List<StudentRequest> requests = getAllRequests();
        for (int i = 0; i < requests.size(); i++) {
            if (requests.get(i).getRequestId()
                    .equalsIgnoreCase(updated.getRequestId())) {
                requests.set(i, updated);
                save(requests);
                return true;
            }
        }
        return false;
    }

    private void save(List<StudentRequest> requests)
            throws DataAccessException {
        storage.saveData(FILE_NAME, new ArrayList<>(requests));
    }
}
