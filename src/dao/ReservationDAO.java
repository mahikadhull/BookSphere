package dao;

import exception.DataAccessException;
import model.Reservation;

import java.util.ArrayList;
import java.util.List;

public class ReservationDAO {

    private static final String TABLE = "reservations";
    private final JdbcStorageDAO storage = new JdbcStorageDAO();

    // JDBC returns one object per row, in the order the records were saved.
    public List<Reservation> getAllReservations() throws DataAccessException {
        List<?> rows = storage.loadData(TABLE, List.class);
        List<Reservation> reservations = new ArrayList<>();
        for (Object row : rows) {
            reservations.add((Reservation) row);
        }
        return reservations;
    }

    // Return -1 if there is no matching ID.
    private int findIndex(List<Reservation> reservations, String reservationId) {
        for (int i = 0; i < reservations.size(); i++) {
            if (reservations.get(i).getReservationId().equalsIgnoreCase(reservationId)) {
                return i;
            }
        }
        return -1;
    }

    public Reservation findReservationById(String reservationId) throws DataAccessException {
        List<Reservation> reservations = getAllReservations();
        int index = findIndex(reservations, reservationId);
        return index == -1 ? null : reservations.get(index);
    }

    // Each write loads the list once, changes it and saves the whole list.
    public boolean saveReservation(Reservation reservation) throws DataAccessException {
        if (reservation == null) {
            return false;
        }
        List<Reservation> reservations = getAllReservations();
        if (findIndex(reservations, reservation.getReservationId()) != -1) {
            return false;
        }
        reservations.add(reservation);
        storage.saveData(TABLE, reservations);
        return true;
    }

    public boolean updateReservation(Reservation reservation) throws DataAccessException {
        if (reservation == null) {
            return false;
        }
        List<Reservation> reservations = getAllReservations();
        int index = findIndex(reservations, reservation.getReservationId());
        if (index == -1) {
            return false;
        }
        reservations.set(index, reservation);
        storage.saveData(TABLE, reservations);
        return true;
    }

    public List<Reservation> findPendingReservationsByStudent(String studentId)
            throws DataAccessException {
        List<Reservation> result = new ArrayList<>();
        for (Reservation reservation : getAllReservations()) {
            if (reservation.getStudentId().equalsIgnoreCase(studentId)
                    && reservation.isPending()) {
                result.add(reservation);
            }
        }
        return result;
    }

    public List<Reservation> findReservationsByStudent(String studentId)
            throws DataAccessException {
        List<Reservation> result = new ArrayList<>();
        for (Reservation reservation : getAllReservations()) {
            if (reservation.getStudentId().equalsIgnoreCase(studentId)) {
                result.add(reservation);
            }
        }
        return result;
    }

    // Keep the waiting list in its original order so the first student has priority.
    public List<Reservation> findPendingReservationsByBook(String bookId)
            throws DataAccessException {
        List<Reservation> waiting = new ArrayList<>();
        for (Reservation reservation : getAllReservations()) {
            if (reservation.isPending() && reservation.getBookId().equalsIgnoreCase(bookId)) {
                waiting.add(reservation);
            }
        }
        return waiting;
    }

    public boolean hasPendingReservation(String studentId, String bookId)
            throws DataAccessException {
        for (Reservation reservation : findPendingReservationsByBook(bookId)) {
            if (reservation.getStudentId().equalsIgnoreCase(studentId)) {
                return true;
            }
        }
        return false;
    }
}
