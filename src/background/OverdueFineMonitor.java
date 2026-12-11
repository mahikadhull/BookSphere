
package background;

import java.util.List;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

import model.Fine;
import service.FineService;
import exception.DataAccessException;

public class OverdueFineMonitor {

    private final FineService fineService;

    private final ScheduledExecutorService scheduler =
            Executors.newSingleThreadScheduledExecutor();

    private final Set<String> reportedFineIds = new HashSet<>();

    public OverdueFineMonitor(FineService fineService) {
        this.fineService = fineService;
    }

    // Starts the background thread
    public void start() {

        scheduler.scheduleAtFixedRate(
            this::checkOverdueFines,
            0,
            30,
            TimeUnit.SECONDS
        );

        System.out.println("Background fine monitoring started!");
    }

    // Checks for overdue fines
    private void checkOverdueFines() {

        try {

            List<Fine> fines = fineService.syncOverdueFines();

            for (Fine fine : fines) {

                if (reportedFineIds.add(fine.getFineId())) {

                    System.out.println("\n===== OVERDUE FINE ALERT =====");
                    System.out.println("Fine ID: " + fine.getFineId());
                    System.out.println("Loan ID: " + fine.getLoanId());
                    System.out.println("Student ID: " + fine.getStudentId());
                    System.out.println("Overdue Days: " + fine.getOverdueDays());
                    System.out.println("Fine Amount: Rs. " + fine.getAmount());
                    System.out.println("==============================");
                }
            }

        } catch (DataAccessException e) {

            System.out.println("Background monitoring error: "
                    + e.getMessage());

        } catch (RuntimeException e) {

            System.out.println("Unexpected monitoring error: "
                    + e.getMessage());
        }
    }

    // Stops the background thread
    public void stop() {
        scheduler.shutdownNow();
        System.out.println("Background fine monitoring stopped.");
    }
}
