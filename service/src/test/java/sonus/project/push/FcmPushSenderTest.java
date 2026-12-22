package sonus.project.push;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

@ExtendWith(MockitoExtension.class)
class FcmPushSenderTest {

    private static final String URI =
            "https://fcm.googleapis.com/v1/projects/test-project/messages:send";

    @Mock
    private FcmAccessTokenProvider tokenProvider;

    private MockRestServiceServer server;
    private FcmPushSender sender;

    @BeforeEach
    void setUp() {
        when(tokenProvider.accessToken()).thenReturn("oauth-token");
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        sender = new FcmPushSender(
                new PushProperties(
                        true,
                        new PushProperties.Fcm("test-project", null, null),
                        2000
                ),
                tokenProvider,
                builder,
                new SimpleMeterRegistry()
        );
    }

    @Test
    void sendsNotificationAndDataToFcm() {
        server.expect(requestTo(URI))
                .andExpect(header("Authorization", "Bearer oauth-token"))
                .andRespond(withSuccess());

        PushSender.SendResult result = sender.send(message());

        assertThat(result).isEqualTo(PushSender.SendResult.SENT);
        server.verify();
    }

    @Test
    void unregisteredTokenIsReportedForRemoval() {
        server.expect(requestTo(URI)).andRespond(withStatus(org.springframework.http.HttpStatus.NOT_FOUND)
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"error\":{\"status\":\"UNREGISTERED\"}}"));

        PushSender.SendResult result = sender.send(message());

        assertThat(result).isEqualTo(PushSender.SendResult.INVALID_TOKEN);
        server.verify();
    }

    @Test
    void otherFcmErrorsAreSkipped() {
        server.expect(requestTo(URI)).andRespond(withStatus(org.springframework.http.HttpStatus.INTERNAL_SERVER_ERROR));

        assertThat(sender.send(message())).isEqualTo(PushSender.SendResult.SKIPPED);
        server.verify();
    }

    private PushMessage message() {
        return new PushMessage(
                "device-token",
                "Ivan Petrov",
                "Привет",
                Map.of("type", "MESSAGE_CREATED", "chatId", "chat-1")
        );
    }
}
