
package service;

import dao.StudentDAO;
import exception.DataAccessException;
import model.Librarian;
import model.Student;
import model.User;

public class AuthenticationService {

    private final StudentDAO studentDAO;
    private final Librarian librarian;

    // Constructor
    public AuthenticationService(StudentDAO studentDAO,
                                 Librarian librarian) {

        this.studentDAO = studentDAO;
        this.librarian = librarian;

    }

    // Authenticate student or librarian
    public User login(String email, String password) throws DataAccessException {

        if (email == null || password == null) {
            return null;
        }

        // First check whether the user is a student
        Student student = studentDAO.findStudentByEmail(email);

        if (student != null) {

            if (password.equals(student.getPassword())) {

                return student;

            }

        }

        // If not a student, check librarian
        if (librarian != null) {

            if (librarian.getEmail() != null
                    && librarian.getEmail().equalsIgnoreCase(email)
                    && password.equals(librarian.getPassword())) {

                return librarian;

            }

        }

        // Invalid email or password
        return null;

    }

}
