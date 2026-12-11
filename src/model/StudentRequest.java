package model;

import java.io.Serializable;
import java.time.LocalDate;
import java.util.UUID;

/** A student request that must be approved by an administrator. */
public class StudentRequest implements Serializable {

    private static final long serialVersionUID = 1L;

    public static final String BORROW = "BORROW";
    public static final String RESERVE = "RESERVE";
    public static final String RETURN = "RETURN";
    public static final String CANCEL_RESERVATION = "CANCEL_RESERVATION";
    public static final String OTHER = "OTHER";

    public static final String PENDING = "PENDING";
    public static final String APPROVED = "APPROVED";
    public static final String REJECTED = "REJECTED";
    public static final String CANCELLED = "CANCELLED";

    private String requestId;
    private final String studentId;
    private final String type;
    private final String targetId;
    private final String details;
    private LocalDate requestDate;
    private String status;
    private String decisionNote;

    public StudentRequest(String studentId, String type, String targetId) {
        this(studentId, type, targetId, null);
    }

    public StudentRequest(String studentId, String type, String targetId,
                          String details) {
        if (isBlank(studentId) || !isValidType(type)
                || (OTHER.equals(type) ? isBlank(details) : isBlank(targetId))) {
            throw new IllegalArgumentException(
                    "Student request details are incomplete.");
        }
        requestId = "SR-" + UUID.randomUUID().toString()
                .substring(0, 8).toUpperCase();
        this.studentId = studentId.trim();
        this.type = type;
        this.targetId = isBlank(targetId) ? null : targetId.trim();
        this.details = isBlank(details) ? "" : details.trim();
        requestDate = LocalDate.now();
        status = PENDING;
        decisionNote = "";
    }

    public StudentRequest(String requestId, String studentId, String type,
                          String targetId, String details, LocalDate requestDate,
                          String status, String decisionNote) {
        this(studentId, type, targetId, details);
        if (isBlank(requestId)) {
            throw new IllegalArgumentException("Request ID is required.");
        }
        this.requestId = requestId.trim();
        if (requestDate != null) {
            this.requestDate = requestDate;
        }
        if (!PENDING.equals(status) && !APPROVED.equals(status)
                && !REJECTED.equals(status) && !CANCELLED.equals(status)) {
            throw new IllegalArgumentException("Invalid request status.");
        }
        this.status = status;
        this.decisionNote = decisionNote == null ? "" : decisionNote.trim();
    }

    private static boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }

    private static boolean isValidType(String type) {
        return BORROW.equals(type) || RESERVE.equals(type)
                || RETURN.equals(type) || CANCEL_RESERVATION.equals(type)
                || OTHER.equals(type);
    }

    public String getRequestId() { return requestId; }
    public String getStudentId() { return studentId; }
    public String getType() { return type; }
    public String getTargetId() { return targetId; }
    public String getDetails() { return details; }
    public LocalDate getRequestDate() { return requestDate; }
    public String getStatus() { return status; }
    public String getDecisionNote() { return decisionNote; }

    public void setStatus(String status) {
        if (!PENDING.equals(status) && !APPROVED.equals(status)
                && !REJECTED.equals(status) && !CANCELLED.equals(status)) {
            throw new IllegalArgumentException("Invalid request status.");
        }
        this.status = status;
    }

    public void setDecisionNote(String decisionNote) {
        this.decisionNote = decisionNote == null ? "" : decisionNote.trim();
    }

    public boolean isPending() {
        return PENDING.equals(status);
    }

    @Override
    public String toString() {
        return "Request ID: " + requestId
                + "\nStudent ID: " + studentId
                + "\nRequest type: " + type
                + (targetId == null ? "" : "\nTarget ID: " + targetId)
                + (details.isEmpty() ? "" : "\nDetails: " + details)
                + "\nDate: " + requestDate
                + "\nStatus: " + status
                + (decisionNote.isEmpty() ? "" : "\nNote: " + decisionNote);
    }
}
