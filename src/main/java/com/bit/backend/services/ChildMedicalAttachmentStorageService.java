package com.bit.backend.services;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

@Service
public class ChildMedicalAttachmentStorageService {

    private static final long MAX_FILE_SIZE = 10L * 1024 * 1024;

    private static final Set<String> ALLOWED_EXTENSIONS = Set.of(
            ".pdf", ".jpg", ".jpeg", ".png", ".doc", ".docx");

    private final Path uploadDirectory;

    public ChildMedicalAttachmentStorageService(
            @Value("${app.upload.child-photo-dir}") String childPhotoDirectory) {
        Path childPhotoPath = Paths.get(childPhotoDirectory).toAbsolutePath().normalize();
        Path uploadsRoot = childPhotoPath.getParent() == null
                ? childPhotoPath
                : childPhotoPath.getParent();

        this.uploadDirectory = uploadsRoot.resolve("medical-attachments").normalize();
    }

    public String save(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Please select a medical attachment.");
        }

        if (file.getSize() > MAX_FILE_SIZE) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Medical attachment size must not exceed 10 MB.");
        }

        String originalFilename = file.getOriginalFilename();
        if (originalFilename == null || originalFilename.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Invalid medical attachment filename.");
        }

        String filename = originalFilename.replace("\\", "/");
        filename = filename.substring(filename.lastIndexOf('/') + 1).trim();

        int extensionIndex = filename.lastIndexOf('.');
        if (extensionIndex <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Allowed formats are PDF, JPG, JPEG, PNG, DOC and DOCX.");
        }

        String extension = filename.substring(extensionIndex).toLowerCase(Locale.ROOT);
        if (!ALLOWED_EXTENSIONS.contains(extension)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Allowed formats are PDF, JPG, JPEG, PNG, DOC and DOCX.");
        }

        String baseName = filename.substring(0, extensionIndex)
                .replaceAll("[^A-Za-z0-9_-]", "_");
        if (baseName.isBlank()) {
            baseName = "medical-document";
        }
        if (baseName.length() > 80) {
            baseName = baseName.substring(0, 80);
        }

        String savedFilename = UUID.randomUUID() + "_" + baseName + extension;

        try {
            Files.createDirectories(uploadDirectory);
            Path destination = uploadDirectory.resolve(savedFilename).normalize();
            if (!destination.startsWith(uploadDirectory)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Invalid medical attachment path.");
            }

            try (InputStream inputStream = file.getInputStream()) {
                Files.copy(inputStream, destination, StandardCopyOption.REPLACE_EXISTING);
            }

            return savedFilename;
        } catch (IOException exception) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
                    "Unable to save the medical attachment.", exception);
        }
    }

    public Resource loadAsResource(String filename) {
        if (filename == null || !filename.matches(
                "[a-fA-F0-9-]{36}_[A-Za-z0-9_-]+\\.(pdf|jpg|jpeg|png|doc|docx)")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Invalid medical attachment filename.");
        }

        try {
            Path filePath = uploadDirectory.resolve(filename).normalize();
            if (!filePath.startsWith(uploadDirectory) || !Files.isRegularFile(filePath)) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Medical attachment was not found.");
            }

            Resource resource = new UrlResource(filePath.toUri());
            if (resource.exists() && resource.isReadable()) {
                return resource;
            }

            throw new ResponseStatusException(HttpStatus.NOT_FOUND,
                    "Medical attachment was not found.");
        } catch (IOException exception) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
                    "Unable to read the medical attachment.", exception);
        }
    }

    public String getOriginalFilename(String savedFilename) {
        int separatorIndex = savedFilename.indexOf('_');
        return separatorIndex >= 0
                ? savedFilename.substring(separatorIndex + 1)
                : savedFilename;
    }
}
