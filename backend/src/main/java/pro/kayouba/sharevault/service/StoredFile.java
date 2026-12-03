package pro.kayouba.sharevault.service;

public record StoredFile(String storageKey, long sizeBytes, String checksumSha256) {
}
