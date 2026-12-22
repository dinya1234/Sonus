package sonus.project.push;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.push")
public record PushProperties(
        boolean enabled,
        Fcm fcm,
        long sendTimeoutMs
) {

    public record Fcm(
            String projectId,
            String credentialsJson,
            String credentialsPath
    ) {
    }
}
