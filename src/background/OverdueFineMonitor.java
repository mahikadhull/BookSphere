
package background;

import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

import model.Fine;
import service.FineService;
import service.NotificationService;
import exception.DataAccessException;

public class OverdueFineMonitor {

    private final FineService fineService;
    private final NotificationService notificationService;

    private final ScheduledExecutorService scheduler =
            Executors.newSingleThreadScheduledExecutor();

    public OverdueFineMonitor(FineService fineService,
                              NotificationService notificationService) {
        this.fineService = fineService;
        this.notificationService = notificationService;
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
                if (fine.isUnpaid()) {
                    notificationService.notifyFineIssued(fine);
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
