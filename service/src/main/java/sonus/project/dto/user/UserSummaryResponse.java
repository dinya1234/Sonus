package sonus.project.dto.user;

import sonus.project.entity.User;

import java.util.UUID;

public record UserSummaryResponse(
        UUID id,
        String email,
        String firstName,
        String lastName,
        String avatarUrl
) {

    public static UserSummaryResponse from(User user) {
        return new UserSummaryResponse(
                user.getId(),
                user.getEmail(),
                user.getFirstName(),
                user.getLastName(),
                UserResponse.resolveAvatarUrl(user)
        );
    }
}
