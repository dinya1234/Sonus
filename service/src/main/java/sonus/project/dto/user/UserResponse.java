package sonus.project.dto.user;

import sonus.project.entity.User;

import java.time.Instant;
import java.util.UUID;

public record UserResponse(
        UUID id,
        String email,
        String firstName,
        String lastName,
        String phone,
        String avatarUrl,
        boolean isManager,
        boolean isAdmin,
        boolean isBlocked,
        Instant createdAt,
        Instant updatedAt
) {

    private static final String AVATAR_PATH_PREFIX = "/api/v1/users/";

    public static UserResponse from(User user) {
        return new UserResponse(
                user.getId(),
                user.getEmail(),
                user.getFirstName(),
                user.getLastName(),
                user.getPhone(),
                resolveAvatarUrl(user),
                user.isManager(),
                user.isAdmin(),
                user.isBlocked(),
                user.getCreatedAt(),
                user.getUpdatedAt()
        );
    }

    public static String resolveAvatarUrl(User user) {
        if (user.getAvatarKey() != null) {
            return avatarPath(user.getId());
        }
        return user.getAvatarUrl();
    }

    public static String avatarPath(UUID userId) {
        return AVATAR_PATH_PREFIX + userId + "/avatar";
    }
}
