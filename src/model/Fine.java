package model;

import java.time.LocalDate;
import java.util.Objects;

public class Fine implements Comparable<Fine> {

    public static final String UNPAID = "UNPAID";
    public static final String PAID = "PAID";
    public static final String WAIVED = "WAIVED";

    public static final double DEFAULT_DAILY_RATE = 5.0;

    private String fineId;
    private String loanId;
    private String studentId;
    private long overdueDays;
    private double dailyRate;
    private double amount;
    private LocalDate issuedDate;
    private LocalDate paidDate;
    private String status;

    public Fine(String fineId, String loanId, String studentId,
                long overdueDays, double dailyRate, LocalDate issuedDate) {
        if (isBlank(fineId) || isBlank(loanId) || isBlank(studentId)) {
            throw new IllegalArgumentException(
                    "Fine ID, loan ID, and student ID cannot be empty.");
        }
        if (overdueDays < 0) {
            throw new IllegalArgumentException("Are you sure you entered a valid day?");
        }
        if (dailyRate < 0) {
            throw new IllegalArgumentException("Daily Rate cannot be negative!");
        }
        this.fineId = fineId.trim();
        this.loanId = loanId.trim();
        this.studentId = studentId.trim();
        this.overdueDays = overdueDays;
        this.dailyRate = dailyRate;
        this.amount = overdueDays * dailyRate;
        this.issuedDate = dateOrToday(issuedDate);
        this.paidDate = null;
        this.status = UNPAID;
    }

    public boolean isUnpaid() {
        return UNPAID.equalsIgnoreCase(status);
    }

    public boolean isPaid() {
        return PAID.equalsIgnoreCase(status);
    }

    public boolean isWaived() {
        return WAIVED.equalsIgnoreCase(status);
    }

    public void markAsPaid() {
        markAsPaid(LocalDate.now());
    }

    public void markAsPaid(LocalDate date) {
        this.status = PAID;
        this.paidDate = dateOrToday(date);
    }

    public void waive() {
        this.status = WAIVED;
        this.paidDate = null;
    }

    // Newest fines first. The ID breaks ties on the same date.
    @Override
    public int compareTo(Fine other) {
        if (other == null) {
            return -1;
        }
        int dateCmp = other.issuedDate.compareTo(this.issuedDate);
        if (dateCmp != 0) {
            return dateCmp;
        }
        return this.fineId.compareToIgnoreCase(other.fineId);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof Fine)) {
            return false;
        }
        Fine fine = (Fine) o;
        return fineId.equalsIgnoreCase(fine.fineId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(fineId.toLowerCase());
    }

    // Getters and setters used when saving and loading records.
    public String getFineId() { return fineId; }
    public String getLoanId() { return loanId; }
    public String getStudentId() { return studentId; }
    public long getOverdueDays() { return overdueDays; }
    public double getDailyRate() { return dailyRate; }
    public double getAmount() { return amount; }
    public LocalDate getIssuedDate() { return issuedDate; }
    public LocalDate getPaidDate() { return paidDate; }
    public String getStatus() { return status; }

    public void setFineId(String fineId) {
        this.fineId = requireId(fineId, "Fine ID is cannot be empty.");
    }

    public void setLoanId(String loanId) {
        this.loanId = requireId(loanId, "Loan ID cannot be empty.");
    }

    public void setStudentId(String studentId) {
        this.studentId = requireId(studentId, "Student ID cannot be empty.");
    }

    public void setOverdueDays(long overdueDays) {
        if (overdueDays < 0) {
            throw new IllegalArgumentException("That seems like an invalid value. Are you sure you entered it right?");
        }
        this.overdueDays = overdueDays;
        this.amount = overdueDays * dailyRate;
    }

    public void setDailyRate(double dailyRate) {
        if (dailyRate < 0) {
            throw new IllegalArgumentException("Daily rate cannot be negative.");
        }
        this.dailyRate = dailyRate;
        this.amount = overdueDays * dailyRate;
    }

    public void setAmount(double amount) {
        if (amount < 0) {
            throw new IllegalArgumentException("Fine amount cannot be negative.");
        }
        this.amount = amount;
    }

    public void setIssuedDate(LocalDate issuedDate) { this.issuedDate = dateOrToday(issuedDate); }
    public void setPaidDate(LocalDate paidDate) { this.paidDate = paidDate; }

    public void setStatus(String status) {
        if (!UNPAID.equalsIgnoreCase(status)
                && !PAID.equalsIgnoreCase(status)
                && !WAIVED.equalsIgnoreCase(status)) {
            throw new IllegalArgumentException(
                    "Status must be UNPAID, PAID, or WAIVED.");
        }
        this.status = status.toUpperCase();
    }

    @Override
    public String toString() {
        return "Fine ID     : " + fineId
             + "\nLoan ID     : " + loanId
             + "\nStudent ID  : " + studentId
             + "\nOverdue Days: " + overdueDays
             + "\nDaily Rate  : Rs. " + String.format("%.2f", dailyRate)
             + "\nAmount      : Rs. " + String.format("%.2f", amount)
             + "\nIssued Date : " + issuedDate
             + "\nPaid Date   : " + (paidDate != null ? paidDate : "N/A")
             + "\nStatus      : " + status;
    }

    private static String requireId(String id, String message) {
        if (isBlank(id)) {
            throw new IllegalArgumentException(message);
        }
        return id.trim();
    }

    private static LocalDate dateOrToday(LocalDate date) {
        return date == null ? LocalDate.now() : date;
    }

    private static boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }
}
