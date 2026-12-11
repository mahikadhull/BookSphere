CREATE DATABASE IF NOT EXISTS booksphere
    CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE booksphere;

CREATE TABLE IF NOT EXISTS students (
    record_index INT PRIMARY KEY,
    user_id VARCHAR(40), name VARCHAR(120), email VARCHAR(160),
    password VARCHAR(255), roll_number VARCHAR(60), department VARCHAR(100),
    academic_year INT, borrowed_book_count INT
);

CREATE TABLE IF NOT EXISTS books (
    record_index INT PRIMARY KEY,
    book_id VARCHAR(40), title VARCHAR(255), author VARCHAR(180),
    isbn VARCHAR(40), publisher VARCHAR(180), publication_year INT,
    category_id VARCHAR(40), category_name VARCHAR(100),
    category_description VARCHAR(255), location_id VARCHAR(40),
    rack_number VARCHAR(40), shelf_number VARCHAR(40), floor VARCHAR(40)
);

CREATE TABLE IF NOT EXISTS book_copies (
    book_id VARCHAR(40), copy_index INT, copy_id VARCHAR(50), status VARCHAR(30),
    PRIMARY KEY (book_id, copy_index)
);

CREATE TABLE IF NOT EXISTS loans (
    record_index INT PRIMARY KEY,
    loan_id VARCHAR(50), student_id VARCHAR(40), book_id VARCHAR(40),
    copy_id VARCHAR(50), issue_date DATE, due_date DATE,
    return_date DATE NULL, status VARCHAR(30)
);

CREATE TABLE IF NOT EXISTS reservations (
    record_index INT PRIMARY KEY,
    reservation_id VARCHAR(50), student_id VARCHAR(40), book_id VARCHAR(40),
    reservation_date DATE, expiry_date DATE, status VARCHAR(30)
);

CREATE TABLE IF NOT EXISTS acquisition_requests (
    record_index INT PRIMARY KEY,
    request_id VARCHAR(50), title VARCHAR(255), author VARCHAR(180),
    isbn VARCHAR(40), publisher VARCHAR(180), publication_year INT,
    category VARCHAR(100), shelf_location VARCHAR(100), quantity INT,
    requested_by VARCHAR(40), request_date DATE, status VARCHAR(30), remarks TEXT
);

CREATE TABLE IF NOT EXISTS student_action_requests (
    record_index INT PRIMARY KEY,
    request_id VARCHAR(50), student_id VARCHAR(40), request_type VARCHAR(40),
    target_id VARCHAR(50), details TEXT, request_date DATE,
    status VARCHAR(30), decision_note TEXT
);

CREATE TABLE IF NOT EXISTS reviews (
    record_index INT PRIMARY KEY,
    review_id VARCHAR(50), book_id VARCHAR(40), student_name VARCHAR(120),
    rating INT, comment TEXT
);

CREATE TABLE IF NOT EXISTS fines (
    record_index INT PRIMARY KEY,
    fine_id VARCHAR(50), loan_id VARCHAR(50), student_id VARCHAR(40),
    overdue_days BIGINT, daily_rate DOUBLE, amount DOUBLE,
    issued_date DATE, paid_date DATE NULL, status VARCHAR(20)
);

CREATE TABLE IF NOT EXISTS notifications (
    record_index INT PRIMARY KEY,
    notification_id VARCHAR(50), user_id VARCHAR(40), message TEXT,
    reference_id VARCHAR(180), created_at DATETIME, is_read BOOLEAN
);

CREATE TABLE IF NOT EXISTS notification_events (
    record_index INT PRIMARY KEY,
    event_reference VARCHAR(180)
);

CREATE TABLE IF NOT EXISTS audit_logs (
    record_index INT PRIMARY KEY,
    log_id VARCHAR(50), user_id VARCHAR(40), action_name VARCHAR(60),
    entity_type VARCHAR(60), entity_id VARCHAR(60), details TEXT, logged_at DATETIME
);
