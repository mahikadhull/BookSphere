
package ui;

import exception.BookNotFoundException;
import exception.BookUnavailableException;
import exception.BorrowLimitExceededException;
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

import java.util.List;
import java.util.Scanner;

public class StudentMenu {

    private final InputHandler inputHandler;
    private final BookService bookService;
    private final CirculationService circulationService;
    private final ReservationService reservationService;
    private final FineService fineService;

    public StudentMenu(Scanner scanner) {
        this(scanner, new BookService(), new CirculationService(),
                new ReservationService(), new FineService());
    }

    public StudentMenu(Scanner scanner, BookService bookService,
                       CirculationService circulationService,
                       ReservationService reservationService,
                       FineService fineService) {
        this.inputHandler = new InputHandler(scanner);
        this.bookService = bookService;
        this.circulationService = circulationService;
        this.reservationService = reservationService;
        this.fineService = fineService;
    }

    public void displayMenu(Student student) {

        if (student == null) {
            System.out.println("No student is logged in.");
            return;
        }

        boolean running = true;

        while (running) {

            System.out.println("\n================================");
            System.out.println("          STUDENT MENU");
            System.out.println("================================");

            System.out.println("Welcome, " + student.getName());

            System.out.println("\n1. View My Profile");
            System.out.println("2. Search Books");
            System.out.println("3. Borrow a Book");
            System.out.println("4. Return a Book");
            System.out.println("5. View My Loans");
            System.out.println("6. Manage My Reservations");
            System.out.println("7. View & Pay My Fines");
            System.out.println("8. Logout");

            System.out.println("================================");

            int choice = inputHandler.getIntInput("Enter your choice: ");

            try {
                switch (choice) {
                    case 1:
                        displayProfile(student);
                        break;
                    case 2:
                        searchBooks();
                        break;
                    case 3:
                        borrowBook(student);
                        break;
                    case 4:
                        returnBook();
                        break;
                    case 5:
                        viewMyLoans(student);
                        break;
                    case 6:
                        manageReservations(student);
                        break;
                    case 7:
                        manageFines(student);
                        break;
                    case 8:
                        System.out.println("\nYou have been logged out successfully.");
                        running = false;
                        break;
                    default:
                        System.out.println("\nInvalid choice. Please try again.");
                }
            } catch (DataAccessException e) {
                System.out.println("Storage error: " + e.getMessage());
            }
        }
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

    private void searchBooks() throws DataAccessException {
        String keyword = inputHandler.getStringInput("Enter title, author or ISBN: ");
        List<Book> matches = bookService.searchBooks(keyword);
        if (matches.isEmpty()) {
            System.out.println("No matching books found.");
            return;
        }
        for (Book book : matches) {
            System.out.println("\n" + book + "\n----------------------------");
        }
    }

    private void borrowBook(Student student) throws DataAccessException {
        String bookId = inputHandler.getStringInput("Enter Book ID to borrow: ");
        try {
            Loan loan = circulationService.borrowBook(student.getUserId(), bookId);
            student.borrowBook();
            System.out.println("\nBook borrowed successfully!");
            System.out.println(loan);
        } catch (StudentNotFoundException | BookNotFoundException
                | BookUnavailableException | BorrowLimitExceededException e) {
            System.out.println("Cannot borrow book: " + e.getMessage());
        }
    }

    private void returnBook() throws DataAccessException {
        String loanId = inputHandler.getStringInput("Enter Loan ID to return: ");
        try {
            Loan returned = circulationService.returnBook(loanId);
            System.out.println("\nBook returned successfully!");
            System.out.println(returned);

            Fine fine = fineService.assessFineForLoan(returned);
            if (fine != null) {
                System.out.println("\nOverdue fine assessed:");
                System.out.println(fine);
            }
        } catch (BookNotFoundException | StudentNotFoundException | IllegalArgumentException e) {
            System.out.println("Cannot return book: " + e.getMessage());
        }
    }

    private void viewMyLoans(Student student) throws DataAccessException {
        List<Loan> loans = circulationService.getLoansByStudent(student.getUserId());
        System.out.println("\n========== MY LOANS ==========");
        if (loans.isEmpty()) {
            System.out.println("You have no loan records.");
            return;
        }
        for (Loan loan : loans) {
            System.out.println("\n" + loan + "\n----------------------------");
        }
    }

    private void manageReservations(Student student) throws DataAccessException {
        boolean back = false;
        while (!back) {
            System.out.println("\n========== MY RESERVATIONS ==========");
            System.out.println("1. Reserve a Book");
            System.out.println("2. View My Reservations");
            System.out.println("3. Cancel a Reservation");
            System.out.println("4. Back");
            int choice = inputHandler.getIntInput("Enter your choice: ");

            switch (choice) {
                case 1: {
                    String bookId = inputHandler.getStringInput("Enter Book ID to reserve: ");
                    try {
                        Reservation reservation = reservationService.placeReservation(
                                student.getUserId(), bookId);
                        System.out.println("\nReservation placed successfully!");
                        System.out.println(reservation);
                    } catch (StudentNotFoundException | BookNotFoundException
                            | BookUnavailableException | IllegalStateException e) {
                        System.out.println("Cannot place reservation: " + e.getMessage());
                    }
                    break;
                }
                case 2: {
                    List<Reservation> reservations =
                            reservationService.getReservationsByStudent(student.getUserId());
                    if (reservations.isEmpty()) {
                        System.out.println("You have no reservations.");
                    } else {
                        for (Reservation reservation : reservations) {
                            System.out.println("\n" + reservation + "\n----------------------------");
                        }
                    }
                    break;
                }
                case 3: {
                    String reservationId = inputHandler.getStringInput(
                            "Enter Reservation ID to cancel: ");
                    try {
                        if (reservationService.cancelReservation(reservationId)) {
                            System.out.println("Reservation cancelled successfully.");
                        } else {
                            System.out.println("Could not cancel reservation.");
                        }
                    } catch (IllegalArgumentException | IllegalStateException e) {
                        System.out.println("Cannot cancel reservation: " + e.getMessage());
                    }
                    break;
                }
                case 4:
                    back = true;
                    break;
                default:
                    System.out.println("Invalid choice.");
            }
        }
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
