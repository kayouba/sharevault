package pro.kayouba.sharevault.service;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.regex.Pattern;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Stockage des fichiers dans PostgreSQL, pour un hébergement sans disque persistant.
 * L'insertion rejoint la transaction de l'appelant : un document et son contenu sont enregistrés ou annulés ensemble.
 */
@Component
@ConditionalOnProperty(name = "sharevault.storage.type", havingValue = "database")
public class DatabaseStorageService implements StorageService {

    private static final Pattern STORAGE_KEY = Pattern.compile("[A-Za-z0-9_-]{43}");
    private static final int BUFFER_SIZE = 8192;

    private final JdbcTemplate jdbc;
    private final long maxBytes;
    private final TokenGenerator keyGenerator;

    public DatabaseStorageService(JdbcTemplate jdbc, StorageProperties properties, TokenGenerator keyGenerator) {
        this.jdbc = jdbc;
        this.maxBytes = properties.maxFileSize().toBytes();
        this.keyGenerator = keyGenerator;
    }

    @Override
    public StoredFile store(InputStream content) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] bytes = readWithLimit(content, digest);
            if (bytes.length == 0) {
                throw new InvalidFileException("Le fichier est vide");
            }
            String key = keyGenerator.generate();
            jdbc.update("INSERT INTO stored_file_content (storage_key, content) VALUES (?, ?)", key, bytes);
            return new StoredFile(key, bytes.length, HexFormat.of().formatHex(digest.digest()));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 est garanti par la plateforme Java", e);
        }
    }

    @Override
    public InputStream open(String storageKey) {
        if (storageKey == null || !STORAGE_KEY.matcher(storageKey).matches()) {
            throw new IllegalArgumentException("Clé de stockage invalide");
        }
        List<byte[]> rows = jdbc.query("SELECT content FROM stored_file_content WHERE storage_key = ?",
                (rs, rowNum) -> rs.getBytes(1), storageKey);
        if (rows.isEmpty()) {
            throw new IllegalStateException("Contenu introuvable pour un document référencé");
        }
        return new ByteArrayInputStream(rows.getFirst());
    }

    /**
     * La limite est contrôlée pendant la lecture : un flux trop gros n'est jamais chargé en entier en mémoire.
     */
    private byte[] readWithLimit(InputStream content, MessageDigest digest) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[BUFFER_SIZE];
        long size = 0;
        int read;
        while ((read = content.read(buffer)) != -1) {
            size += read;
            if (size > maxBytes) {
                throw new InvalidFileException("Le fichier dépasse la taille maximale autorisée");
            }
            digest.update(buffer, 0, read);
            out.write(buffer, 0, read);
        }
        return out.toByteArray();
    }
}
