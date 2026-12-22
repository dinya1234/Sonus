package sonus.project.dto.user;

import jakarta.validation.constraints.NotNull;

public record BooleanFlagRequest(@NotNull Boolean value) {
}
