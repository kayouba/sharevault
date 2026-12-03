package pro.kayouba.sharevault;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.SQLException;
import java.util.UUID;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.jdbc.JdbcTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;

@JdbcTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(TestcontainersConfiguration.class)
class SchemaMigrationTests {

    @Autowired
    private JdbcTemplate jdbc;

    private UUID linkId;

    @BeforeEach
    void insertLinkWithOneLogEntry() {
        UUID userId = UUID.randomUUID();
        UUID documentId = UUID.randomUUID();
        linkId = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO app_user (id, email, password_hash, display_name, role, created_at)
                VALUES (?, ?, 'hash', 'Test', 'USER', now())""", userId, userId + "@test.local");
        jdbc.update("""
                INSERT INTO document (id, owner_id, original_filename, content_type, size_bytes,
                                      storage_key, checksum_sha256, created_at)
                VALUES (?, ?, 'a.pdf', 'application/pdf', 10, ?, 'sum', now())""",
                documentId, userId, documentId.toString());
        jdbc.update("""
                INSERT INTO share_link (id, document_id, created_by, token, max_views, created_at)
                VALUES (?, ?, ?, ?, 1, now())""", linkId, documentId, userId, linkId.toString());
        jdbc.update("""
                INSERT INTO access_log (share_link_id, occurred_at, outcome, ip_hash, previous_hash, entry_hash)
                VALUES (?, now(), 'GRANTED', 'ip', 'prev', ?)""", linkId, UUID.randomUUID().toString());
    }

    @Test
    void flywayAppliesInitialMigrationOnEmptyDatabase() {
        Integer applied = jdbc.queryForObject(
                "SELECT count(*) FROM flyway_schema_history WHERE version = '1' AND success", Integer.class);
        assertThat(applied).isEqualTo(1);
    }

    @Test
    void triggerRejectsUpdateOnAccessLog() {
        assertRejectedByAppendOnlyTrigger(() -> jdbc.update("UPDATE access_log SET outcome = 'REVOKED'"));
    }

    @Test
    void triggerRejectsDeleteOnAccessLog() {
        assertRejectedByAppendOnlyTrigger(() -> jdbc.update("DELETE FROM access_log"));
    }

    @Test
    void triggerRejectsTruncateOnAccessLog() {
        assertRejectedByAppendOnlyTrigger(() -> jdbc.execute("TRUNCATE access_log"));
    }

    private static void assertRejectedByAppendOnlyTrigger(ThrowingCallable statement) {
        assertThatThrownBy(statement)
                .isInstanceOf(DataAccessException.class)
                .rootCause()
                .isInstanceOfSatisfying(SQLException.class,
                        e -> assertThat(e.getSQLState()).isEqualTo("42501"))
                .hasMessageContaining("insertion seule");
    }

    @Test
    void databaseRejectsViewCountAboveQuota() {
        assertThatThrownBy(() -> jdbc.update("UPDATE share_link SET view_count = 2 WHERE id = ?", linkId))
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("chk_share_link_quota");
    }

    @Test
    void notFoundEntryMustNotReferenceALink() {
        assertThatThrownBy(() -> jdbc.update("""
                INSERT INTO access_log (share_link_id, occurred_at, outcome, ip_hash, previous_hash, entry_hash)
                VALUES (?, now(), 'NOT_FOUND', 'ip', 'prev', 'h2')""", linkId))
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("chk_access_log_link_presence");
    }
}
