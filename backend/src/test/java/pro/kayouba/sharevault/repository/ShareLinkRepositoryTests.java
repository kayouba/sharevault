package pro.kayouba.sharevault.repository;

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
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import pro.kayouba.sharevault.TestcontainersConfiguration;
import pro.kayouba.sharevault.domain.AppUser;
import pro.kayouba.sharevault.domain.Document;
import pro.kayouba.sharevault.domain.Role;
import pro.kayouba.sharevault.domain.ShareLink;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(TestcontainersConfiguration.class)
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class ShareLinkRepositoryTests {

    private static final Instant NOW = Instant.parse("2026-11-30T12:00:00Z");
    private static final int CONCURRENT_REQUESTS = 20;

    @Autowired
    private AppUserRepository users;
    @Autowired
    private DocumentRepository documents;
    @Autowired
    private ShareLinkRepository links;
    @Autowired
    private PlatformTransactionManager transactionManager;

    private TransactionTemplate tx;
    private AppUser owner;
    private Document document;
    private ExecutorService executor;

    @BeforeEach
    void setUp() {
        tx = new TransactionTemplate(transactionManager);
        owner = users.save(new AppUser(UUID.randomUUID() + "@test.local", "h", "Owner", Role.USER, NOW));
        document = documents.save(new Document(owner, "a.pdf", "application/pdf", 10,
                UUID.randomUUID().toString(), "sum", NOW));
        executor = Executors.newFixedThreadPool(CONCURRENT_REQUESTS);
    }

    @AfterEach
    void tearDown() {
        executor.shutdownNow();
    }

    @Test
    void concurrentRequestsOnLastRemainingViewGrantOnlyOne() throws Exception {
        ShareLink link = saveLink(null, 1);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Integer>> results = new ArrayList<>();
        for (int i = 0; i < CONCURRENT_REQUESTS; i++) {
            results.add(executor.submit(() -> {
                start.await();
                return tx.execute(status -> links.incrementViewCountIfAllowed(link.getId(), NOW));
            }));
        }
        start.countDown();

        int granted = 0;
        for (Future<Integer> result : results) {
            granted += result.get(10, TimeUnit.SECONDS);
        }
        assertThat(granted).isEqualTo(1);
        assertThat(links.findById(link.getId()).orElseThrow().getViewCount()).isEqualTo(1);
    }

    @Test
    void unlimitedLinkAlwaysIncrements() {
        ShareLink link = saveLink(null, null);
        for (int i = 0; i < 3; i++) {
            assertThat(increment(link)).isEqualTo(1);
        }
        assertThat(links.findByToken(link.getToken()).orElseThrow().getViewCount()).isEqualTo(3);
    }

    @Test
    void revokedLinkIsNotIncremented() {
        ShareLink link = saveLink(null, null);
        link.revoke(NOW.minusSeconds(1));
        links.save(link);
        assertThat(increment(link)).isZero();
    }

    @Test
    void expiredLinkIsNotIncremented() {
        ShareLink link = saveLink(NOW, null);
        assertThat(increment(link)).isZero();
    }

    @Test
    void revokingAStaleEntityKeepsTheViewCount() {
        ShareLink stale = saveLink(null, 5);
        increment(stale);
        stale.revoke(NOW);
        links.save(stale);
        ShareLink reloaded = links.findById(stale.getId()).orElseThrow();
        assertThat(reloaded.getViewCount()).isEqualTo(1);
        assertThat(reloaded.isRevoked()).isTrue();
    }

    @Test
    void revokeActiveByDocumentKeepsEarlierRevocationDates() {
        ShareLink active = saveLink(null, null);
        ShareLink alreadyRevoked = saveLink(null, null);
        alreadyRevoked.revoke(NOW.minusSeconds(3600));
        links.save(alreadyRevoked);

        int revoked = tx.execute(status -> links.revokeActiveByDocumentId(document.getId(), NOW));

        assertThat(revoked).isEqualTo(1);
        assertThat(links.findById(active.getId()).orElseThrow().getRevokedAt()).isEqualTo(NOW);
        assertThat(links.findById(alreadyRevoked.getId()).orElseThrow().getRevokedAt())
                .isEqualTo(NOW.minusSeconds(3600));
    }

    @Test
    void rereadAfterIncrementInTheSameTransactionSeesTheDatabaseValue() {
        ShareLink link = saveLink(null, 1);

        int viewCountSeenAfterIncrement = tx.execute(status -> {
            links.findById(link.getId()).orElseThrow();
            links.incrementViewCountIfAllowed(link.getId(), NOW);
            return links.findById(link.getId()).orElseThrow().getViewCount();
        });

        assertThat(viewCountSeenAfterIncrement).isEqualTo(1);
    }

    private int increment(ShareLink link) {
        return tx.execute(status -> links.incrementViewCountIfAllowed(link.getId(), NOW));
    }

    private ShareLink saveLink(Instant expiresAt, Integer maxViews) {
        return links.save(new ShareLink(document, owner, UUID.randomUUID().toString(),
                expiresAt, maxViews, null, NOW.minusSeconds(60)));
    }

    @Test
    void revokingACopyLoadedBeforeAnExtensionKeepsTheExtension() throws Exception {
        ShareLink link = saveLink(NOW.plusSeconds(3600), 2);
        CountDownLatch loaded = new CountDownLatch(1);
        CountDownLatch extended = new CountDownLatch(1);

        Future<?> revoker = executor.submit(() -> tx.executeWithoutResult(status -> {
            ShareLink stale = links.findById(link.getId()).orElseThrow();
            loaded.countDown();
            await(extended);
            stale.revoke(NOW);
        }));
        await(loaded);
        tx.executeWithoutResult(status ->
                links.findByIdForUpdate(link.getId()).orElseThrow().extend(NOW.plusSeconds(7200), 5, NOW));
        extended.countDown();
        revoker.get(10, TimeUnit.SECONDS);

        ShareLink result = links.findById(link.getId()).orElseThrow();
        assertThat(result.isRevoked()).isTrue();
        assertThat(result.getMaxViews()).isEqualTo(5);
        assertThat(result.getExpiresAt()).isEqualTo(NOW.plusSeconds(7200));
    }

    private static void await(CountDownLatch latch) {
        try {
            assertThat(latch.await(10, TimeUnit.SECONDS)).isTrue();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }
}
