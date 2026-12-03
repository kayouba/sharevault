package pro.kayouba.sharevault.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.util.unit.DataSize;

class DiskStorageServiceTest {

    private static final String HELLO_SHA256 = "2cf24dba5fb0a30e26e83b2ac5b9e29e1b161e5c1fa7425e73043362938b9824";

    @TempDir
    private Path root;

    private DiskStorageService storage;

    @BeforeEach
    void setUp() {
        storage = new DiskStorageService(new StorageProperties(root, DataSize.ofBytes(10)), new TokenGenerator());
    }

    private static InputStream bytes(String content) {
        return new ByteArrayInputStream(content.getBytes(StandardCharsets.UTF_8));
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
    void rejectsFileOverTheLimitWhileStreamingAndLeavesNothingOnDisk() throws IOException {
        assertThatThrownBy(() -> storage.store(bytes("eleven char")))
                .isInstanceOf(InvalidFileException.class);
        try (Stream<Path> files = Files.list(root)) {
            assertThat(files).isEmpty();
        }
    }

    @Test
    void rejectsEmptyFile() {
        assertThatThrownBy(() -> storage.store(bytes(""))).isInstanceOf(InvalidFileException.class);
    }

    @Test
    void refusesKeysThatCouldEscapeTheStorageRoot() {
        assertThatThrownBy(() -> storage.open("../../etc/passwd")).isInstanceOf(IllegalArgumentException.class);
    }
}
