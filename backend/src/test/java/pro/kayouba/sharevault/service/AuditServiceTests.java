package pro.kayouba.sharevault.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import pro.kayouba.sharevault.TestcontainersConfiguration;
import pro.kayouba.sharevault.config.ClockConfig;
import pro.kayouba.sharevault.domain.AccessLogEntry;
import pro.kayouba.sharevault.domain.AccessOutcome;
import pro.kayouba.sharevault.domain.AppUser;
import pro.kayouba.sharevault.domain.Document;
import pro.kayouba.sharevault.domain.Role;
import pro.kayouba.sharevault.domain.ShareLink;
import pro.kayouba.sharevault.repository.AccessLogRepository;
import pro.kayouba.sharevault.repository.AppUserRepository;
import pro.kayouba.sharevault.repository.DocumentRepository;
import pro.kayouba.sharevault.repository.ShareLinkRepository;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({TestcontainersConfiguration.class, ClockConfig.class, IpHasher.class, AuditService.class})
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class AuditServiceTests {

    private static final String IP = "203.0.113.7";
    private static final int CONCURRENT_ACCESSES = 20;

    @Autowired
    private AuditService audit;
    @Autowired
    private AccessLogRepository accessLog;
    @Autowired
    private AppUserRepository users;
    @Autowired
    private DocumentRepository documents;
    @Autowired
    private ShareLinkRepository links;

    private UUID linkId;

    @BeforeEach
    void createLink() {
        Instant now = Instant.now();
        AppUser owner = users.save(new AppUser(UUID.randomUUID() + "@test.local", "h", "Owner", Role.USER, now));
        Document document = documents.save(new Document(owner, "a.pdf", "application/pdf", 10,
                UUID.randomUUID().toString(), "sum", now));
        linkId = links.save(new ShareLink(document, owner, UUID.randomUUID().toString(), null, null, null, now))
                .getId();
    }

    @Test
    void successiveEntriesFormAValidChainReadBackFromDatabase() {
        audit.record(linkId, AccessOutcome.GRANTED, IP, "agent");
        audit.record(linkId, AccessOutcome.BAD_PASSWORD, IP, "agent");
        audit.record(linkId, AccessOutcome.GRANTED, IP, "agent");

        List<AccessLogEntry> entries = accessLog.findByShareLinkIdOrderByIdAsc(linkId);
        assertThat(entries).hasSize(3);
        assertThat(entries.get(0).getPreviousHash()).isEqualTo(AuditChain.GENESIS_HASH);
        assertThat(audit.verify(linkId)).isEqualTo(IntegrityReport.valid(3));
    }

    @Test
    void concurrentAccessesKeepTheChainValid() throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(CONCURRENT_ACCESSES);
        try {
            CountDownLatch start = new CountDownLatch(1);
            List<Future<?>> results = new ArrayList<>();
            for (int i = 0; i < CONCURRENT_ACCESSES; i++) {
                results.add(executor.submit(() -> {
                    start.await();
                    audit.record(linkId, AccessOutcome.GRANTED, IP, "agent");
                    return null;
                }));
            }
            start.countDown();
            for (Future<?> result : results) {
                result.get(30, TimeUnit.SECONDS);
            }
        } finally {
            executor.shutdownNow();
        }

        assertThat(audit.verify(linkId)).isEqualTo(IntegrityReport.valid(CONCURRENT_ACCESSES));
    }

    @Test
    void ipIsStoredHashedAndUserAgentTruncated() {
        audit.record(linkId, AccessOutcome.GRANTED, IP, "x".repeat(400));

        AccessLogEntry entry = accessLog.findByShareLinkIdOrderByIdAsc(linkId).get(0);
        assertThat(entry.getIpHash()).matches("[0-9a-f]{64}").doesNotContain(IP);
        assertThat(entry.getUserAgent()).hasSize(255);
    }

    @Test
    void unknownTokenIsLoggedOutsideAnyChain() {
        AccessLogEntry entry = audit.record(null, AccessOutcome.NOT_FOUND, IP, null);

        assertThat(entry.getShareLinkId()).isNull();
        assertThat(entry.getPreviousHash()).isEqualTo(AuditChain.GENESIS_HASH);
    }
}
