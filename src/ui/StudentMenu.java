package ui;

import exception.BookNotFoundException;
import exception.DataAccessException;
import exception.StudentNotFoundException;
import model.Book;
import model.Fine;
import model.Loan;
import model.Reservation;
import model.Student;
import service.BookService;
import service.CirculationService;
import service.FineService;
import service.ReservationService;
import model.AcquisitionRequest;
import model.Notification;
import model.StudentRequest;
import service.AcquisitionService;
import service.NotificationService;
import service.StudentRequestService;

import java.util.List;
import java.util.Scanner;

public class StudentMenu {

    private final InputHandler inputHandler;
    private final BookService bookService;
    private final CirculationService circulationService;
    private final ReservationService reservationService;
    private final FineService fineService;
    private final AcquisitionService acquisitionService;
    private final NotificationService notificationService;
    private final StudentRequestService studentRequestService;

    public StudentMenu(Scanner scanner, BookService bookService,
                       CirculationService circulationService,
                       ReservationService reservationService,
                       AcquisitionService acquisitionService,
                       NotificationService notificationService,
                       StudentRequestService studentRequestService,
                       FineService fineService) {
        if (bookService == null || circulationService == null
                || reservationService == null || acquisitionService == null
                || notificationService == null || studentRequestService == null
                || fineService == null) {
            throw new IllegalArgumentException("Student services cannot be null.");
        }
        inputHandler = new InputHandler(scanner);
        this.bookService = bookService;
        this.circulationService = circulationService;
        this.reservationService = reservationService;
        this.fineService = fineService;
        this.acquisitionService = acquisitionService;
        this.notificationService = notificationService;
        this.studentRequestService = studentRequestService;
    }

    public void displayMenu(Student student) {
        if (student == null) {
            System.out.println("No student is logged in.");
            return;
        }

        boolean running = true;
        while (running) {
            try {
                refreshDueNotifications(student);
                refreshRequestNotifications(student);
            } catch (DataAccessException e) {
                System.out.println("Could not refresh due-date notifications: "
                        + e.getMessage());
            }
            System.out.println("\n================================");
            System.out.println("          STUDENT MENU");
            System.out.println("================================");
            System.out.println("Welcome, " + student.getName());
            displayUnreadNotificationCount(student);
            System.out.println("1. View My Profile");
            System.out.println("2. View All Books");
            System.out.println("3. Search Books");
            System.out.println("4. Request to Borrow a Book");
            System.out.println("5. View Loans or Request a Return");
            System.out.println("6. Request a Reservation");
            System.out.println("7. View Reservations or Request Cancellation");
            System.out.println("8. Submit Acquisition Request");
            System.out.println("9. Submit Other Student Request");
            System.out.println("10. View My Requests");
            System.out.println("11. View My Notifications");
            System.out.println("12. View or Pay Fines");
            System.out.println("13. Logout");

            int choice = inputHandler.getIntInput("Enter your choice: ");
            try {
                switch (choice) {
                    case 1:
                        refreshBorrowedCount(student);
                        displayProfile(student);
                        break;
                    case 2:
                        displayBooks(bookService.getAllBooks());
                        break;
                    case 3:
                        searchBooks();
                        break;
                    case 4:
                        borrowBook(student);
                        break;
                    case 5:
                        viewOrReturnLoans(student);
                        break;
                    case 6:
                        reserveBook(student);
                        break;
                    case 7:
                        viewOrCancelReservations(student);
                        break;
                    case 8:
                        requestAcquisition(student);
                        break;
                    case 9:
                        requestOther(student);
                        break;
                    case 10:
                        viewMyRequests(student);
                        break;
                    case 11:
                        viewNotifications(student);
                        break;
                    case 12:
                        manageFines(student);
                        break;
                    case 13:
                        running = false;
                        System.out.println("You have been logged out successfully.");
                        break;
                    default:
                        System.out.println("Invalid choice. Please try again.");
                }
            } catch (DataAccessException | BookNotFoundException
                     | StudentNotFoundException | IllegalArgumentException
                     | IllegalStateException e) {
                System.out.println("Could not complete that action: " + e.getMessage());
            }
        }
    }

    private void searchBooks() throws DataAccessException {
        System.out.println("Search by: 1. Title  2. Author  3. Category  4. Publication year");
        int field = inputHandler.getIntInput("Choose a search field: ");
        List<Book> matches;
        switch (field) {
            case 1:
                matches = bookService.searchBooksByTitle(
                        inputHandler.getNonEmptyInput("Title: "));
                break;
            case 2:
                matches = bookService.searchBooksByAuthor(
                        inputHandler.getNonEmptyInput("Author: "));
                break;
            case 3:
                matches = bookService.searchBooksByCategory(
                        inputHandler.getNonEmptyInput("Category: "));
                break;
            case 4:
                matches = bookService.searchBooksByPublicationYear(
                        inputHandler.getIntInput("Publication year: "));
                break;
            default:
                System.out.println("Invalid search field.");
                return;
        }
        displayBooks(matches);
    }

    private void borrowBook(Student student) throws DataAccessException {
        String bookId = inputHandler.getNonEmptyInput("Book ID to borrow: ");
        submitActionRequest(student, StudentRequest.BORROW, bookId);
    }

    private void viewOrReturnLoans(Student student)
            throws DataAccessException, BookNotFoundException,
                   StudentNotFoundException {
        List<Loan> loans = circulationService.getLoansByStudent(student.getUserId());
        if (loans.isEmpty()) {
            System.out.println("You have no loan records.");
            return;
        }
        for (Loan loan : loans) {
            System.out.println("\n" + loan + "\n----------------");
        }
        if (circulationService.getActiveLoansByStudent(student.getUserId()).isEmpty()) {
            return;
        }
        if (!inputHandler.getYesNoInput("Request admin approval to return a book? (yes/no): ")) {
            return;
        }

        String loanId = inputHandler.getNonEmptyInput("Loan ID to return: ");
        Loan ownedActiveLoan = null;
        for (Loan loan : circulationService.getActiveLoansByStudent(student.getUserId())) {
            if (loan.getLoanId().equalsIgnoreCase(loanId)) {
                ownedActiveLoan = loan;
                break;
            }
        }
        if (ownedActiveLoan == null) {
            System.out.println("That is not one of your active loans.");
            return;
        }
        submitActionRequest(student, StudentRequest.RETURN,
                ownedActiveLoan.getLoanId());
    }

    private void reserveBook(Student student) throws DataAccessException {
        String bookId = inputHandler.getNonEmptyInput("Book ID to reserve: ");
        submitActionRequest(student, StudentRequest.RESERVE, bookId);
    }

    private void viewOrCancelReservations(Student student)
            throws DataAccessException {
        List<Reservation> reservations =
                reservationService.getReservationsByStudent(student.getUserId());
        if (reservations.isEmpty()) {
            System.out.println("You have no reservations.");
            return;
        }
        for (Reservation reservation : reservations) {
            System.out.println("\n" + reservation + "\n----------------");
        }
        if (reservationService.getPendingReservationsByStudent(
                student.getUserId()).isEmpty()) {
            return;
        }
        if (!inputHandler.getYesNoInput(
                "Request admin approval to cancel a reservation? (yes/no): ")) {
            return;
        }

        String reservationId = inputHandler.getNonEmptyInput(
                "Reservation ID to cancel: ");
        Reservation ownedReservation = reservationService.getReservationById(reservationId);
        if (ownedReservation == null
                || !ownedReservation.getStudentId().equalsIgnoreCase(student.getUserId())
                || !ownedReservation.isPending()) {
            System.out.println("That is not your pending reservation.");
            return;
        }
        submitActionRequest(student, StudentRequest.CANCEL_RESERVATION,
                reservationId);
    }

    private void requestAcquisition(Student student) throws DataAccessException {
        String title = inputHandler.getNonEmptyInput("Book title: ");
        String author = inputHandler.getNonEmptyInput("Author: ");
        String isbn = inputHandler.getStringInput("ISBN (optional): ").trim();
        String publisher = inputHandler.getStringInput("Publisher (optional): ").trim();
        int year = inputHandler.getIntInput("Publication year: ");
        String category = inputHandler.getStringInput("Category (optional): ").trim();
        String shelf = inputHandler.getStringInput("Preferred shelf (optional): ").trim();
        int quantity = inputHandler.getIntInput("Number of copies requested: ");

        AcquisitionRequest request = new AcquisitionRequest(title, author, isbn,
                publisher, year, category, shelf, quantity, student.getUserId());
        acquisitionService.submitRequest(request);
        System.out.println("Acquisition request submitted for admin approval. Request ID: "
                + request.getRequestId());
    }

    private void requestOther(Student student) throws DataAccessException {
        String details = inputHandler.getNonEmptyInput(
                "Describe your library request: ");
        StudentRequest request = studentRequestService.submitOtherRequest(
                student.getUserId(), details);
        System.out.println("Student request submitted for admin approval. Request ID: "
                + request.getRequestId());
    }

    private void viewMyRequests(Student student) throws DataAccessException {
        boolean found = false;
        System.out.println("\n========== MY STUDENT REQUESTS ==========");
        List<StudentRequest> studentRequests =
                studentRequestService.getRequestsByStudent(student.getUserId());
        for (StudentRequest request : studentRequests) {
            System.out.println("\n" + request + "\n----------------");
            found = true;
        }

        System.out.println("\n========== MY ACQUISITION REQUESTS ==========");
        for (AcquisitionRequest request : acquisitionService.getAllRequests()) {
            if (request.getRequestedBy() != null
                    && request.getRequestedBy().equalsIgnoreCase(student.getUserId())) {
                System.out.println("\n" + request + "\n----------------");
                found = true;
            }
        }
        if (!found) {
            System.out.println("You have no requests.");
        }

        boolean hasPendingAction = false;
        for (StudentRequest request : studentRequests) {
            if (request.isPending()) {
                hasPendingAction = true;
                break;
            }
        }
        if (hasPendingAction && inputHandler.getYesNoInput(
                "Cancel a pending library action request? (yes/no): ")) {
            String id = inputHandler.getNonEmptyInput("Request ID to cancel: ");
            if (studentRequestService.cancelRequest(student.getUserId(), id)) {
                System.out.println("Request cancelled.");
            } else {
                System.out.println("That is not your pending request.");
            }
        }
    }

    private void submitActionRequest(Student student, String type, String targetId)
            throws DataAccessException {
        StudentRequest request = studentRequestService.submitRequest(
                student.getUserId(), type, targetId);
        System.out.println("Student request submitted for admin approval. Request ID: "
                + request.getRequestId());
    }

    private void viewNotifications(Student student) throws DataAccessException {
        refreshDueNotifications(student);
        refreshRequestNotifications(student);
        List<Notification> notifications =
                notificationService.getNotificationsForUser(student.getUserId());
        if (notifications.isEmpty()) {
            System.out.println("You have no notifications.");
        } else {
            for (Notification notification : notifications) {
                System.out.println("\n" + notification + "\n----------------");
            }
        }

        System.out.println("1. Mark all as read");
        System.out.println("2. Clear all notifications");
        System.out.println("3. Back");
        int choice = inputHandler.getIntInput("Choose an option: ");
        if (choice == 1) {
            int count = notificationService.markAllAsRead(student.getUserId());
            System.out.println(count + " notification(s) marked as read.");
        } else if (choice == 2) {
            if (inputHandler.getYesNoInput("Delete all your notifications? (yes/no): ")) {
                int count = notificationService.clearAllNotifications(student.getUserId());
                System.out.println(count + " notification(s) cleared.");
            }
        } else if (choice != 3) {
            System.out.println("Invalid choice.");
        }
    }

    private void refreshDueNotifications(Student student)
            throws DataAccessException {
        reservationService.expireOldReservations();
        notificationService.notifyDueSoon(student.getUserId(),
                circulationService.getActiveLoansByStudent(student.getUserId()));
    }

    private void refreshRequestNotifications(Student student)
            throws DataAccessException {
        for (StudentRequest request : studentRequestService.getRequestsByStudent(
                student.getUserId())) {
            notificationService.notifyStudentRequestStatus(request);
        }
        for (AcquisitionRequest request : acquisitionService.getAllRequests()) {
            if (request.getRequestedBy() != null
                    && request.getRequestedBy().equalsIgnoreCase(student.getUserId())) {
                notificationService.notifyAcquisitionStatus(request);
            }
        }
    }

    private void displayUnreadNotificationCount(Student student) {
        try {
            int unreadCount = notificationService.getUnreadNotifications(
                    student.getUserId()).size();
            System.out.println("Unread notifications: " + unreadCount);
        } catch (DataAccessException e) {
            System.out.println("Could not load notification count.");
        }
    }

    private void displayBooks(List<Book> books) {
        if (books.isEmpty()) {
            System.out.println("No books found.");
            return;
        }
        for (Book book : books) {
            System.out.println("\n" + book + "\n----------------");
        }
    }

    private void refreshBorrowedCount(Student student) throws DataAccessException {
        student.setBorrowedBookCount(
                circulationService.getActiveLoansByStudent(student.getUserId()).size());
    }

    private void displayProfile(Student student) {
        System.out.println("\n================================");
        System.out.println("         STUDENT PROFILE");
        System.out.println("================================");
        System.out.println("User ID: " + student.getUserId());
        System.out.println("Name: " + student.getName());
        System.out.println("Email: " + student.getEmail());
        System.out.println("Roll Number: " + student.getRollNumber());
        System.out.println("Department: " + student.getDepartment());
        System.out.println("Academic Year: " + student.getAcademicYear());
        System.out.println("Borrowed Books: " + student.getBorrowedBookCount());
        System.out.println("================================");
    }

    private void manageFines(Student student) throws DataAccessException {
        fineService.syncOverdueFines();
        List<Fine> fines = fineService.getFinesByStudent(student.getUserId());
        System.out.println("\n========== MY FINES ==========");
        if (fines.isEmpty()) {
            System.out.println("You have no fines.");
            return;
        }
        for (Fine fine : fines) {
            System.out.println("\n" + fine + "\n----------------------------");
        }
        double totalUnpaid = fineService.getTotalUnpaidFine(student.getUserId());
        System.out.printf("Total Unpaid Fine: Rs. %.2f%n", totalUnpaid);
        if (totalUnpaid > 0) {
            String fineId = inputHandler.getStringInput(
                    "Enter Fine ID to pay (or press Enter to go back): ");
            if (!fineId.isEmpty()) {
                if (fineService.payFine(fineId)) {
                    System.out.println("Fine paid successfully.");
                } else {
                    System.out.println("Fine not found or already settled.");
                }
            }
        }
    }
}
