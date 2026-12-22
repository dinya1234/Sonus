package sonus.project.dto.user;

import com.fasterxml.jackson.databind.ObjectMapper;
import sonus.project.entity.User;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class UserResponseJsonTest {

    @Test
    void flagNamesStayStableInJson() throws Exception {
        User user = new User();
        user.setEmail("test@example.com");
        user.setFirstName("Test");
        user.setLastName("User");
        user.setManager(true);
        user.setAdmin(false);
        user.setBlocked(true);

        String json = new ObjectMapper()
                .findAndRegisterModules()
                .writeValueAsString(UserResponse.from(user));

        assertThat(json).contains("\"isManager\":true");
        assertThat(json).contains("\"isAdmin\":false");
        assertThat(json).contains("\"isBlocked\":true");
    }
}
