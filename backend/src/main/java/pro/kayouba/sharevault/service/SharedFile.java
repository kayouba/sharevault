package pro.kayouba.sharevault.service;

public record SharedFile(String storageKey, String filename, String contentType, long sizeBytes) {
}
