package dao;

import exception.DataAccessException;
import model.Student;

import java.util.ArrayList;
import java.util.List;

/** Persists student records in the application's serialized data store. */
public class StudentDAO {

    private static final String FILE_NAME = "students.dat";
    private static final Object STORAGE_LOCK = new Object();

    private final FileStorageDAO storage;

    public StudentDAO() {
        this(new FileStorageDAO());
    }

    public StudentDAO(FileStorageDAO storage) {
        if (storage == null) {
            throw new IllegalArgumentException("Storage cannot be null.");
        }
        this.storage = storage;
    }

    public boolean addStudent(Student student) throws DataAccessException {
        if (student == null || isBlank(student.getUserId())
                || isBlank(student.getEmail()) || isBlank(student.getRollNumber())) {
            return false;
        }
        synchronized (STORAGE_LOCK) {
            List<Student> students = getAllStudents();
            if (containsUserId(students, student.getUserId())
                    || containsEmail(students, student.getEmail())
                    || containsRollNumber(students, student.getRollNumber())) {
                return false;
            }
            students.add(student);
            saveStudents(students);
            return true;
        }
    }

    public Student findStudentById(String userId) throws DataAccessException {
        if (userId == null) {
            return null;
        }
        synchronized (STORAGE_LOCK) {
            for (Student student : getAllStudents()) {
                if (student.getUserId().equalsIgnoreCase(userId.trim())) {
                    return student;
                }
            }
            return null;
        }
    }

    public Student findStudentByRollNumber(String rollNumber)
            throws DataAccessException {
        if (rollNumber == null) {
            return null;
        }
        synchronized (STORAGE_LOCK) {
            for (Student student : getAllStudents()) {
                if (student.getRollNumber().equalsIgnoreCase(rollNumber.trim())) {
                    return student;
                }
            }
            return null;
        }
    }

    public Student findStudentByEmail(String email) throws DataAccessException {
        if (email == null) {
            return null;
        }
        synchronized (STORAGE_LOCK) {
            for (Student student : getAllStudents()) {
                if (student.getEmail().equalsIgnoreCase(email.trim())) {
                    return student;
                }
            }
            return null;
        }
    }

    public List<Student> getAllStudents() throws DataAccessException {
        synchronized (STORAGE_LOCK) {
            if (!storage.fileExists(FILE_NAME)) {
                return new ArrayList<>();
            }

            List<?> saved = storage.loadData(FILE_NAME, List.class);
            List<Student> students = new ArrayList<>();
            for (Object item : saved) {
                if (!(item instanceof Student)) {
                    throw new DataAccessException(
                            "Student data file contains an invalid record.");
                }
                Student student = (Student) item;
                if (isBlank(student.getUserId()) || isBlank(student.getEmail())
                        || isBlank(student.getRollNumber())) {
                    throw new DataAccessException(
                            "Student data file contains an incomplete record.");
                }
                students.add(student);
            }
            return students;
        }
    }

    public boolean rollNumberExists(String rollNumber) throws DataAccessException {
        if (rollNumber == null) {
            return false;
        }
        synchronized (STORAGE_LOCK) {
            return containsRollNumber(getAllStudents(), rollNumber.trim());
        }
    }

    public boolean emailExists(String email) throws DataAccessException {
        if (email == null) {
            return false;
        }
        synchronized (STORAGE_LOCK) {
            return containsEmail(getAllStudents(), email.trim());
        }
    }

    public boolean updateStudent(Student updatedStudent) throws DataAccessException {
        if (updatedStudent == null) {
            return false;
        }
        synchronized (STORAGE_LOCK) {
            List<Student> students = getAllStudents();
            for (int i = 0; i < students.size(); i++) {
                Student existing = students.get(i);
                if (existing.getRollNumber().equalsIgnoreCase(
                        updatedStudent.getRollNumber())) {
                    for (int j = 0; j < students.size(); j++) {
                        if (j != i && (students.get(j).getUserId().equalsIgnoreCase(
                                updatedStudent.getUserId())
                                || students.get(j).getEmail().equalsIgnoreCase(
                                        updatedStudent.getEmail()))) {
                            return false;
                        }
                    }
                    students.set(i, updatedStudent);
                    saveStudents(students);
                    return true;
                }
            }
            return false;
        }
    }

    public boolean deleteStudentByRollNumber(String rollNumber)
            throws DataAccessException {
        if (rollNumber == null) {
            return false;
        }
        synchronized (STORAGE_LOCK) {
            List<Student> students = getAllStudents();
            for (int i = 0; i < students.size(); i++) {
                if (students.get(i).getRollNumber().equalsIgnoreCase(
                        rollNumber.trim())) {
                    students.remove(i);
                    saveStudents(students);
                    return true;
                }
            }
            return false;
        }
    }

    private boolean containsUserId(List<Student> students, String userId) {
        if (isBlank(userId)) {
            return false;
        }
        for (Student student : students) {
            if (student.getUserId().equalsIgnoreCase(userId)) {
                return true;
            }
        }
        return false;
    }

    private boolean containsEmail(List<Student> students, String email) {
        if (isBlank(email)) {
            return false;
        }
        for (Student student : students) {
            if (student.getEmail().equalsIgnoreCase(email)) {
                return true;
            }
        }
        return false;
    }

    private boolean containsRollNumber(List<Student> students, String rollNumber) {
        if (isBlank(rollNumber)) {
            return false;
        }
        for (Student student : students) {
            if (student.getRollNumber().equalsIgnoreCase(rollNumber)) {
                return true;
            }
        }
        return false;
    }

    private boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }

    private void saveStudents(List<Student> students) throws DataAccessException {
        storage.saveData(FILE_NAME, new ArrayList<>(students));
    }
}
