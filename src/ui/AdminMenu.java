
package ui;

import java.util.Scanner;
import java.util.NoSuchElementException;

public class AdminMenu {

    public void displayAdminMenu() {

        System.out.println("\n================================");
        System.out.println("          ADMIN MENU");
        System.out.println("================================");

        System.out.println("1. Manage Books");
        System.out.println("2. Manage Students");
        System.out.println("3. View All Books");
        System.out.println("4. View All Students");
        System.out.println("5. View Basic Reports");
        System.out.println("6. Manage Student Requests and Acquisitions");
        System.out.println("7. View Audit Logs");
        System.out.println("8. View All Reports");
        System.out.println("9. Manage Circulation & Loans");
        System.out.println("10. Manage Reservations");
        System.out.println("11. Manage Fines");
        System.out.println("12. Manage Inventory");
        System.out.println("13. Logout");

        System.out.println("================================");
        System.out.print("Enter your choice: ");
    }

    public int getAdminChoice(Scanner scanner) {

        while (!scanner.hasNextInt()) {
            if (!scanner.hasNext()) {
                throw new NoSuchElementException("Input ended.");
            }
            System.out.println("Invalid input! Enter a number.");
            scanner.next();
            System.out.print("Enter your choice: ");
        }

        int choice = scanner.nextInt();
        scanner.nextLine();
        return choice;
    }
}
