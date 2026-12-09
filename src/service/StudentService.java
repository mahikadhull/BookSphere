package service;

import dao.StudentDAO;
import dao.LoanDAO;
import dao.ReservationDAO;
import exception.DataAccessException;
import exception.StudentNotFoundException;
import java.util.List;
import model.Loan;
import model.Reservation;
import model.Student;

/** Applies student validation and business rules before calling StudentDAO. */
public class StudentService {

    private final StudentDAO studentDAO;
    private final LoanDAO loanDAO;
    private final ReservationDAO reservationDAO;

    public StudentService() {
        this(new StudentDAO());
    }

    public StudentService(StudentDAO studentDAO) {
        this(studentDAO, new LoanDAO(), new ReservationDAO());
    }

    public StudentService(StudentDAO studentDAO, LoanDAO loanDAO,
                          ReservationDAO reservationDAO) {
        if (studentDAO == null || loanDAO == null || reservationDAO == null) {
            throw new IllegalArgumentException("Storage cannot be null.");
        }
        this.studentDAO = studentDAO;
        this.loanDAO = loanDAO;
        this.reservationDAO = reservationDAO;
    }

    /** Validates and registers a student. */
    public Student registerStudent(Student student) throws DataAccessException {
        validateStudent(student);

        if (studentDAO.findStudentById(student.getUserId()) != null) {
            throw new IllegalArgumentException(
                    "A student with this user ID already exists.");
        }
        if (studentDAO.emailExists(student.getEmail())) {
            throw new IllegalArgumentException(
                    "A student with this email already exists.");
        }
        if (studentDAO.rollNumberExists(student.getRollNumber())) {
            throw new IllegalArgumentException(
                    "A student with this roll number already exists.");
        }

        if (!studentDAO.addStudent(student)) {
            throw new IllegalArgumentException(
                    "A student with these details already exists.");
        }
        return student;
    }

    public Student getStudentById(String userId)
            throws StudentNotFoundException, DataAccessException {
        requireValue(userId, "User ID");
        Student student = studentDAO.findStudentById(userId.trim());
        if (student == null) {
            throw new StudentNotFoundException(
                    "No student found with ID: " + userId.trim());
        }
        return student;
    }

    public Student getStudentByRollNumber(String rollNumber)
            throws StudentNotFoundException, DataAccessException {
        requireValue(rollNumber, "Roll number");
        Student student = studentDAO.findStudentByRollNumber(rollNumber.trim());
        if (student == null) {
            throw new StudentNotFoundException(
                    "No student found with roll number: " + rollNumber.trim());
        }
        return student;
    }

    public Student getStudentByEmail(String email)
            throws StudentNotFoundException, DataAccessException {
        requireValue(email, "Email");
        Student student = studentDAO.findStudentByEmail(email.trim());
        if (student == null) {
            throw new StudentNotFoundException(
                    "No student found with email: " + email.trim());
        }
        return student;
    }

    public List<Student> getAllStudents() throws DataAccessException {
        return studentDAO.getAllStudents();
    }

    public boolean emailExists(String email) throws DataAccessException {
        requireValue(email, "Email");
        return studentDAO.emailExists(email.trim());
    }

    /** Updates an existing student, identified by the original roll number. */
    public boolean updateStudent(String currentRollNumber, Student updatedStudent)
            throws StudentNotFoundException, DataAccessException {
        requireValue(currentRollNumber, "Current roll number");
        validateStudent(updatedStudent);

        Student current = studentDAO.findStudentByRollNumber(
                currentRollNumber.trim());
        if (current == null) {
            throw new StudentNotFoundException(
                    "No student found with roll number: "
                    + currentRollNumber.trim());
        }

        if (!current.getRollNumber().equalsIgnoreCase(
                updatedStudent.getRollNumber().trim())) {
            throw new IllegalArgumentException(
                    "Roll number cannot be changed during an update.");
        }

        for (Student student : studentDAO.getAllStudents()) {
            boolean sameStudent = student.getRollNumber().equalsIgnoreCase(
                    current.getRollNumber());
            if (!sameStudent && student.getUserId().equalsIgnoreCase(
                    updatedStudent.getUserId())) {
                throw new IllegalArgumentException(
                        "A student with this user ID already exists.");
            }
            if (!sameStudent && student.getEmail().equalsIgnoreCase(
                    updatedStudent.getEmail())) {
                throw new IllegalArgumentException(
                        "A student with this email already exists.");
            }
            if (!sameStudent && student.getRollNumber().equalsIgnoreCase(
                    updatedStudent.getRollNumber())) {
                throw new IllegalArgumentException(
                        "A student with this roll number already exists.");
            }
        }

        if (!studentDAO.updateStudent(updatedStudent)) {
            throw new IllegalArgumentException("The student update could not be saved.");
        }
        return true;
    }

    public boolean deleteStudentByRollNumber(String rollNumber)
            throws StudentNotFoundException, DataAccessException {
        requireValue(rollNumber, "Roll number");
        Student student = studentDAO.findStudentByRollNumber(rollNumber.trim());
        if (student == null) {
            throw new StudentNotFoundException(
                    "No student found with roll number: " + rollNumber.trim());
        }
        for (Loan loan : loanDAO.getAllLoans()) {
            if (loan.getStudentId().equalsIgnoreCase(student.getUserId())) {
                throw new IllegalArgumentException(
                        "Student has loan records and cannot be deleted.");
            }
        }
        for (Reservation reservation : reservationDAO.getAllReservations()) {
            if (reservation.getStudentId().equalsIgnoreCase(student.getUserId())) {
                throw new IllegalArgumentException(
                        "Student has reservation records and cannot be deleted.");
            }
        }
        if (!studentDAO.deleteStudentByRollNumber(rollNumber.trim())) {
            throw new IllegalArgumentException("The student could not be deleted.");
        }
        return true;
    }

    private void validateStudent(Student student) {
        if (student == null) {
            throw new IllegalArgumentException("Student cannot be null.");
        }
        student.setUserId(requireValue(student.getUserId(), "User ID"));
        student.setName(requireValue(student.getName(), "Name"));
        student.setEmail(requireValue(student.getEmail(), "Email"));
        requireValue(student.getPassword(), "Password");
        student.setRollNumber(requireValue(student.getRollNumber(), "Roll number"));
        student.setDepartment(requireValue(student.getDepartment(), "Department"));
        if (student.getAcademicYear() < 1 || student.getAcademicYear() > 4) {
            throw new IllegalArgumentException(
                    "Academic year must be between 1 and 4.");
        }
    }

    private String requireValue(String value, String fieldName) {
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException(fieldName + " is required.");
        }
        return value.trim();
    }
}
