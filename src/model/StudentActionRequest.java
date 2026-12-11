package model;

import java.io.Serializable;
import java.time.LocalDate;

/** Reads request records saved before the model was renamed to StudentRequest. */
public class StudentActionRequest implements Serializable {

    private static final long serialVersionUID = 1L;

    private final String requestId;
    private final String studentId;
    private final String type;
    private final String targetId;
    private final LocalDate requestDate;
    private String status;
    private String decisionNote;

    private StudentActionRequest() {
        requestId = null;
        studentId = null;
        type = null;
        targetId = null;
        requestDate = null;
    }

    public String getRequestId() { return requestId; }
    public String getStudentId() { return studentId; }
    public String getType() { return type; }
    public String getTargetId() { return targetId; }
    public LocalDate getRequestDate() { return requestDate; }
    public String getStatus() { return status; }
    public String getDecisionNote() { return decisionNote; }
}
