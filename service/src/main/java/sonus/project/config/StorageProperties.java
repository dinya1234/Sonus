package sonus.project.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.nio.file.Path;

@ConfigurationProperties(prefix = "app.storage")
public record StorageProperties(Path root) {

    public StorageProperties {
        if (root == null) {
            root = Path.of("uploads");
        }
    }
}
