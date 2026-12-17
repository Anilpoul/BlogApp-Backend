package com.blogapp.services.impl;

import com.blogapp.services.FileService;
import com.blogapp.exceptions.ResourceNotFoundException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.*;
import org.springframework.web.multipart.MultipartFile;
import javax.imageio.ImageIO;
import java.io.*;
import java.nio.file.*;
import java.util.*;

@Service
@lombok.extern.slf4j.Slf4j
public class FileServiceImpl implements FileService {
    private final Path root;

    public FileServiceImpl(@Value("${project.image}") String directory) {
        root = Path.of(directory).toAbsolutePath().normalize();
    }

    @Override
    public String store(MultipartFile image) {
        if (image.isEmpty() || image.getSize() > 10 * 1024 * 1024) throw invalid();
        try (var input = image.getInputStream(); var stream = ImageIO.createImageInputStream(input)) {
            var readers = ImageIO.getImageReaders(stream);
            if (!readers.hasNext()) throw invalid();
            var reader = readers.next();
            try {
                reader.setInput(stream);
                String format = reader.getFormatName().toLowerCase(Locale.ROOT);
                if (!Set.of("jpeg", "png").contains(format)
                        || !("image/" + format).equalsIgnoreCase(image.getContentType())
                        || (long) reader.getWidth(0) * reader.getHeight(0) > 12_000_000) throw invalid();
                var decoded = reader.read(0);
                Files.createDirectories(root);
                String name = UUID.randomUUID() + "." + format;
                Path file = root.resolve(name);
                var created = Files.newOutputStream(file, StandardOpenOption.CREATE_NEW);
                try (var output = created) {
                    if (!ImageIO.write(decoded, format, output)) throw invalid();
                    cleanup(file, TransactionSynchronization.STATUS_ROLLED_BACK);
                } catch (Exception ex) {
                    delete(file);
                    throw ex;
                }
                return name;
            } finally {
                reader.dispose();
            }
        } catch (javax.imageio.IIOException e) {
            throw invalid();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private IllegalArgumentException invalid() {
        return new IllegalArgumentException("Invalid JPEG or PNG");
    }

    @Override
    public InputStream getResource(String name) throws IOException {
        Path file = root.resolve(name).normalize();
        if (!name.matches("(?i)[a-z0-9_-]+[.](png|jpe?g|gif|webp)")
                || !root.equals(file.getParent()) || !Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)) {
            throw new ResourceNotFoundException("Image", "name", name);
        }
        return Files.newInputStream(file, LinkOption.NOFOLLOW_LINKS);
    }

    @Override
    public void removeAfterCommit(String name) {
        if (name != null && name.matches("(?i)[a-f0-9-]{36}[.](png|jpe?g|gif|webp)")) {
            cleanup(root.resolve(name), TransactionSynchronization.STATUS_COMMITTED);
        }
    }

    private void cleanup(Path file, int expected) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override public void afterCompletion(int status) {
                if (status == expected) delete(file);
            }
        });
    }

    private void delete(Path file) {
        try {
            Files.deleteIfExists(file);
        } catch (IOException ex) {
            log.warn("Media cleanup failed for {}", file.getFileName());
        }
    }
}
