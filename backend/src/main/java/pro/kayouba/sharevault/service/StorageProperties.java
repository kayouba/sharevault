package pro.kayouba.sharevault.service;

import java.nio.file.Path;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.unit.DataSize;

@ConfigurationProperties("sharevault.storage")
public record StorageProperties(Path root, DataSize maxFileSize) {
}
