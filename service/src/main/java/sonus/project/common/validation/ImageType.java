package sonus.project.common.validation;

import java.nio.charset.StandardCharsets;
import java.util.Optional;

public record ImageType(String mediaType, String extension) {

    private static final ImageType PNG = new ImageType("image/png", ".png");
    private static final ImageType JPEG = new ImageType("image/jpeg", ".jpg");
    private static final ImageType GIF = new ImageType("image/gif", ".gif");
    private static final ImageType WEBP = new ImageType("image/webp", ".webp");

    private static final byte[] PNG_SIGNATURE = {
            (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A
    };
    private static final byte[] JPEG_SIGNATURE = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF};
    private static final byte[] GIF87A_SIGNATURE = "GIF87a".getBytes(StandardCharsets.US_ASCII);
    private static final byte[] GIF89A_SIGNATURE = "GIF89a".getBytes(StandardCharsets.US_ASCII);
    private static final byte[] RIFF_SIGNATURE = "RIFF".getBytes(StandardCharsets.US_ASCII);
    private static final byte[] WEBP_SIGNATURE = "WEBP".getBytes(StandardCharsets.US_ASCII);

    public static Optional<ImageType> detect(byte[] content) {
        if (content == null || content.length < 4) {
            return Optional.empty();
        }
        if (startsWith(content, PNG_SIGNATURE)) {
            return Optional.of(PNG);
        }
        if (startsWith(content, JPEG_SIGNATURE)) {
            return Optional.of(JPEG);
        }
        if (startsWith(content, GIF87A_SIGNATURE) || startsWith(content, GIF89A_SIGNATURE)) {
            return Optional.of(GIF);
        }
        if (content.length >= 12
                && startsWith(content, RIFF_SIGNATURE)
                && matchesAt(content, 8, WEBP_SIGNATURE)) {
            return Optional.of(WEBP);
        }
        return Optional.empty();
    }

    private static boolean startsWith(byte[] content, byte[] signature) {
        return matchesAt(content, 0, signature);
    }

    private static boolean matchesAt(byte[] content, int offset, byte[] signature) {
        if (content.length < offset + signature.length) {
            return false;
        }
        for (int index = 0; index < signature.length; index++) {
            if (content[offset + index] != signature[index]) {
                return false;
            }
        }
        return true;
    }
}
