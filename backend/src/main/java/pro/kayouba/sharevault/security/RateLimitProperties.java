package pro.kayouba.sharevault.security;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param capacity          nombre de requêtes autorisées par client et par période
 * @param period            durée au bout de laquelle la capacité est entièrement rechargée
 * @param maxTrackedClients nombre maximal de clients suivis en mémoire, pour borner la consommation
 */
@ConfigurationProperties("sharevault.rate-limit")
public record RateLimitProperties(int capacity, Duration period, int maxTrackedClients) {
}
