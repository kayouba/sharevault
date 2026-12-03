package pro.kayouba.sharevault.web.dto;

import java.time.Instant;

public record AccessLogEntryResponse(Long id, Instant occurredAt, String outcome, String ipHash, String userAgent,
                                     String previousHash, String entryHash) {
}
