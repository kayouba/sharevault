package pro.kayouba.sharevault.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.jdbc.JdbcTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.unit.DataSize;
import pro.kayouba.sharevault.TestcontainersConfiguration;

@JdbcTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(TestcontainersConfiguration.class)
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class DatabaseStorageServiceTests {

    private static final String HELLO_SHA256 = "2cf24dba5fb0a30e26e83b2ac5b9e29e1b161e5c1fa7425e73043362938b9824";

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private PlatformTransactionManager transactionManager;

    private DatabaseStorageService storage;

    @BeforeEach
    void setUp() {
        jdbc.update("DELETE FROM stored_file_content");
        storage = new DatabaseStorageService(jdbc, new StorageProperties(null, DataSize.ofBytes(10)),
                new TokenGenerator());
    }

    private static InputStream bytes(String content) {
        return new ByteArrayInputStream(content.getBytes(StandardCharsets.UTF_8));
    }

    private int storedRows() {
        return jdbc.queryForObject("SELECT count(*) FROM stored_file_content", Integer.class);
    }

    @Test
    void storesUnderUnguessableKeyWithSizeAndChecksum() throws IOException {
        StoredFile stored = storage.store(bytes("hello"));

        assertThat(stored.storageKey()).matches("[A-Za-z0-9_-]{43}");
        assertThat(stored.sizeBytes()).isEqualTo(5);
        assertThat(stored.checksumSha256()).isEqualTo(HELLO_SHA256);
        try (InputStream in = storage.open(stored.storageKey())) {
            assertThat(new String(in.readAllBytes(), StandardCharsets.UTF_8)).isEqualTo("hello");
        }
    }

    @Test
    void rejectsFileOverTheLimitAndStoresNothing() {
        assertThatThrownBy(() -> storage.store(bytes("eleven char")))
                .isInstanceOf(InvalidFileException.class);
        assertThat(storedRows()).isZero();
    }

    @Test
    void rejectsEmptyFile() {
        assertThatThrownBy(() -> storage.store(bytes(""))).isInstanceOf(InvalidFileException.class);
        assertThat(storedRows()).isZero();
    }

    @Test
    void contentIsRolledBackWithTheCallerTransaction() {
        TransactionTemplate transaction = new TransactionTemplate(transactionManager);

        assertThatThrownBy(() -> transaction.executeWithoutResult(status -> {
            storage.store(bytes("hello"));
            throw new IllegalStateException("échec de l'enregistrement du document");
        })).isInstanceOf(IllegalStateException.class);

        assertThat(storedRows()).isZero();
    }

    @Test
    void refusesMalformedKeys() {
        assertThatThrownBy(() -> storage.open("../../etc/passwd")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void reportsUnknownKeyAsMissingContent() {
        String unknown = new TokenGenerator().generate();

        assertThatThrownBy(() -> storage.open(unknown)).isInstanceOf(IllegalStateException.class);
    }
}
