package pro.kayouba.sharevault.service;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.HexFormat;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Hache une adresse IP avec un sel applicatif (HMAC-SHA256). L'IP en clair n'est jamais conservée.
 */
@Component
public class IpHasher {

    private static final String ALGORITHM = "HmacSHA256";
    private static final int MIN_SALT_LENGTH = 32;

    private final SecretKeySpec key;

    public IpHasher(@Value("${sharevault.audit.ip-hash-salt}") String salt) {
        if (salt == null || salt.length() < MIN_SALT_LENGTH) {
            throw new IllegalStateException("IP_HASH_SALT doit contenir au moins " + MIN_SALT_LENGTH + " caractères");
        }
        this.key = new SecretKeySpec(salt.getBytes(StandardCharsets.UTF_8), ALGORITHM);
    }

    public String hash(String ip) {
        try {
            Mac mac = Mac.getInstance(ALGORITHM);
            mac.init(key);
            return HexFormat.of().formatHex(mac.doFinal(ip.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HmacSHA256 est garanti par la plateforme Java", e);
        }
    }
}
