package dao;

import java.sql.Connection;
import java.sql.Date;
import java.sql.DatabaseMetaData;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;

import exception.DataAccessException;
import model.AcquisitionRequest;
import model.AuditLog;
import model.Book;
import model.BookCopy;
import model.BookReview;
import model.Category;
import model.Fine;
import model.Loan;
import model.Notification;
import model.Reservation;
import model.ShelfLocation;
import model.Student;
import model.StudentRequest;

/** JDBC storage for BookSphere's MySQL tables. */
public class JdbcStorageDAO {

    private volatile boolean schemaReady;

    public void saveData(String table, Object data) throws DataAccessException {
        if (!(data instanceof List<?>)) {
            throw new DataAccessException("Only lists of records can be saved.");
        }
        try (Connection connection = getConnection()) {
            ensureSchema(connection);
            connection.setAutoCommit(false);
            try {
                writeRecords(connection, table, (List<?>) data);
                connection.commit();
            } catch (SQLException | RuntimeException e) {
                connection.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw databaseError("save", table, e);
        }
    }

    public <T> T loadData(String table, Class<T> type)
            throws DataAccessException {
        List<Object> records = new ArrayList<>();
        try (Connection connection = getConnection()) {
            ensureSchema(connection);
            readRecords(connection, table, records);
            return type.cast(records);
        } catch (SQLException e) {
            throw databaseError("load", table, e);
        }
    }

    public boolean bucketExists(String table) throws DataAccessException {
        try (Connection connection = getConnection()) {
            ensureSchema(connection);
            try (PreparedStatement statement = connection.prepareStatement(
                    "SELECT 1 FROM " + tableName(table) + " LIMIT 1")) {
                try (ResultSet result = statement.executeQuery()) {
                    return result.next();
                }
            }
        } catch (SQLException e) {
            throw databaseError("read", table, e);
        }
    }

    private void writeRecords(Connection c, String table, List<?> records)
            throws SQLException, DataAccessException {
        switch (table) {
            case "students": writeStudents(c, records); break;
            case "books": writeBooks(c, records); break;
            case "loans": writeLoans(c, records); break;
            case "reservations": writeReservations(c, records); break;
            case "acquisition_requests": writeAcquisitions(c, records); break;
            case "student_action_requests": writeStudentRequests(c, records); break;
            case "reviews": writeReviews(c, records); break;
            case "fines": writeFines(c, records); break;
            case "notifications": writeNotifications(c, records); break;
            case "notification_events": writeEvents(c, records); break;
            case "audit_logs": writeAuditLogs(c, records); break;
            default: throw new DataAccessException("Unknown MySQL table: " + table);
        }
    }

    private void readRecords(Connection c, String table, List<Object> records)
            throws SQLException, DataAccessException {
        switch (table) {
            case "students": readStudents(c, records); break;
            case "books": readBooks(c, records); break;
            case "loans": readLoans(c, records); break;
            case "reservations": readReservations(c, records); break;
            case "acquisition_requests": readAcquisitions(c, records); break;
            case "student_action_requests": readStudentRequests(c, records); break;
            case "reviews": readReviews(c, records); break;
            case "fines": readFines(c, records); break;
            case "notifications": readNotifications(c, records); break;
            case "notification_events": readEvents(c, records); break;
            case "audit_logs": readAuditLogs(c, records); break;
            default: throw new DataAccessException("Unknown MySQL table: " + table);
        }
    }

    private void writeStudents(Connection c, List<?> rows) throws SQLException {
        try (PreparedStatement delete = c.prepareStatement(
                "DELETE FROM students WHERE user_id IS NOT NULL AND TRIM(user_id) <> '' "
                + "AND email IS NOT NULL AND TRIM(email) <> '' "
                + "AND roll_number IS NOT NULL AND TRIM(roll_number) <> ''")) {
            delete.executeUpdate();
        }

        List<String> columns = new ArrayList<>();
        columns.add("record_index");
        columns.add("user_id");
        columns.add("name");
        columns.add("email");
        columns.add("password");
        columns.add("roll_number");
        columns.add("department");
        columns.add("academic_year");
        columns.add("borrowed_book_count");
        for (String canonical : new String[] {"user_id", "name", "email", "password",
                "roll_number", "department", "academic_year", "borrowed_book_count"}) {
            for (String alias : studentAliases(canonical)) {
                if (columnExists(c, "students", alias)
                        && !("id".equalsIgnoreCase(alias)
                                && columnIsAutoIncrement(c, "students", alias))
                        && !containsColumn(columns, alias)) {
                    columns.add(alias);
                }
            }
        }
        StringBuilder sql = new StringBuilder("INSERT INTO students (");
        for (int i = 0; i < columns.size(); i++) {
            if (i > 0) sql.append(", ");
            sql.append('`').append(columns.get(i)).append('`');
        }
        sql.append(") VALUES (");
        for (int i = 0; i < columns.size(); i++) {
            if (i > 0) sql.append(", ");
            sql.append('?');
        }
        sql.append(')');

        int nextIndex = nextStudentIndex(c);
        Map<String, Long> nextNumericIds = new HashMap<>();
        for (String column : columns) {
            if ("user_id".equals(canonicalStudentColumn(column))
                    && !"user_id".equalsIgnoreCase(column)
                    && columnIsNumeric(c, "students", column)) {
                nextNumericIds.put(column, nextNumericStudentId(c, column));
            }
        }
        try (PreparedStatement s = c.prepareStatement(sql.toString())) {
            for (Object value : rows) {
                Student row = (Student) value;
                for (int i = 0; i < columns.size(); i++) {
                    String column = columns.get(i);
                    String canonical = canonicalStudentColumn(column);
                    if ("record_index".equals(canonical)) {
                        s.setInt(i + 1, nextIndex++);
                    } else if (nextNumericIds.containsKey(column)) {
                        long nextId = nextNumericIds.get(column);
                        s.setLong(i + 1, nextId);
                        nextNumericIds.put(column, nextId + 1);
                    } else if ("academic_year".equals(canonical)) {
                        s.setInt(i + 1, row.getAcademicYear());
                    } else if ("borrowed_book_count".equals(canonical)) {
                        s.setInt(i + 1, row.getBorrowedBookCount());
                    } else {
                        s.setString(i + 1, studentTextValue(row, canonical));
                    }
                }
                s.addBatch();
            }
            s.executeBatch();
        }
    }

    private int nextStudentIndex(Connection c) throws SQLException {
        try (PreparedStatement s = c.prepareStatement(
                "SELECT COALESCE(MAX(record_index), -1) + 1 FROM students");
             ResultSet r = s.executeQuery()) {
            r.next();
            return r.getInt(1);
        }
    }

    private long nextNumericStudentId(Connection c, String column) throws SQLException {
        try (PreparedStatement s = c.prepareStatement(
                "SELECT COALESCE(MAX(`" + column + "`), 0) + 1 FROM students");
             ResultSet r = s.executeQuery()) {
            r.next();
            return r.getLong(1);
        }
    }

    private String studentTextValue(Student row, String column) {
        switch (column) {
            case "user_id": return row.getUserId();
            case "name": return row.getName();
            case "email": return row.getEmail();
            case "password": return row.getPassword();
            case "roll_number": return row.getRollNumber();
            case "department": return row.getDepartment();
            default: return null;
        }
    }

    private void readStudents(Connection c, List<Object> rows) throws SQLException {
        try (PreparedStatement s = c.prepareStatement("SELECT * FROM students ORDER BY record_index");
             ResultSet r = s.executeQuery()) {
            while (r.next()) {
                Student row = new Student(r.getString("user_id"), r.getString("name"),
                        r.getString("email"), r.getString("password"),
                        r.getString("roll_number"), r.getString("department"),
                        r.getInt("academic_year"));
                row.setBorrowedBookCount(r.getInt("borrowed_book_count"));
                rows.add(row);
            }
        }
    }

    private void writeBooks(Connection c, List<?> rows) throws SQLException {
        replace(c, "book_copies");
        replace(c, "books");
        try (PreparedStatement book = c.prepareStatement(
                    "INSERT INTO books (record_index, book_id, title, author, isbn, publisher, "
                    + "publication_year, category_id, category_name, category_description, "
                    + "location_id, rack_number, shelf_number, floor) "
                    + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)");
             PreparedStatement copy = c.prepareStatement(
                    "INSERT INTO book_copies (book_id, copy_index, copy_id, status) VALUES (?, ?, ?, ?)")) {
            int index = 0;
            for (Object value : rows) {
                Book row = (Book) value;
                book.setInt(1, index++);
                book.setString(2, row.getBookId());
                book.setString(3, row.getTitle());
                book.setString(4, row.getAuthor());
                book.setString(5, row.getIsbn());
                book.setString(6, row.getPublisher());
                book.setInt(7, row.getPublicationYear());
                Category category = row.getCategory();
                book.setString(8, category == null ? null : category.getCategoryId());
                book.setString(9, category == null ? null : category.getCategoryName());
                book.setString(10, category == null ? null : category.getDescription());
                ShelfLocation shelf = row.getShelfLocation();
                book.setString(11, shelf == null ? null : shelf.getLocationId());
                book.setString(12, shelf == null ? null : shelf.getRackNumber());
                book.setString(13, shelf == null ? null : shelf.getShelfNumber());
                book.setString(14, shelf == null ? null : shelf.getFloor());
                book.addBatch();
                int copyIndex = 0;
                for (BookCopy bookCopy : row.getCopies()) {
                    copy.setString(1, row.getBookId());
                    copy.setInt(2, copyIndex++);
                    copy.setString(3, bookCopy.getCopyId());
                    copy.setString(4, bookCopy.getStatus());
                    copy.addBatch();
                }
            }
            book.executeBatch();
            copy.executeBatch();
        }
    }

    private void readBooks(Connection c, List<Object> rows) throws SQLException {
        String sql = "SELECT * FROM books ORDER BY record_index";
        try (PreparedStatement s = c.prepareStatement(sql); ResultSet r = s.executeQuery()) {
            while (r.next()) {
                Category category = r.getString("category_id") == null ? null
                        : new Category(r.getString("category_id"),
                                r.getString("category_name"), r.getString("category_description"));
                ShelfLocation shelf = r.getString("location_id") == null ? null
                        : new ShelfLocation(r.getString("location_id"),
                                r.getString("rack_number"), r.getString("shelf_number"),
                                r.getString("floor"));
                Book book = new Book(r.getString("book_id"), r.getString("title"),
                        r.getString("author"), r.getString("isbn"),
                        r.getString("publisher"), r.getInt("publication_year"),
                        category, shelf);
                try (PreparedStatement copies = c.prepareStatement(
                        "SELECT copy_id, status FROM book_copies WHERE book_id = ? ORDER BY copy_index")) {
                    copies.setString(1, book.getBookId());
                    try (ResultSet copyRows = copies.executeQuery()) {
                        while (copyRows.next()) {
                            book.addCopy(new BookCopy(copyRows.getString("copy_id"),
                                    copyRows.getString("status")));
                        }
                    }
                }
                rows.add(book);
            }
        }
    }

    private void writeLoans(Connection c, List<?> rows) throws SQLException {
        replace(c, "loans");
        try (PreparedStatement s = c.prepareStatement(
                "INSERT INTO loans (record_index, loan_id, student_id, book_id, copy_id, "
                + "issue_date, due_date, return_date, status) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)")) {
            int i = 0;
            for (Object value : rows) {
                Loan row = (Loan) value;
                s.setInt(1, i++); s.setString(2, row.getLoanId());
                s.setString(3, row.getStudentId()); s.setString(4, row.getBookId());
                s.setString(5, row.getCopyId()); s.setDate(6, sqlDate(row.getIssueDate()));
                s.setDate(7, sqlDate(row.getDueDate())); s.setDate(8, sqlDate(row.getReturnDate()));
                s.setString(9, row.getStatus()); s.addBatch();
            }
            s.executeBatch();
        }
    }

    private void readLoans(Connection c, List<Object> rows) throws SQLException {
        try (PreparedStatement s = c.prepareStatement("SELECT * FROM loans ORDER BY record_index");
             ResultSet r = s.executeQuery()) {
            while (r.next()) {
                Loan row = new Loan(r.getString("loan_id"), r.getString("student_id"),
                        r.getString("book_id"), r.getString("copy_id"),
                        localDate(r.getDate("issue_date")));
                row.setDueDate(localDate(r.getDate("due_date")));
                row.setReturnDate(localDate(r.getDate("return_date")));
                row.setStatus(r.getString("status")); rows.add(row);
            }
        }
    }

    private void writeReservations(Connection c, List<?> rows) throws SQLException {
        replace(c, "reservations");
        try (PreparedStatement s = c.prepareStatement(
                "INSERT INTO reservations (record_index, reservation_id, student_id, book_id, "
                + "reservation_date, expiry_date, status) VALUES (?, ?, ?, ?, ?, ?, ?)")) {
            int i = 0;
            for (Object value : rows) {
                Reservation row = (Reservation) value;
                s.setInt(1, i++); s.setString(2, row.getReservationId());
                s.setString(3, row.getStudentId()); s.setString(4, row.getBookId());
                s.setDate(5, sqlDate(row.getReservationDate()));
                s.setDate(6, sqlDate(row.getExpiryDate())); s.setString(7, row.getStatus());
                s.addBatch();
            }
            s.executeBatch();
        }
    }

    private void readReservations(Connection c, List<Object> rows) throws SQLException {
        try (PreparedStatement s = c.prepareStatement("SELECT * FROM reservations ORDER BY record_index");
             ResultSet r = s.executeQuery()) {
            while (r.next()) {
                Reservation row = new Reservation(r.getString("reservation_id"),
                        r.getString("student_id"), r.getString("book_id"),
                        localDate(r.getDate("reservation_date")));
                row.setExpiryDate(localDate(r.getDate("expiry_date")));
                row.setStatus(r.getString("status")); rows.add(row);
            }
        }
    }

    private void writeAcquisitions(Connection c, List<?> rows) throws SQLException {
        replace(c, "acquisition_requests");
        try (PreparedStatement s = c.prepareStatement(
                "INSERT INTO acquisition_requests (record_index, request_id, title, author, isbn, "
                + "publisher, publication_year, category, shelf_location, quantity, requested_by, "
                + "request_date, status, remarks) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)")) {
            int i = 0;
            for (Object value : rows) {
                AcquisitionRequest row = (AcquisitionRequest) value;
                s.setInt(1, i++); s.setString(2, row.getRequestId()); s.setString(3, row.getTitle());
                s.setString(4, row.getAuthor()); s.setString(5, row.getIsbn());
                s.setString(6, row.getPublisher()); s.setInt(7, row.getPublicationYear());
                s.setString(8, row.getCategory()); s.setString(9, row.getShelfLocation());
                s.setInt(10, row.getQuantity()); s.setString(11, row.getRequestedBy());
                s.setDate(12, sqlDate(row.getRequestDate())); s.setString(13, row.getStatus());
                s.setString(14, row.getRemarks()); s.addBatch();
            }
            s.executeBatch();
        }
    }

    private void readAcquisitions(Connection c, List<Object> rows) throws SQLException {
        try (PreparedStatement s = c.prepareStatement("SELECT * FROM acquisition_requests ORDER BY record_index");
             ResultSet r = s.executeQuery()) {
            while (r.next()) rows.add(new AcquisitionRequest(r.getString("request_id"),
                    r.getString("title"), r.getString("author"), r.getString("isbn"),
                    r.getString("publisher"), r.getInt("publication_year"),
                    r.getString("category"), r.getString("shelf_location"), r.getInt("quantity"),
                    r.getString("requested_by"), localDate(r.getDate("request_date")),
                    r.getString("status"), r.getString("remarks")));
        }
    }

    private void writeStudentRequests(Connection c, List<?> rows) throws SQLException {
        replace(c, "student_action_requests");
        try (PreparedStatement s = c.prepareStatement(
                "INSERT INTO student_action_requests (record_index, request_id, student_id, "
                + "request_type, target_id, details, request_date, status, decision_note) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)")) {
            int i = 0;
            for (Object value : rows) {
                StudentRequest row = (StudentRequest) value;
                s.setInt(1, i++); s.setString(2, row.getRequestId()); s.setString(3, row.getStudentId());
                s.setString(4, row.getType()); s.setString(5, row.getTargetId());
                s.setString(6, row.getDetails()); s.setDate(7, sqlDate(row.getRequestDate()));
                s.setString(8, row.getStatus()); s.setString(9, row.getDecisionNote()); s.addBatch();
            }
            s.executeBatch();
        }
    }

    private void readStudentRequests(Connection c, List<Object> rows) throws SQLException {
        try (PreparedStatement s = c.prepareStatement("SELECT * FROM student_action_requests ORDER BY record_index");
             ResultSet r = s.executeQuery()) {
            while (r.next()) rows.add(new StudentRequest(r.getString("request_id"),
                    r.getString("student_id"), r.getString("request_type"),
                    r.getString("target_id"), r.getString("details"),
                    localDate(r.getDate("request_date")), r.getString("status"),
                    r.getString("decision_note")));
        }
    }

    private void writeReviews(Connection c, List<?> rows) throws SQLException {
        replace(c, "reviews");
        try (PreparedStatement s = c.prepareStatement(
                "INSERT INTO reviews (record_index, review_id, book_id, student_name, rating, comment) "
                + "VALUES (?, ?, ?, ?, ?, ?)")) {
            int i = 0;
            for (Object value : rows) {
                BookReview row = (BookReview) value;
                s.setInt(1, i++); s.setString(2, row.getReviewId()); s.setString(3, row.getBookId());
                s.setString(4, row.getStudentName()); s.setInt(5, row.getRating());
                s.setString(6, row.getComment()); s.addBatch();
            }
            s.executeBatch();
        }
    }

    private void readReviews(Connection c, List<Object> rows) throws SQLException {
        try (PreparedStatement s = c.prepareStatement("SELECT * FROM reviews ORDER BY record_index");
             ResultSet r = s.executeQuery()) {
            while (r.next()) rows.add(new BookReview(r.getString("review_id"),
                    r.getString("book_id"), r.getString("student_name"),
                    r.getInt("rating"), r.getString("comment")));
        }
    }

    private void writeFines(Connection c, List<?> rows) throws SQLException {
        replace(c, "fines");
        try (PreparedStatement s = c.prepareStatement(
                "INSERT INTO fines (record_index, fine_id, loan_id, student_id, overdue_days, "
                + "daily_rate, amount, issued_date, paid_date, status) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)")) {
            int i = 0;
            for (Object value : rows) {
                Fine row = (Fine) value;
                s.setInt(1, i++); s.setString(2, row.getFineId()); s.setString(3, row.getLoanId());
                s.setString(4, row.getStudentId()); s.setLong(5, row.getOverdueDays());
                s.setDouble(6, row.getDailyRate()); s.setDouble(7, row.getAmount());
                s.setDate(8, sqlDate(row.getIssuedDate())); s.setDate(9, sqlDate(row.getPaidDate()));
                s.setString(10, row.getStatus()); s.addBatch();
            }
            s.executeBatch();
        }
    }

    private void readFines(Connection c, List<Object> rows) throws SQLException {
        try (PreparedStatement s = c.prepareStatement("SELECT * FROM fines ORDER BY record_index");
             ResultSet r = s.executeQuery()) {
            while (r.next()) {
                Fine row = new Fine(r.getString("fine_id"), r.getString("loan_id"),
                        r.getString("student_id"), r.getLong("overdue_days"),
                        r.getDouble("daily_rate"), localDate(r.getDate("issued_date")));
                row.setAmount(r.getDouble("amount")); row.setPaidDate(localDate(r.getDate("paid_date")));
                row.setStatus(r.getString("status")); rows.add(row);
            }
        }
    }

    private void writeNotifications(Connection c, List<?> rows) throws SQLException {
        replace(c, "notifications");
        try (PreparedStatement s = c.prepareStatement(
                "INSERT INTO notifications (record_index, notification_id, user_id, message, "
                + "reference_id, created_at, is_read) VALUES (?, ?, ?, ?, ?, ?, ?)")) {
            int i = 0;
            for (Object value : rows) {
                Notification row = (Notification) value;
                s.setInt(1, i++); s.setString(2, row.getNotificationId()); s.setString(3, row.getUserId());
                s.setString(4, row.getMessage()); s.setString(5, row.getReferenceId());
                s.setTimestamp(6, Timestamp.valueOf(row.getCreatedAt())); s.setBoolean(7, row.isRead());
                s.addBatch();
            }
            s.executeBatch();
        }
    }

    private void readNotifications(Connection c, List<Object> rows) throws SQLException {
        try (PreparedStatement s = c.prepareStatement("SELECT * FROM notifications ORDER BY record_index");
             ResultSet r = s.executeQuery()) {
            while (r.next()) rows.add(new Notification(r.getString("notification_id"),
                    r.getString("user_id"), r.getString("message"),
                    r.getTimestamp("created_at").toLocalDateTime(), r.getBoolean("is_read"),
                    r.getString("reference_id")));
        }
    }

    private void writeEvents(Connection c, List<?> rows) throws SQLException {
        replace(c, "notification_events");
        try (PreparedStatement s = c.prepareStatement(
                "INSERT INTO notification_events (record_index, event_reference) VALUES (?, ?)")) {
            for (int i = 0; i < rows.size(); i++) {
                s.setInt(1, i); s.setString(2, (String) rows.get(i)); s.addBatch();
            }
            s.executeBatch();
        }
    }

    private void readEvents(Connection c, List<Object> rows) throws SQLException {
        try (PreparedStatement s = c.prepareStatement("SELECT event_reference FROM notification_events ORDER BY record_index");
             ResultSet r = s.executeQuery()) {
            while (r.next()) rows.add(r.getString(1));
        }
    }

    private void writeAuditLogs(Connection c, List<?> rows) throws SQLException {
        replace(c, "audit_logs");
        try (PreparedStatement s = c.prepareStatement(
                "INSERT INTO audit_logs (record_index, log_id, user_id, action_name, entity_type, "
                + "entity_id, details, logged_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?)")) {
            int i = 0;
            for (Object value : rows) {
                AuditLog row = (AuditLog) value;
                s.setInt(1, i++); s.setString(2, row.getLogId()); s.setString(3, row.getUserId());
                s.setString(4, row.getAction()); s.setString(5, row.getEntityType());
                s.setString(6, row.getEntityId()); s.setString(7, row.getDetails());
                s.setTimestamp(8, Timestamp.valueOf(row.getTimestamp())); s.addBatch();
            }
            s.executeBatch();
        }
    }

    private void readAuditLogs(Connection c, List<Object> rows) throws SQLException {
        try (PreparedStatement s = c.prepareStatement("SELECT * FROM audit_logs ORDER BY record_index");
             ResultSet r = s.executeQuery()) {
            while (r.next()) rows.add(new AuditLog(r.getString("log_id"), r.getString("user_id"),
                    r.getString("action_name"), r.getString("entity_type"), r.getString("entity_id"),
                    r.getString("details"), r.getTimestamp("logged_at").toLocalDateTime()));
        }
    }

    private void replace(Connection c, String table) throws SQLException {
        try (PreparedStatement s = c.prepareStatement("DELETE FROM " + table)) {
            s.executeUpdate();
        }
    }

    private void ensureSchema(Connection c) throws SQLException {
        if (schemaReady) return;
        synchronized (this) {
            if (schemaReady) return;
            String[] statements = {
                "CREATE TABLE IF NOT EXISTS students (record_index INT PRIMARY KEY, user_id VARCHAR(40), name VARCHAR(120), email VARCHAR(160), password VARCHAR(255), roll_number VARCHAR(60), department VARCHAR(100), academic_year INT, borrowed_book_count INT)",
                "CREATE TABLE IF NOT EXISTS books (record_index INT PRIMARY KEY, book_id VARCHAR(40), title VARCHAR(255), author VARCHAR(180), isbn VARCHAR(40), publisher VARCHAR(180), publication_year INT, category_id VARCHAR(40), category_name VARCHAR(100), category_description VARCHAR(255), location_id VARCHAR(40), rack_number VARCHAR(40), shelf_number VARCHAR(40), floor VARCHAR(40))",
                "CREATE TABLE IF NOT EXISTS book_copies (book_id VARCHAR(40), copy_index INT, copy_id VARCHAR(50), status VARCHAR(30), PRIMARY KEY (book_id, copy_index))",
                "CREATE TABLE IF NOT EXISTS loans (record_index INT PRIMARY KEY, loan_id VARCHAR(50), student_id VARCHAR(40), book_id VARCHAR(40), copy_id VARCHAR(50), issue_date DATE, due_date DATE, return_date DATE NULL, status VARCHAR(30))",
                "CREATE TABLE IF NOT EXISTS reservations (record_index INT PRIMARY KEY, reservation_id VARCHAR(50), student_id VARCHAR(40), book_id VARCHAR(40), reservation_date DATE, expiry_date DATE, status VARCHAR(30))",
                "CREATE TABLE IF NOT EXISTS acquisition_requests (record_index INT PRIMARY KEY, request_id VARCHAR(50), title VARCHAR(255), author VARCHAR(180), isbn VARCHAR(40), publisher VARCHAR(180), publication_year INT, category VARCHAR(100), shelf_location VARCHAR(100), quantity INT, requested_by VARCHAR(40), request_date DATE, status VARCHAR(30), remarks TEXT)",
                "CREATE TABLE IF NOT EXISTS student_action_requests (record_index INT PRIMARY KEY, request_id VARCHAR(50), student_id VARCHAR(40), request_type VARCHAR(40), target_id VARCHAR(50), details TEXT, request_date DATE, status VARCHAR(30), decision_note TEXT)",
                "CREATE TABLE IF NOT EXISTS reviews (record_index INT PRIMARY KEY, review_id VARCHAR(50), book_id VARCHAR(40), student_name VARCHAR(120), rating INT, comment TEXT)",
                "CREATE TABLE IF NOT EXISTS fines (record_index INT PRIMARY KEY, fine_id VARCHAR(50), loan_id VARCHAR(50), student_id VARCHAR(40), overdue_days BIGINT, daily_rate DOUBLE, amount DOUBLE, issued_date DATE, paid_date DATE NULL, status VARCHAR(20))",
                "CREATE TABLE IF NOT EXISTS notifications (record_index INT PRIMARY KEY, notification_id VARCHAR(50), user_id VARCHAR(40), message TEXT, reference_id VARCHAR(180), created_at DATETIME, is_read BOOLEAN)",
                "CREATE TABLE IF NOT EXISTS notification_events (record_index INT PRIMARY KEY, event_reference VARCHAR(180))",
                "CREATE TABLE IF NOT EXISTS audit_logs (record_index INT PRIMARY KEY, log_id VARCHAR(50), user_id VARCHAR(40), action_name VARCHAR(60), entity_type VARCHAR(60), entity_id VARCHAR(60), details TEXT, logged_at DATETIME)"
            };
            for (String sql : statements) {
                try (PreparedStatement create = c.prepareStatement(sql)) {
                    create.execute();
                }
                ensureTableColumns(c, sql);
            }
            migrateLegacyPayloads(c);
            schemaReady = true;
        }
    }

    private void ensureTableColumns(Connection c, String createSql) throws SQLException {
        String prefix = "CREATE TABLE IF NOT EXISTS ";
        int open = createSql.indexOf('(');
        String table = createSql.substring(prefix.length(), open).trim();
        String definitions = createSql.substring(open + 1, createSql.lastIndexOf(')'));
        int tableConstraint = definitions.indexOf(", PRIMARY KEY");
        if (tableConstraint >= 0) {
            definitions = definitions.substring(0, tableConstraint);
        }
        for (String definition : definitions.split(",")) {
            String column = definition.trim().split("\\s+", 2)[0];
            if (columnExists(c, table, column)) {
                copyLegacyStudentColumn(c, table, column);
                continue;
            }

            String addedDefinition = definition.trim();
            if ("record_index".equalsIgnoreCase(column)) {
                addedDefinition = "record_index INT NULL";
            }
            try (PreparedStatement alter = c.prepareStatement("ALTER TABLE `" + table
                    + "` ADD COLUMN " + addedDefinition)) {
                alter.executeUpdate();
            }
            if ("record_index".equalsIgnoreCase(column)) {
                initializeRecordIndex(c, table);
            }

            copyLegacyStudentColumn(c, table, column);
        }
    }

    private void initializeRecordIndex(Connection c, String table) throws SQLException {
        try (PreparedStatement reset = c.prepareStatement("SET @booksphere_row_index = -1")) {
            reset.execute();
        }
        try (PreparedStatement fill = c.prepareStatement("UPDATE `" + table
                + "` SET record_index = (@booksphere_row_index := @booksphere_row_index + 1) "
                + "WHERE record_index IS NULL")) {
            fill.executeUpdate();
        }
        try (PreparedStatement notNull = c.prepareStatement("ALTER TABLE `" + table
                + "` MODIFY COLUMN record_index INT NOT NULL")) {
            notNull.executeUpdate();
        }
        try (PreparedStatement unique = c.prepareStatement("ALTER TABLE `" + table
                + "` ADD UNIQUE INDEX `uq_" + table + "_record_index` (record_index)")) {
            unique.executeUpdate();
        }
    }

    private void copyLegacyStudentColumn(Connection c, String table, String column)
            throws SQLException {
        if (!"students".equals(table)) return;
        String[] aliases = studentAliases(column);
        if (aliases.length == 0) return;
        for (String alias : aliases) {
            if (!columnExists(c, table, alias)) continue;
            if ("id".equalsIgnoreCase(alias) && columnIsAutoIncrement(c, table, alias)) continue;
            boolean textColumn = !"academic_year".equalsIgnoreCase(column)
                    && !"borrowed_book_count".equalsIgnoreCase(column);
            String emptyCheck = textColumn
                    ? "`" + column + "` IS NULL OR TRIM(`" + column + "`) = ''"
                    : "`" + column + "` IS NULL";
            try (PreparedStatement update = c.prepareStatement("UPDATE `students` SET `"
                    + column + "` = `" + alias + "` WHERE " + emptyCheck)) {
                update.executeUpdate();
            }
        }
    }

    private boolean containsColumn(List<String> columns, String name) {
        for (String column : columns) {
            if (column.equalsIgnoreCase(name)) return true;
        }
        return false;
    }

    private boolean columnIsAutoIncrement(Connection c, String table, String column)
            throws SQLException {
        try (ResultSet columns = c.getMetaData().getColumns(
                c.getCatalog(), null, table, null)) {
            while (columns.next()) {
                if (column.equalsIgnoreCase(columns.getString("COLUMN_NAME"))) {
                    return "YES".equalsIgnoreCase(columns.getString("IS_AUTOINCREMENT"));
                }
            }
        }
        return false;
    }

    private boolean columnIsNumeric(Connection c, String table, String column)
            throws SQLException {
        try (ResultSet columns = c.getMetaData().getColumns(
                c.getCatalog(), null, table, null)) {
            while (columns.next()) {
                if (!column.equalsIgnoreCase(columns.getString("COLUMN_NAME"))) continue;
                int type = columns.getInt("DATA_TYPE");
                return type == Types.TINYINT || type == Types.SMALLINT
                        || type == Types.INTEGER || type == Types.BIGINT
                        || type == Types.NUMERIC || type == Types.DECIMAL;
            }
        }
        return false;
    }

    private String[] studentAliases(String column) {
        switch (column.toLowerCase()) {
            case "user_id": return new String[] {"student_id", "studentid", "studentId", "userId", "id"};
            case "name": return new String[] {"student_name", "studentName", "full_name", "fullName"};
            case "email": return new String[] {"student_email", "studentEmail", "email_address", "emailAddress"};
            case "password": return new String[] {"student_password", "studentPassword", "user_password", "password_hash"};
            case "roll_number": return new String[] {"roll_no", "rollnumber", "rollNumber", "student_roll_number", "studentRollNumber", "registration_number"};
            case "department": return new String[] {"dept", "program"};
            case "academic_year": return new String[] {"year", "year_of_study"};
            case "borrowed_book_count": return new String[] {"borrowed_count", "books_borrowed"};
            default: return new String[0];
        }
    }

    private String canonicalStudentColumn(String column) {
        if ("record_index".equalsIgnoreCase(column)) return "record_index";
        for (String canonical : new String[] {"user_id", "name", "email", "password",
                "roll_number", "department", "academic_year", "borrowed_book_count"}) {
            if (canonical.equalsIgnoreCase(column)) return canonical;
            for (String alias : studentAliases(canonical)) {
                if (alias.equalsIgnoreCase(column)) return canonical;
            }
        }
        return column.toLowerCase();
    }

    private boolean columnExists(Connection c, String table, String column)
            throws SQLException {
        DatabaseMetaData metadata = c.getMetaData();
        try (ResultSet columns = metadata.getColumns(c.getCatalog(), null, table, null)) {
            while (columns.next()) {
                if (column.equalsIgnoreCase(columns.getString("COLUMN_NAME"))) {
                    return true;
                }
            }
        }
        return false;
    }

    private void migrateLegacyPayloads(Connection c) throws SQLException {
        String[][] updates = {
            {"students", "UPDATE students SET user_id=COALESCE(NULLIF(user_id,''),JSON_UNQUOTE(JSON_EXTRACT(payload,'$.userId'))), name=COALESCE(NULLIF(name,''),JSON_UNQUOTE(JSON_EXTRACT(payload,'$.name'))), email=COALESCE(NULLIF(email,''),JSON_UNQUOTE(JSON_EXTRACT(payload,'$.email'))), password=COALESCE(NULLIF(password,''),JSON_UNQUOTE(JSON_EXTRACT(payload,'$.password'))), roll_number=COALESCE(NULLIF(roll_number,''),JSON_UNQUOTE(JSON_EXTRACT(payload,'$.rollNumber'))), department=COALESCE(NULLIF(department,''),JSON_UNQUOTE(JSON_EXTRACT(payload,'$.department'))), academic_year=COALESCE(academic_year,CAST(JSON_UNQUOTE(JSON_EXTRACT(payload,'$.academicYear')) AS UNSIGNED)), borrowed_book_count=COALESCE(borrowed_book_count,CAST(JSON_UNQUOTE(JSON_EXTRACT(payload,'$.borrowedBookCount')) AS UNSIGNED))"},
            {"books", "UPDATE books SET book_id=COALESCE(NULLIF(book_id,''),JSON_UNQUOTE(JSON_EXTRACT(payload,'$.bookId'))), title=COALESCE(NULLIF(title,''),JSON_UNQUOTE(JSON_EXTRACT(payload,'$.title'))), author=COALESCE(NULLIF(author,''),JSON_UNQUOTE(JSON_EXTRACT(payload,'$.author'))), isbn=COALESCE(NULLIF(isbn,''),JSON_UNQUOTE(JSON_EXTRACT(payload,'$.isbn'))), publisher=COALESCE(NULLIF(publisher,''),JSON_UNQUOTE(JSON_EXTRACT(payload,'$.publisher'))), publication_year=COALESCE(publication_year,CAST(JSON_UNQUOTE(JSON_EXTRACT(payload,'$.publicationYear')) AS UNSIGNED)), category_id=COALESCE(category_id,JSON_UNQUOTE(JSON_EXTRACT(payload,'$.category.categoryId'))), category_name=COALESCE(category_name,JSON_UNQUOTE(JSON_EXTRACT(payload,'$.category.categoryName'))), category_description=COALESCE(category_description,JSON_UNQUOTE(JSON_EXTRACT(payload,'$.category.description'))), location_id=COALESCE(location_id,JSON_UNQUOTE(JSON_EXTRACT(payload,'$.shelfLocation.locationId'))), rack_number=COALESCE(rack_number,JSON_UNQUOTE(JSON_EXTRACT(payload,'$.shelfLocation.rackNumber'))), shelf_number=COALESCE(shelf_number,JSON_UNQUOTE(JSON_EXTRACT(payload,'$.shelfLocation.shelfNumber'))), floor=COALESCE(floor,JSON_UNQUOTE(JSON_EXTRACT(payload,'$.shelfLocation.floor')))"},
            {"loans", "UPDATE loans SET loan_id=COALESCE(loan_id,JSON_UNQUOTE(JSON_EXTRACT(payload,'$.loanId'))), student_id=COALESCE(student_id,JSON_UNQUOTE(JSON_EXTRACT(payload,'$.studentId'))), book_id=COALESCE(book_id,JSON_UNQUOTE(JSON_EXTRACT(payload,'$.bookId'))), copy_id=COALESCE(copy_id,JSON_UNQUOTE(JSON_EXTRACT(payload,'$.copyId'))), issue_date=COALESCE(issue_date,STR_TO_DATE(JSON_UNQUOTE(JSON_EXTRACT(payload,'$.issueDate')),'%Y-%m-%d')), due_date=COALESCE(due_date,STR_TO_DATE(JSON_UNQUOTE(JSON_EXTRACT(payload,'$.dueDate')),'%Y-%m-%d')), return_date=COALESCE(return_date,STR_TO_DATE(JSON_UNQUOTE(JSON_EXTRACT(payload,'$.returnDate')),'%Y-%m-%d')), status=COALESCE(status,JSON_UNQUOTE(JSON_EXTRACT(payload,'$.status')))"},
            {"reservations", "UPDATE reservations SET reservation_id=COALESCE(reservation_id,JSON_UNQUOTE(JSON_EXTRACT(payload,'$.reservationId'))), student_id=COALESCE(student_id,JSON_UNQUOTE(JSON_EXTRACT(payload,'$.studentId'))), book_id=COALESCE(book_id,JSON_UNQUOTE(JSON_EXTRACT(payload,'$.bookId'))), reservation_date=COALESCE(reservation_date,STR_TO_DATE(JSON_UNQUOTE(JSON_EXTRACT(payload,'$.reservationDate')),'%Y-%m-%d')), expiry_date=COALESCE(expiry_date,STR_TO_DATE(JSON_UNQUOTE(JSON_EXTRACT(payload,'$.expiryDate')),'%Y-%m-%d')), status=COALESCE(status,JSON_UNQUOTE(JSON_EXTRACT(payload,'$.status')))"},
            {"acquisition_requests", "UPDATE acquisition_requests SET request_id=COALESCE(request_id,JSON_UNQUOTE(JSON_EXTRACT(payload,'$.requestId'))), title=COALESCE(title,JSON_UNQUOTE(JSON_EXTRACT(payload,'$.title'))), author=COALESCE(author,JSON_UNQUOTE(JSON_EXTRACT(payload,'$.author'))), isbn=COALESCE(isbn,JSON_UNQUOTE(JSON_EXTRACT(payload,'$.isbn'))), publisher=COALESCE(publisher,JSON_UNQUOTE(JSON_EXTRACT(payload,'$.publisher'))), publication_year=COALESCE(publication_year,CAST(JSON_UNQUOTE(JSON_EXTRACT(payload,'$.publicationYear')) AS UNSIGNED)), category=COALESCE(category,JSON_UNQUOTE(JSON_EXTRACT(payload,'$.category'))), shelf_location=COALESCE(shelf_location,JSON_UNQUOTE(JSON_EXTRACT(payload,'$.shelfLocation'))), quantity=COALESCE(quantity,CAST(JSON_UNQUOTE(JSON_EXTRACT(payload,'$.quantity')) AS UNSIGNED)), requested_by=COALESCE(requested_by,JSON_UNQUOTE(JSON_EXTRACT(payload,'$.requestedBy'))), request_date=COALESCE(request_date,STR_TO_DATE(JSON_UNQUOTE(JSON_EXTRACT(payload,'$.requestDate')),'%Y-%m-%d')), status=COALESCE(status,JSON_UNQUOTE(JSON_EXTRACT(payload,'$.status'))), remarks=COALESCE(remarks,JSON_UNQUOTE(JSON_EXTRACT(payload,'$.remarks')))"},
            {"student_action_requests", "UPDATE student_action_requests SET request_id=COALESCE(request_id,JSON_UNQUOTE(JSON_EXTRACT(payload,'$.requestId'))), student_id=COALESCE(student_id,JSON_UNQUOTE(JSON_EXTRACT(payload,'$.studentId'))), request_type=COALESCE(request_type,JSON_UNQUOTE(JSON_EXTRACT(payload,'$.type'))), target_id=COALESCE(target_id,JSON_UNQUOTE(JSON_EXTRACT(payload,'$.targetId'))), details=COALESCE(details,JSON_UNQUOTE(JSON_EXTRACT(payload,'$.details'))), request_date=COALESCE(request_date,STR_TO_DATE(JSON_UNQUOTE(JSON_EXTRACT(payload,'$.requestDate')),'%Y-%m-%d')), status=COALESCE(status,JSON_UNQUOTE(JSON_EXTRACT(payload,'$.status'))), decision_note=COALESCE(decision_note,JSON_UNQUOTE(JSON_EXTRACT(payload,'$.decisionNote')))"},
            {"reviews", "UPDATE reviews SET review_id=COALESCE(review_id,JSON_UNQUOTE(JSON_EXTRACT(payload,'$.reviewId'))), book_id=COALESCE(book_id,JSON_UNQUOTE(JSON_EXTRACT(payload,'$.bookId'))), student_name=COALESCE(student_name,JSON_UNQUOTE(JSON_EXTRACT(payload,'$.studentName'))), rating=COALESCE(rating,CAST(JSON_UNQUOTE(JSON_EXTRACT(payload,'$.rating')) AS UNSIGNED)), comment=COALESCE(comment,JSON_UNQUOTE(JSON_EXTRACT(payload,'$.comment')))"},
            {"fines", "UPDATE fines SET fine_id=COALESCE(fine_id,JSON_UNQUOTE(JSON_EXTRACT(payload,'$.fineId'))), loan_id=COALESCE(loan_id,JSON_UNQUOTE(JSON_EXTRACT(payload,'$.loanId'))), student_id=COALESCE(student_id,JSON_UNQUOTE(JSON_EXTRACT(payload,'$.studentId'))), overdue_days=COALESCE(overdue_days,CAST(JSON_UNQUOTE(JSON_EXTRACT(payload,'$.overdueDays')) AS UNSIGNED)), daily_rate=COALESCE(daily_rate,CAST(JSON_UNQUOTE(JSON_EXTRACT(payload,'$.dailyRate')) AS DECIMAL(10,2))), amount=COALESCE(amount,CAST(JSON_UNQUOTE(JSON_EXTRACT(payload,'$.amount')) AS DECIMAL(10,2))), issued_date=COALESCE(issued_date,STR_TO_DATE(JSON_UNQUOTE(JSON_EXTRACT(payload,'$.issuedDate')),'%Y-%m-%d')), paid_date=COALESCE(paid_date,STR_TO_DATE(JSON_UNQUOTE(JSON_EXTRACT(payload,'$.paidDate')),'%Y-%m-%d')), status=COALESCE(status,JSON_UNQUOTE(JSON_EXTRACT(payload,'$.status')))"},
            {"notifications", "UPDATE notifications SET notification_id=COALESCE(notification_id,JSON_UNQUOTE(JSON_EXTRACT(payload,'$.notificationId'))), user_id=COALESCE(user_id,JSON_UNQUOTE(JSON_EXTRACT(payload,'$.userId'))), message=COALESCE(message,JSON_UNQUOTE(JSON_EXTRACT(payload,'$.message'))), reference_id=COALESCE(reference_id,JSON_UNQUOTE(JSON_EXTRACT(payload,'$.referenceId'))), created_at=COALESCE(created_at,STR_TO_DATE(REPLACE(JSON_UNQUOTE(JSON_EXTRACT(payload,'$.createdAt')),'T',' '),'%Y-%m-%d %H:%i:%s')), is_read=COALESCE(is_read,JSON_EXTRACT(payload,'$.read'))"},
            {"audit_logs", "UPDATE audit_logs SET log_id=COALESCE(log_id,JSON_UNQUOTE(JSON_EXTRACT(payload,'$.logId'))), user_id=COALESCE(user_id,JSON_UNQUOTE(JSON_EXTRACT(payload,'$.userId'))), action_name=COALESCE(action_name,JSON_UNQUOTE(JSON_EXTRACT(payload,'$.action'))), entity_type=COALESCE(entity_type,JSON_UNQUOTE(JSON_EXTRACT(payload,'$.entityType'))), entity_id=COALESCE(entity_id,JSON_UNQUOTE(JSON_EXTRACT(payload,'$.entityId'))), details=COALESCE(details,JSON_UNQUOTE(JSON_EXTRACT(payload,'$.details'))), logged_at=COALESCE(logged_at,STR_TO_DATE(REPLACE(JSON_UNQUOTE(JSON_EXTRACT(payload,'$.timestamp')),'T',' '),'%Y-%m-%d %H:%i:%s'))"},
            {"notification_events", "UPDATE notification_events SET event_reference=COALESCE(event_reference,JSON_UNQUOTE(payload))"}
        };
        for (String[] migration : updates) {
            String table = migration[0];
            if (!columnExists(c, table, "payload")) continue;
            try (PreparedStatement update = c.prepareStatement(migration[1])) {
                update.executeUpdate();
            }
            if ("books".equals(table)) {
                String copiesSql = "INSERT INTO book_copies (book_id, copy_index, copy_id, status) "
                        + "SELECT b.book_id, c.copy_index - 1, c.copy_id, c.status "
                        + "FROM books b JOIN JSON_TABLE(b.payload, '$.copies[*]' "
                        + "COLUMNS (copy_index FOR ORDINALITY, copy_id VARCHAR(50) PATH '$.copyId', "
                        + "status VARCHAR(30) PATH '$.status')) AS c "
                        + "ON DUPLICATE KEY UPDATE copy_id=VALUES(copy_id), status=VALUES(status)";
                try (PreparedStatement copyBooks = c.prepareStatement(copiesSql)) {
                    copyBooks.executeUpdate();
                }
            }
            try (PreparedStatement drop = c.prepareStatement(
                    "ALTER TABLE `" + table + "` DROP COLUMN payload")) {
                drop.executeUpdate();
            }
        }
    }

    private String tableName(String table) throws DataAccessException {
        switch (table) {
            case "students": case "books": case "loans": case "reservations":
            case "acquisition_requests": case "student_action_requests": case "reviews":
            case "fines": case "notifications": case "notification_events": case "audit_logs":
                return table;
            default: throw new DataAccessException("Unknown MySQL table: " + table);
        }
    }

    private Connection getConnection() throws SQLException {
        try {
            Class.forName("com.mysql.cj.jdbc.Driver");
        } catch (ClassNotFoundException e) {
            throw new SQLException("MySQL Connector/J is missing from the runtime classpath. "
                    + "Run the Maven project or use java -jar target/booksphere-1.0.0.jar.", e);
        }
        Properties config = new Properties();
        try (java.io.InputStream input = java.nio.file.Files.newInputStream(
                java.nio.file.Paths.get("config", "database.properties"))) {
            config.load(input);
        } catch (java.io.IOException ignored) { }
        String url = setting(config, "url", "BOOKSPHERE_DB_URL",
                "jdbc:mysql://localhost:3306/booksphere?createDatabaseIfNotExist=true&serverTimezone=UTC&connectTimeout=5000&socketTimeout=10000");
        String user = setting(config, "user", "BOOKSPHERE_DB_USER", "root");
        String password = setting(config, "password", "BOOKSPHERE_DB_PASSWORD", "");
        return DriverManager.getConnection(url, user, password);
    }

    private String setting(Properties p, String key, String env, String fallback) {
        String value = System.getenv(env);
        if (value == null || value.trim().isEmpty()) value = p.getProperty(key);
        return value == null || value.trim().isEmpty() ? fallback : value.trim();
    }

    private Date sqlDate(LocalDate date) {
        return date == null ? null : Date.valueOf(date);
    }

    private LocalDate localDate(Date date) {
        return date == null ? null : date.toLocalDate();
    }

    private DataAccessException databaseError(String action, String table, SQLException cause) {
        return new DataAccessException("Could not " + action + " MySQL table " + table
                + ": " + cause.getMessage(), cause);
    }
}
