package sonus.project.dto.accesslist;

public record AccessListEntryRequest(
        String fullName,
        String phone,
        String note
) {
}
