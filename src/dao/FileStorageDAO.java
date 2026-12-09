
package dao;

import exception.DataAccessException;

import java.io.FileInputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.Serializable;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.net.URI;

public class FileStorageDAO {

    private static final Path DATA_FOLDER = resolveDataFolder();

    // Save application data
    public void saveData(String fileName, Serializable data)
            throws DataAccessException {

        try {
            Path folder = DATA_FOLDER;
            Files.createDirectories(folder);
            Path target = folder.resolve(fileName);
            Path temporary = Files.createTempFile(folder, fileName, ".tmp");

            try {
                try (ObjectOutputStream output = new ObjectOutputStream(
                        Files.newOutputStream(temporary))) {
                    output.writeObject(data);
                }
                try {
                    Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE,
                            StandardCopyOption.REPLACE_EXISTING);
                } catch (AtomicMoveNotSupportedException
                        | FileAlreadyExistsException e) {
                    Files.move(temporary, target,
                            StandardCopyOption.REPLACE_EXISTING);
                }
            } finally {
                Files.deleteIfExists(temporary);
            }

        } catch (Exception e) {
            throw new DataAccessException(
                    "Error while saving data: " + e.getMessage(), e);
        }
    }

    // Load application data
    public <T> T loadData(String fileName, Class<T> type)
            throws DataAccessException {

        Path file = DATA_FOLDER.resolve(fileName);

        if (!Files.exists(file)) {
            throw new DataAccessException("Data file not found: " + fileName);
        }
uu
        try (ObjectInputStream input =
                new ObjectInputStream(new FileInputStream(file.toFile()))) {

            Object data = input.readObject();

            return type.cast(data);

        } catch (Exception e) {
            throw new DataAccessException(
                    "Error while loading data: " + e.getMessage(), e);
        }
    }

    // Check whether a data file exists
    public boolean fileExists(String fileName) {
        return Files.exists(DATA_FOLDER.resolve(fileName));
    }

    private static Path resolveDataFolder() {
        try {
            URI codeLocation = FileStorageDAO.class.getProtectionDomain()
                    .getCodeSource().getLocation().toURI();
            Path codePath = Paths.get(codeLocation);
            Path current = Files.isDirectory(codePath)
                    ? codePath : codePath.getParent();
            while (current != null) {
                Path dataFolder = current.resolve("database");
                if (Files.isDirectory(dataFolder)) {
                    return dataFolder;
                }
                current = current.getParent();
            }
        } catch (Exception ignored) {
            // Fall back to the launch directory if the code location is unavailable.
        }
        return Paths.get(System.getProperty("user.dir"), "database")
                .toAbsolutePath();
    }
}
