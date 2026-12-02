package com.monitoring.backup;

import com.monitoring.common.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

@Component
@RequiredArgsConstructor
public class BackupPathValidator {

    private final BackupProperties properties;

    public Path baseDir() {
        Path base = Paths.get(properties.getBaseDir()).toAbsolutePath().normalize();
        try {
            Files.createDirectories(base);
        } catch (IOException e) {
            throw new ApiException("Cannot create backup base directory: " + base, HttpStatus.INTERNAL_SERVER_ERROR);
        }
        return base;
    }

    /**
     * Resolve user-provided path under base-dir.
     * If path is a directory (or ends with /) — returns path/filename inside it.
     * If path is a file — uses it (must stay under base).
     */
    public Path resolveServerPath(String userPath, String defaultFileName) {
        if (userPath == null || userPath.isBlank()) {
            return baseDir().resolve(defaultFileName);
        }
        String cleaned = userPath.trim().replace('\\', '/');
        if (cleaned.contains("..")) {
            throw new ApiException("Path must not contain '..'", HttpStatus.BAD_REQUEST);
        }

        Path base = baseDir();
        Path candidate = Paths.get(cleaned);
        if (!candidate.isAbsolute()) {
            candidate = base.resolve(cleaned).normalize();
        } else {
            candidate = candidate.toAbsolutePath().normalize();
        }

        if (!candidate.startsWith(base)) {
            throw new ApiException(
                    "Path must be inside backup base directory: " + base,
                    HttpStatus.BAD_REQUEST);
        }

        // If looks like directory — append default name
        if (cleaned.endsWith("/") || Files.isDirectory(candidate)) {
            try {
                Files.createDirectories(candidate);
            } catch (IOException e) {
                throw new ApiException("Cannot create directory: " + candidate, HttpStatus.BAD_REQUEST);
            }
            return candidate.resolve(defaultFileName);
        }

        // Ensure parent exists
        Path parent = candidate.getParent();
        if (parent != null) {
            try {
                Files.createDirectories(parent);
            } catch (IOException e) {
                throw new ApiException("Cannot create parent directory: " + parent, HttpStatus.BAD_REQUEST);
            }
        }
        return candidate;
    }

    /**
     * Resolve an existing file under base-dir for restore. Does not create anything and
     * rejects path traversal and files outside the base directory.
     */
    public Path resolveExistingFile(String userPath) {
        if (userPath == null || userPath.isBlank()) {
            throw new ApiException("Backup file path is required", HttpStatus.BAD_REQUEST);
        }
        String cleaned = userPath.trim().replace('\\', '/');
        if (cleaned.contains("..")) {
            throw new ApiException("Path must not contain '..'", HttpStatus.BAD_REQUEST);
        }
        Path base = baseDir();
        Path candidate = Paths.get(cleaned);
        if (!candidate.isAbsolute()) {
            candidate = base.resolve(cleaned).normalize();
        } else {
            candidate = candidate.toAbsolutePath().normalize();
        }
        if (!candidate.startsWith(base)) {
            throw new ApiException("Path must be inside backup base directory: " + base,
                    HttpStatus.BAD_REQUEST);
        }
        if (!Files.isRegularFile(candidate)) {
            throw new ApiException("Backup file not found: " + candidate, HttpStatus.NOT_FOUND);
        }
        return candidate;
    }
}
