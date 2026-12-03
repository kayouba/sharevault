package pro.kayouba.sharevault.service;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.regex.Pattern;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "sharevault.storage.type", havingValue = "disk", matchIfMissing = true)
public class DiskStorageService implements StorageService {

    private static final Pattern STORAGE_KEY = Pattern.compile("[A-Za-z0-9_-]{43}");
    private static final int BUFFER_SIZE = 8192;

    private final Path root;
    private final long maxBytes;
    private final TokenGenerator keyGenerator;

    public DiskStorageService(StorageProperties properties, TokenGenerator keyGenerator) {
        this.root = properties.root().toAbsolutePath().normalize();
        this.maxBytes = properties.maxFileSize().toBytes();
        this.keyGenerator = keyGenerator;
        try {
            Files.createDirectories(root);
        } catch (IOException e) {
            throw new UncheckedIOException("Dossier de stockage inaccessible : " + root, e);
        }
    }

    @Override
    public StoredFile store(InputStream content) {
        Path temporary = null;
        try {
            temporary = Files.createTempFile(root, "upload-", ".tmp");
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            long size = copyWithLimit(content, temporary, digest);
            if (size == 0) {
                throw new InvalidFileException("Le fichier est vide");
            }
            String key = keyGenerator.generate();
            Files.move(temporary, resolve(key), StandardCopyOption.ATOMIC_MOVE);
            return new StoredFile(key, size, HexFormat.of().formatHex(digest.digest()));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 est garanti par la plateforme Java", e);
        } finally {
            deleteQuietly(temporary);
        }
    }

    @Override
    public InputStream open(String storageKey) {
        try {
            return Files.newInputStream(resolve(storageKey));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private long copyWithLimit(InputStream content, Path target, MessageDigest digest) throws IOException {
        long size = 0;
        byte[] buffer = new byte[BUFFER_SIZE];
        try (OutputStream out = Files.newOutputStream(target)) {
            int read;
            while ((read = content.read(buffer)) != -1) {
                size += read;
                if (size > maxBytes) {
                    throw new InvalidFileException("Le fichier dépasse la taille maximale autorisée");
                }
                digest.update(buffer, 0, read);
                out.write(buffer, 0, read);
            }
        }
        return size;
    }

    private Path resolve(String storageKey) {
        if (storageKey == null || !STORAGE_KEY.matcher(storageKey).matches()) {
            throw new IllegalArgumentException("Clé de stockage invalide");
        }
        return root.resolve(storageKey);
    }

    private static void deleteQuietly(Path temporary) {
        if (temporary == null) {
            return;
        }
        try {
            Files.deleteIfExists(temporary);
        } catch (IOException ignored) {
            // Fichier temporaire orphelin sans conséquence : il n'est référencé par aucun document.
        }
    }
}
