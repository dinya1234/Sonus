package sonus.project.dto.accesslist;

import sonus.project.dto.user.UserSummaryResponse;
import sonus.project.entity.AccessListEntry;

import java.time.Instant;
import java.util.UUID;

public record AccessListEntryResponse(
        UUID id,
        String fullName,
        String phone,
        String note,
        boolean used,
        Instant usedAt,
        UserSummaryResponse checkedBy,
        UserSummaryResponse createdBy,
        Instant createdAt,
        Instant updatedAt
) {

    public static AccessListEntryResponse from(AccessListEntry entry) {
        return new AccessListEntryResponse(
                entry.getId(),
                entry.getFullName(),
                entry.getPhone(),
                entry.getNote(),
                entry.isUsed(),
                entry.getUsedAt(),
                entry.getCheckedBy() == null
                        ? null
                        : UserSummaryResponse.from(entry.getCheckedBy()),
                UserSummaryResponse.from(entry.getCreatedBy()),
                entry.getCreatedAt(),
                entry.getUpdatedAt()
        );
    }
}
