package com.suprith.chatconnect.controller;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Map;
import java.util.UUID;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/messages")
public class FileUploadController {

    private static final String UPLOAD_DIR = "uploads";

    @PostMapping("/upload")
    public ResponseEntity<?> upload(@RequestParam("file") MultipartFile file) {

        if (file.isEmpty()) {

            return ResponseEntity.badRequest()
                    .body(Map.of("error", "No file selected"));

        }

        try {

            Path uploadPath = Paths.get(UPLOAD_DIR);

            if (!Files.exists(uploadPath)) {

                Files.createDirectories(uploadPath);

            }

            String originalName = Path.of(
                    file.getOriginalFilename() != null
                            ? file.getOriginalFilename()
                            : "file"
            ).getFileName().toString();

            String extension = "";

            int dotIndex = originalName.lastIndexOf('.');

            if (dotIndex >= 0) {

                extension = originalName.substring(dotIndex);

            }

            String storedName = UUID.randomUUID() + extension;

            Path targetPath = uploadPath.resolve(storedName);

            Files.copy(
                    file.getInputStream(),
                    targetPath,
                    StandardCopyOption.REPLACE_EXISTING
            );

            String fileType = file.getContentType() != null
                    ? file.getContentType()
                    : "application/octet-stream";

            return ResponseEntity.ok(Map.of(
                    "url", "/uploads/" + storedName,
                    "fileName", originalName,
                    "fileType", fileType
            ));

        } catch (IOException e) {

            return ResponseEntity.internalServerError()
                    .body(Map.of("error", "Upload failed: " + e.getMessage()));

        }

    }

}
