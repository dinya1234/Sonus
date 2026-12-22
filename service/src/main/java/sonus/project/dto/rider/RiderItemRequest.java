package sonus.project.dto.rider;

public record RiderItemRequest(
        String name,
        String description,
        Integer quantity,
        String unit
) {
}
