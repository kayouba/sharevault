package pro.kayouba.sharevault.domain;

public enum AccessOutcome {
    GRANTED,
    EXPIRED,
    QUOTA_EXCEEDED,
    REVOKED,
    BAD_PASSWORD,
    NOT_FOUND
}
