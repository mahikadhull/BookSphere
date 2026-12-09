package main;

import dao.AcquisitionDAO;
import dao.BookDAO;
import dao.LoanDAO;
import dao.ReservationDAO;
import dao.StudentRequestDAO;
import dao.StudentDAO;
import exception.DataAccessException;
import exception.StudentNotFoundException;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Scanner;
import model.AcquisitionRequest;
import model.AuditLog;
import model.Book;
import model.Librarian;
import model.Student;
import model.StudentRequest;
import model.User;
import service.AcquisitionService;
import service.AuditService;
import service.AuthenticationService;
import service.BookService;
import service.CirculationService;
import service.NotificationService;
import service.ReportService;
import service.ReservationService;
import service.StudentRequestService;
import service.StudentService;
import ui.AdminMenu;
import ui.Menu;
import ui.StudentMenu;


/** Main entry point for the BookSphere Library Management System. */
public class MainApplication {

    public static void main(String[] args) {
        try {
            runApplication();
        } catch (DataAccessException e) {
            System.err.println("Application storage error: " + e.getMessage());
        } catch (NoSuchElementException e) {
            System.out.println("\nInput ended. Exiting BookSphere.");
        }
    }

    private static void runApplication() throws DataAccessException {
        Scanner scanner = new Scanner(System.in);
        try {

        StudentDAO studentDAO = new StudentDAO();
        BookDAO bookDAO = new BookDAO();
        LoanDAO loanDAO = new LoanDAO();
        ReservationDAO reservationDAO = new ReservationDAO();
        StudentService studentService = new StudentService(studentDAO);
        BookService bookService = new BookService(bookDAO);
        NotificationService notificationService = new NotificationService();
        AuditService auditService = new AuditService();
        CirculationService circulationService = new CirculationService(
                loanDAO, bookDAO, studentDAO, reservationDAO, notificationService);
        ReservationService reservationService = new ReservationService(
                reservationDAO, bookDAO, studentDAO, notificationService);
        StudentRequestService studentRequestService =
                new StudentRequestService(new StudentRequestDAO(),
                        studentDAO, bookDAO, loanDAO, reservationDAO,
                        circulationService, reservationService, notificationService);

        Librarian librarian = new Librarian(
                "A001", "Library Admin", "admin@booksphere.com",
                "admin123", "EMP001", "Administrator");

        // Demo account for testing.
        if (!studentService.emailExists("student@booksphere.com")) {
            studentService.registerStudent(new Student(
                    "S001", "Demo Student", "student@booksphere.com",
                    "student123", "STU001", "CSE", 2));
        }

        AuthenticationService authenticationService =
                new AuthenticationService(studentDAO, librarian);

        AcquisitionService acquisitionService = new AcquisitionService(
                new AcquisitionDAO(), bookDAO, auditService, reservationDAO,
                notificationService);
        ReportService reportService = new ReportService(
                bookDAO, studentDAO, loanDAO, new AcquisitionDAO(), auditService);

        Menu menu = new Menu();
        AdminMenu adminMenu = new AdminMenu();
        StudentMenu studentMenu = new StudentMenu(scanner, bookService,
                circulationService, reservationService, acquisitionService,
                notificationService, studentRequestService);

        System.out.println("================================");
        System.out.println("       WELCOME TO BOOKSPHERE");
        System.out.println("================================");

        boolean running = true;
        while (running) {
            menu.displayMenu();
            int choice = readInt(scanner);

            switch (choice) {
                case 1:
                    login(scanner, authenticationService, adminMenu, studentMenu,
                            studentService, bookService, acquisitionService, auditService,
                            reportService, studentRequestService, true);
                    break;
                case 2:
                    login(scanner, authenticationService, adminMenu, studentMenu,
                            studentService, bookService, acquisitionService, auditService,
                            reportService, studentRequestService, false);
                    break;
                case 3:
                    registerStudent(scanner, studentService);
                    break;
                case 4:
                    running = false;
                    System.out.println("Thank you for using BookSphere.");
                    System.out.println("We wish to see you back soon! :)");
                    break;
                default:
                    System.out.println("Invalid choice. Please select 1, 2, 3 or 4.");
            }
        }
        } finally {
            scanner.close();
        }
    }

    private static int readInt(Scanner scanner) {
        while (true) {
            if (!scanner.hasNext()) {
                throw new NoSuchElementException("Input ended.");
            }
            if (scanner.hasNextInt()) {
                int value = scanner.nextInt();
                scanner.nextLine();
                return value;
            }
            System.out.print("Please enter a valid number: ");
            scanner.nextLine();
        }
    }

    private static void registerStudent(Scanner scanner, StudentService studentService) {
        System.out.println("\n========== STUDENT REGISTRATION ==========");
        System.out.print("Enter student ID: ");
        String userId = scanner.nextLine().trim();
        System.out.print("Enter name: ");
        String name = scanner.nextLine().trim();
        System.out.print("Enter email: ");
        String email = scanner.nextLine().trim();
        System.out.print("Enter password: ");
        String password = scanner.nextLine();
        System.out.print("Enter roll number: ");
        String rollNumber = scanner.nextLine().trim();
        System.out.print("Enter department: ");
        String department = scanner.nextLine().trim();
        System.out.print("Enter academic year (1-4): ");
        int academicYear = readInt(scanner);

        try {
            studentService.registerStudent(new Student(userId, name, email, password,
                    rollNumber, department, academicYear));
            System.out.println("\nRegistration successful! You can now log in.");
        } catch (IllegalArgumentException e) {
            System.out.println("Registration failed: " + e.getMessage());
        } catch (DataAccessException e) {
            System.out.println("Could not save registration: " + e.getMessage());
        }
    }

    private static void login(Scanner scanner,
                              AuthenticationService authenticationService,
                              AdminMenu adminMenu,
                              StudentMenu studentMenu,
                              StudentService studentService,
                              BookService bookService,
                              AcquisitionService acquisitionService,
                              AuditService auditService,
                              ReportService reportService,
                              StudentRequestService studentRequestService,
                              boolean adminLogin) {
        System.out.print("Enter email: ");
        String email = scanner.nextLine().trim();
        System.out.print("Enter password: ");
        String password = scanner.nextLine();

        User user;
        try {
            user = authenticationService.login(email, password);
        } catch (DataAccessException e) {
            System.out.println("Could not read student records: " + e.getMessage());
            return;
        }
        if (user == null) {
            System.out.println("Invalid email or password.");
            return;
        }

        if (adminLogin && user instanceof Librarian) {
            System.out.println("\nWelcome, " + user.getName() + "!");
            boolean loggedIn = true;
            while (loggedIn) {
                adminMenu.displayAdminMenu();
                int choice = readInt(scanner);
                try {
                    switch (choice) {
                        case 1: manageBooks(scanner, bookService); break;
                        case 2: manageStudents(scanner, studentService); break;
                        case 3: displayBooks(bookService); break;
                        case 4: displayStudents(studentService); break;
                        case 5: displayReports(reportService); break;
                        case 6: manageRequests(scanner, acquisitionService,
                                studentRequestService, user.getUserId()); break;
                        case 7: displayAuditLogs(auditService); break;
                        case 8: displayAllReports(reportService); break;
                        case 9:
                            loggedIn = false;
                            System.out.println("Admin logged out successfully.");
                            break;
                        default: System.out.println("Invalid choice. Please try again.");
                    }
                } catch (DataAccessException e) {
                    System.out.println("Book storage error: " + e.getMessage());
                } catch (IllegalArgumentException e) {
                    System.out.println("Invalid data: " + e.getMessage());
                }
            }
        } else if (!adminLogin && user instanceof Student) {
            System.out.println("\nWelcome, " + user.getName() + "!");
            studentMenu.displayMenu((Student) user);
        } else {
            System.out.println(adminLogin
                    ? "This account is not an admin account."
                    : "This account is not a student account.");
        }
    }

    private static void manageBooks(Scanner scanner, BookService bookService)
            throws DataAccessException {
        boolean back = false;
        while (!back) {
            System.out.println("\n========== MANAGE BOOKS ==========");
            System.out.println("1. Add Book\n2. Update Book\n3. Delete Book\n4. Search Book\n5. Back");
            System.out.print("Enter your choice: ");
            int choice = readInt(scanner);
            switch (choice) {
                case 1: {
                    System.out.print("Book ID: "); String id = scanner.nextLine().trim();
                    System.out.print("Title: "); String title = scanner.nextLine().trim();
                    System.out.print("Author: "); String author = scanner.nextLine().trim();
                    System.out.print("ISBN: "); String isbn = scanner.nextLine().trim();
                    System.out.print("Publisher: "); String publisher = scanner.nextLine().trim();
                    System.out.print("Publication year: "); int year = readInt(scanner);
                    System.out.print("Category: "); String categoryName = scanner.nextLine().trim();
                    System.out.print("Floor: "); String floor = scanner.nextLine().trim();
                    System.out.print("Rack number: "); String rack = scanner.nextLine().trim();
                    System.out.print("Shelf number: "); String shelf = scanner.nextLine().trim();
                    System.out.print("Number of copies: "); int copies = readInt(scanner);
                    if (bookService.addBook(id, title, author, isbn, publisher,
                            year, categoryName, floor, rack, shelf, copies))
                        System.out.println("Book added successfully.");
                    else System.out.println("A book with this ID already exists.");
                    break;
                }
                case 2: {
                    System.out.print("Enter book ID to update: ");
                    String id = scanner.nextLine().trim();
                    if (bookService.getBookById(id) == null) {
                        System.out.println("Book not found.");
                        break;
                    }
                    System.out.print("New title: "); String title = scanner.nextLine().trim();
                    System.out.print("New author: "); String author = scanner.nextLine().trim();
                    System.out.print("New ISBN: "); String isbn = scanner.nextLine().trim();
                    System.out.print("New publisher: "); String publisher = scanner.nextLine().trim();
                    System.out.print("New publication year: "); int year = readInt(scanner);
                    System.out.println(bookService.updateBook(id, title, author,
                            isbn, publisher, year)
                            ? "Book updated successfully." : "Book not found.");
                    break;
                }
                case 3:
                    System.out.print("Enter book ID to delete: ");
                    System.out.println(bookService.deleteBook(scanner.nextLine().trim())
                            ? "Book deleted successfully." : "Book not found.");
                    break;
                case 4:
                    System.out.print("Enter title, author or ISBN: ");
                    List<Book> matches = bookService.searchBooks(scanner.nextLine().trim());
                    if (matches.isEmpty()) System.out.println("No matching books found.");
                    else for (Book book : matches) System.out.println("\n" + book + "\n----------------");
                    break;
                case 5: back = true; break;
                default: System.out.println("Invalid choice.");
            }
        }
    }

    private static void manageStudents(Scanner scanner, StudentService studentService)
            throws DataAccessException {
        boolean back = false;
        while (!back) {
            System.out.println("\n========== MANAGE STUDENTS ==========");
            System.out.println("1. Add Student\n2. Update Student\n3. Delete Student\n4. Search Student\n5. Back");
            System.out.print("Enter your choice: ");
            int choice = readInt(scanner);
            switch (choice) {
                case 1: registerStudent(scanner, studentService); break;
                case 2: {
                    System.out.print("Enter roll number of student to update: ");
                    String roll = scanner.nextLine().trim();
                    Student student;
                    try {
                        student = studentService.getStudentByRollNumber(roll);
                    } catch (StudentNotFoundException e) {
                        System.out.println(e.getMessage());
                        break;
                    }
                    System.out.print("New name: "); String name = scanner.nextLine().trim();
                    System.out.print("New email: "); String email = scanner.nextLine().trim();
                    System.out.print("New department: "); String department = scanner.nextLine().trim();
                    System.out.print("New academic year (1-4): ");
                    int year = readInt(scanner);
                    Student updatedStudent = new Student(student.getUserId(), name,
                            email, student.getPassword(), student.getRollNumber(),
                            department, year);
                    updatedStudent.setBorrowedBookCount(
                            student.getBorrowedBookCount());
                    try {
                        studentService.updateStudent(roll, updatedStudent);
                        System.out.println("Student updated successfully.");
                    } catch (StudentNotFoundException
                            | IllegalArgumentException e) {
                        System.out.println("Update failed: " + e.getMessage());
                    }
                    break;
                }
                case 3: {
                    System.out.print("Enter roll number to delete: ");
                    try {
                        studentService.deleteStudentByRollNumber(scanner.nextLine().trim());
                        System.out.println("Student deleted successfully.");
                    } catch (StudentNotFoundException e) {
                        System.out.println(e.getMessage());
                    }
                    break;
                }
                case 4: {
                    System.out.print("Enter roll number: ");
                    try {
                        printStudent(studentService.getStudentByRollNumber(
                                scanner.nextLine().trim()));
                    } catch (StudentNotFoundException e) {
                        System.out.println(e.getMessage());
                    }
                    break;
                }
                case 5: back = true; break;
                default: System.out.println("Invalid choice.");
            }
        }
    }

    private static void displayBooks(BookService bookService) throws DataAccessException {
        List<Book> books = bookService.getAllBooks();
        System.out.println("\n========== ALL BOOKS ==========");
        if (books.isEmpty()) System.out.println("No books have been added yet.");
        else for (Book book : books) System.out.println("\n" + book + "\n----------------------------");
    }

    private static void displayStudents(StudentService studentService)
            throws DataAccessException {
        System.out.println("\n========== ALL STUDENTS ==========");
        List<Student> students = studentService.getAllStudents();
        if (students.isEmpty()) System.out.println("No students are registered.");
        else for (Student student : students) printStudent(student);
    }

    private static void printStudent(Student student) {
        System.out.println("Student ID: " + student.getUserId()
                + "\nName: " + student.getName()
                + "\nEmail: " + student.getEmail()
                + "\nRoll Number: " + student.getRollNumber()
                + "\nDepartment: " + student.getDepartment()
                + "\nAcademic Year: " + student.getAcademicYear()
                + "\nBorrowed Books: " + student.getBorrowedBookCount()
                + "\n----------------------------");
    }

    private static void manageRequests(Scanner scanner,
            AcquisitionService acquisitionService,
            StudentRequestService studentRequestService,
            String librarianId)
            throws DataAccessException {
        boolean back = false;
        while (!back) {
            System.out.println("\n========== STUDENT REQUESTS AND ACQUISITIONS ==========");
            System.out.println("1. View pending requests");
            System.out.println("2. View all requests");
            System.out.println("3. Approve student request");
            System.out.println("4. Reject student request");
            System.out.println("5. Approve acquisition request");
            System.out.println("6. Reject acquisition request");
            System.out.println("7. Back");
            System.out.print("Enter your choice: ");
            int choice = readInt(scanner);
            switch (choice) {
                case 1:
                    printRequestLists(
                            studentRequestService.getPendingRequests(),
                            acquisitionService.getPendingRequests(),
                            "PENDING REQUESTS");
                    break;
                case 2:
                    printRequestLists(
                            studentRequestService.getAllRequests(),
                            acquisitionService.getAllRequests(),
                            "ALL REQUESTS");
                    break;
                case 3:
                    System.out.print("Student request ID to approve: ");
                    try {
                        studentRequestService.approveRequest(
                                scanner.nextLine().trim(), librarianId);
                        System.out.println("Student request approved and completed.");
                    } catch (IllegalArgumentException | IllegalStateException e) {
                        System.out.println("Could not approve request: " + e.getMessage());
                    }
                    break;
                case 4: {
                    System.out.print("Student request ID to reject: ");
                    String id = scanner.nextLine().trim();
                    System.out.print("Reason: ");
                    String reason = scanner.nextLine().trim();
                    try {
                        studentRequestService.rejectRequest(id, librarianId, reason);
                        System.out.println("Student request rejected.");
                    } catch (IllegalArgumentException | IllegalStateException e) {
                        System.out.println("Could not reject request: " + e.getMessage());
                    }
                    break;
                }
                case 5:
                    System.out.print("Acquisition request ID to approve: ");
                    try {
                        if (acquisitionService.approveRequest(
                                scanner.nextLine().trim(), librarianId)) {
                            System.out.println("Acquisition request approved and inventory updated.");
                        }
                    } catch (IllegalArgumentException | IllegalStateException e) {
                        System.out.println("Could not approve request: " + e.getMessage());
                    }
                    break;
                case 6: {
                    System.out.print("Acquisition request ID to reject: ");
                    String id = scanner.nextLine().trim();
                    System.out.print("Reason: ");
                    String reason = scanner.nextLine().trim();
                    try {
                        if (acquisitionService.rejectRequest(id, librarianId, reason)) {
                            System.out.println("Acquisition request rejected.");
                        }
                    } catch (IllegalArgumentException | IllegalStateException e) {
                        System.out.println("Could not reject request: " + e.getMessage());
                    }
                    break;
                }
                case 7: back = true; break;
                default: System.out.println("Invalid choice.");
            }
        }
    }

    private static void printRequestLists(List<StudentRequest> studentRequests,
            List<AcquisitionRequest> acquisitionRequests, String heading) {
        System.out.println("\n========== " + heading + " ==========");
        if (studentRequests.isEmpty() && acquisitionRequests.isEmpty()) {
            System.out.println("No requests found.");
            return;
        }
        System.out.println("\n--- Student Requests ---");
        if (studentRequests.isEmpty()) {
            System.out.println("No student requests.");
        } else {
            for (StudentRequest request : studentRequests) {
                System.out.println("\n" + request + "\n----------------------------");
            }
        }
        System.out.println("\n--- Acquisition Requests ---");
        if (acquisitionRequests.isEmpty()) {
            System.out.println("No acquisition requests.");
        } else {
            for (AcquisitionRequest request : acquisitionRequests) {
                System.out.println("\n" + request + "\n----------------------------");
            }
        }
    }

    private static void displayAuditLogs(AuditService auditService)
            throws DataAccessException {
        List<AuditLog> logs = auditService.getAllLogs();
        System.out.println("\n========== AUDIT LOGS ==========");
        if (logs.isEmpty()) {
            System.out.println("No audit records found.");
            return;
        }
        for (AuditLog log : logs) System.out.println(log);
    }

    private static void displayReports(ReportService reportService)
            throws DataAccessException {
        System.out.println(reportService.generateInventoryReport());
        System.out.println("\n" + reportService.generateStudentReport());
    }

    private static void displayAllReports(ReportService reportService)
            throws DataAccessException {
        System.out.println(reportService.generateFullReport());
        System.out.println("\n" + reportService.generateAuditReport());
    }
}
