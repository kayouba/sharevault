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
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import pro.kayouba.sharevault.TestcontainersConfiguration;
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

/**
 * Parcours complet sur une vraie base : évaluation, incrément atomique et journal chaîné sous concurrence.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class PublicAccessConcurrencyTests {

    private static final int CONCURRENT_DOWNLOADS = 10;

    @Autowired
    private PublicAccessService publicAccess;
    @Autowired
    private AuditService audit;
    @Autowired
    private AppUserRepository users;
    @Autowired
    private DocumentRepository documents;
    @Autowired
    private ShareLinkRepository links;
    @Autowired
    private AccessLogRepository accessLog;

    @Test
    void concurrentDownloadsOnLastRemainingViewGrantExactlyOneAndKeepTheChainValid() throws Exception {
        ShareLink link = createLinkWithQuota(1);

        List<AccessOutcome> outcomes = downloadConcurrently(link.getToken());

        assertThat(outcomes).containsOnlyOnce(AccessOutcome.GRANTED);
        assertThat(outcomes).filteredOn(outcome -> outcome != AccessOutcome.GRANTED)
                .containsOnly(AccessOutcome.QUOTA_EXCEEDED);
        assertThat(links.findById(link.getId()).orElseThrow().getViewCount()).isEqualTo(1);

        List<AccessLogEntry> entries = accessLog.findByShareLinkIdOrderByIdAsc(link.getId());
        assertThat(entries).hasSize(CONCURRENT_DOWNLOADS);
        assertThat(entries).filteredOn(entry -> entry.getOutcome() == AccessOutcome.GRANTED).hasSize(1);
        assertThat(audit.verify(link.getId())).isEqualTo(IntegrityReport.valid(CONCURRENT_DOWNLOADS));
    }

    private List<AccessOutcome> downloadConcurrently(String token) throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(CONCURRENT_DOWNLOADS);
        try {
            CountDownLatch start = new CountDownLatch(1);
            List<Future<AccessOutcome>> futures = new ArrayList<>();
            for (int i = 0; i < CONCURRENT_DOWNLOADS; i++) {
                futures.add(executor.submit(() -> {
                    start.await();
                    return publicAccess.download(token, null, "203.0.113.7", "agent").outcome();
                }));
            }
            start.countDown();
            List<AccessOutcome> outcomes = new ArrayList<>();
            for (Future<AccessOutcome> future : futures) {
                outcomes.add(future.get(30, TimeUnit.SECONDS));
            }
            return outcomes;
        } finally {
            executor.shutdownNow();
        }
    }

    private ShareLink createLinkWithQuota(int maxViews) {
        Instant now = Instant.now();
        AppUser owner = users.save(new AppUser(UUID.randomUUID() + "@test.local", "h", "Owner", Role.USER, now));
        Document document = documents.save(new Document(owner, "a.pdf", "application/pdf", 10,
                UUID.randomUUID().toString(), "sum", now));
        return links.save(new ShareLink(document, owner, UUID.randomUUID().toString(), null, maxViews, null, now));
    }
}
