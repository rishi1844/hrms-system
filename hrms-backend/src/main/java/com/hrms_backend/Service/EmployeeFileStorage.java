package com.hrms_backend.Service;

import com.hrms_backend.DTO.EmployeeDocumentDto.Download;
import com.hrms_backend.Exception.BadRequestException;
import com.hrms_backend.Exception.ResourceNotFoundException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Locale;
import java.util.UUID;

@Service
@Slf4j
public class EmployeeFileStorage {

    private static final int MAX_DOCUMENT_BYTES = 5 * 1024 * 1024;
    private static final int MAX_PHOTO_BYTES = 2 * 1024 * 1024;
    private static final int MAX_IMAGE_PIXELS = 8_000_000;

    private final Path root;

    public EmployeeFileStorage(@Value("${hrms.profile.storage-dir:${user.home}/.hrms/private-files}") String storageDir) {
        this.root = Path.of(storageDir).toAbsolutePath().normalize();
    }

    public record StoredFile(String key, String fileName, String contentType, long sizeBytes) {
    }

    public StoredFile store(MultipartFile upload, boolean photo) {
        int limit = photo ? MAX_PHOTO_BYTES : MAX_DOCUMENT_BYTES;
        if (upload.isEmpty() || upload.getSize() > limit) {
            throw new BadRequestException(photo ? "Photo must be between 1 byte and 2 MB" :
                    "Document must be between 1 byte and 5 MB");
        }

        String name = safeFileName(upload.getOriginalFilename());
        String type = contentType(name, photo);
        byte[] content;
        try (InputStream input = upload.getInputStream()) {
            content = input.readNBytes(limit + 1);
        } catch (IOException ex) {
            throw new BadRequestException("Could not read the uploaded file");
        }
        if (content.length == 0 || content.length > limit) {
            throw new BadRequestException("Invalid file size");
        }
        validateContents(type, content);

        String key = UUID.randomUUID().toString();
        Path destination = pathFor(key);
        try {
            Files.createDirectories(root);
            try (var output = Files.newOutputStream(destination, StandardOpenOption.CREATE_NEW)) {
                output.write(content);
            } catch (java.nio.file.FileAlreadyExistsException ex) {
                throw new IllegalStateException("Could not allocate private file storage", ex);
            } catch (IOException ex) {
                delete(key);
                throw ex;
            }
        } catch (IOException ex) {
            throw new IllegalStateException("Could not write the private file", ex);
        }

        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status == STATUS_ROLLED_BACK) {
                    delete(key);
                }
            }
        });
        return new StoredFile(key, name, type, content.length);
    }

    public Download read(String key, String fileName, String contentType) {
        try (InputStream input = Files.newInputStream(pathFor(key))) {
            byte[] content = input.readNBytes(MAX_DOCUMENT_BYTES + 1);
            if (content.length > MAX_DOCUMENT_BYTES) {
                throw new IllegalStateException("Stored file exceeds the allowed size");
            }
            return new Download(fileName, contentType, content);
        } catch (NoSuchFileException ex) {
            throw new ResourceNotFoundException("Stored file not found");
        } catch (IOException ex) {
            throw new IllegalStateException("Could not read the private file", ex);
        }
    }

    public void deleteAfterCommit(String key) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                delete(key);
            }
        });
    }

    private Path pathFor(String key) {
        return root.resolve(UUID.fromString(key).toString());
    }

    private void delete(String key) {
        try {
            Files.deleteIfExists(pathFor(key));
        } catch (IOException ex) {
            log.warn("Could not remove a file from private employee storage");
        }
    }

    private String safeFileName(String submittedName) {
        if (submittedName == null) {
            throw new BadRequestException("File name is required");
        }
        String name = submittedName.replace('\\', '/');
        name = name.substring(name.lastIndexOf('/') + 1).strip();
        if (name.isEmpty() || name.length() > 200 || name.codePoints().anyMatch(Character::isISOControl)) {
            throw new BadRequestException("Invalid file name");
        }
        return name;
    }

    private String contentType(String name, boolean photo) {
        String extension = name.substring(name.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
        if (!name.contains(".")) {
            throw new BadRequestException("File extension is required");
        }
        return switch (extension) {
            case "jpg", "jpeg" -> "image/jpeg";
            case "png" -> "image/png";
            case "pdf" -> {
                if (photo) {
                    throw new BadRequestException("Profile photos must be PNG or JPEG");
                }
                yield "application/pdf";
            }
            default -> throw new BadRequestException("Unsupported file extension");
        };
    }

    private void validateContents(String type, byte[] content) {
        if ("application/pdf".equals(type)) {
            String header = new String(content, 0, Math.min(content.length, 5), StandardCharsets.US_ASCII);
            if (!"%PDF-".equals(header)) {
                throw new BadRequestException("File content does not match its PDF extension");
            }
            return;
        }

        try (var input = ImageIO.createImageInputStream(new ByteArrayInputStream(content))) {
            var readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) {
                throw new BadRequestException("File is not a valid image");
            }
            var reader = readers.next();
            try {
                reader.setInput(input, true, true);
                if (!("image/" + reader.getFormatName().toLowerCase(Locale.ROOT)).equals(type)) {
                    throw new BadRequestException("File content does not match its image extension");
                }
                if ((long) reader.getWidth(0) * reader.getHeight(0) > MAX_IMAGE_PIXELS) {
                    throw new BadRequestException("Image dimensions are too large");
                }
                reader.read(0);
            } finally {
                reader.dispose();
            }
        } catch (IOException ex) {
            throw new BadRequestException("File is not a valid image");
        }
    }
}
