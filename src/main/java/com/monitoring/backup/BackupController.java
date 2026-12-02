package com.monitoring.backup;

import com.monitoring.backup.dto.BackupStatusResponse;
import com.monitoring.backup.dto.RestoreResponse;
import com.monitoring.backup.dto.ServerSaveResponse;
import com.monitoring.common.ApiException;
import com.monitoring.security.UserPrincipal;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

@RestController
@RequestMapping("/api/backup")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class BackupController {

    private final BackupExportService exportService;
    private final BackupImportService importService;
    private final BackupPathValidator pathValidator;
    private final BackupProperties properties;

    /**
     * Create backup.
     * mode=download (default) — file stream with Content-Disposition.
     * mode=server + serverPath — save under base-dir, JSON response.
     */
    @PostMapping("/export")
    public void export(
            @RequestParam(defaultValue = "download") String mode,
            @RequestParam(required = false) String serverPath,
            @AuthenticationPrincipal UserPrincipal principal,
            HttpServletRequest http,
            HttpServletResponse response) throws IOException {

        if ("server".equalsIgnoreCase(mode)) {
            ServerSaveResponse result = exportService.saveToServer(
                    serverPath, principal.getId(), clientIp(http));
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.getWriter().write(String.format(
                    "{\"path\":\"%s\",\"sizeBytes\":%d,\"createdAt\":\"%s\",\"filename\":\"%s\"}",
                    escape(result.getPath()),
                    result.getSizeBytes(),
                    result.getCreatedAt(),
                    escape(result.getFilename())));
            return;
        }

        String filename = exportService.defaultFileName();
        response.setContentType("application/zip");
        response.setHeader(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"");
        exportService.writeDownload(response.getOutputStream(), principal.getId(), clientIp(http));
    }

    /** Alternative JSON endpoint for server mode (cleaner for frontend). */
    @PostMapping("/export/server")
    public ServerSaveResponse exportServer(
            @RequestParam(required = false) String serverPath,
            @AuthenticationPrincipal UserPrincipal principal,
            HttpServletRequest http) {
        return exportService.saveToServer(serverPath, principal.getId(), clientIp(http));
    }

    @PostMapping(value = "/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public RestoreResponse restore(
            @RequestParam("file") MultipartFile file,
            @AuthenticationPrincipal UserPrincipal principal,
            HttpServletRequest http) {
        return importService.restore(file, principal.getId(), clientIp(http));
    }

    /**
     * Restore from a ZIP file already on the server under the backup base directory.
     */
    @PostMapping("/restore-server")
    public RestoreResponse restoreFromServer(
            @RequestBody Map<String, String> body,
            @AuthenticationPrincipal UserPrincipal principal,
            HttpServletRequest http) {
        String path = body.get("path");
        if (path == null || path.isBlank()) {
            throw new ApiException("'path' is required in request body", HttpStatus.BAD_REQUEST);
        }
        return importService.restoreFromServer(path, principal.getId(), clientIp(http));
    }

    /**
     * Convenience alias for frontend that expects POST /api/backup/save (server-mode export).
     */
    @PostMapping("/save")
    public ServerSaveResponse save(
            @RequestParam(required = false) String serverPath,
            @AuthenticationPrincipal UserPrincipal principal,
            HttpServletRequest http) {
        return exportService.saveToServer(serverPath, principal.getId(), clientIp(http));
    }

    @GetMapping("/status")
    public BackupStatusResponse status() {
        Path base = pathValidator.baseDir();
        List<BackupStatusResponse.ServerFileInfo> files = new ArrayList<>();
        try (Stream<Path> stream = Files.list(base)) {
            stream.filter(Files::isRegularFile)
                    .filter(p -> p.getFileName().toString().endsWith(".zip"))
                    .sorted(Comparator.comparing((Path p) -> {
                        try {
                            return Files.getLastModifiedTime(p).toMillis();
                        } catch (IOException e) {
                            return 0L;
                        }
                    }).reversed())
                    .limit(20)
                    .forEach(p -> {
                        try {
                            files.add(BackupStatusResponse.ServerFileInfo.builder()
                                    .name(p.getFileName().toString())
                                    .sizeBytes(Files.size(p))
                                    .lastModified(Files.getLastModifiedTime(p).toInstant().toString())
                                    .build());
                        } catch (IOException ignored) {
                        }
                    });
        } catch (IOException ignored) {
        }
        return BackupStatusResponse.builder()
                .baseDir(base.toString())
                .maxUploadMb(properties.getMaxUploadMb())
                .serverFiles(files)
                .build();
    }

    private String clientIp(HttpServletRequest request) {
        String xff = request.getHeader("X-Forwarded-For");
        return (xff != null && !xff.isBlank()) ? xff.split(",")[0].trim() : request.getRemoteAddr();
    }

    private String escape(String s) {
        return s == null ? "" : s.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
