package sonus.project.service;

import sonus.project.exception.BadRequestException;

import java.nio.file.Paths;
import java.util.Locale;
import java.util.UUID;

final class FileStorageKeys {

    private static final int MAX_EXTENSION_LENGTH = 10;

    private FileStorageKeys() {
    }

    static String generate(String prefix, String originalFilename) {
        return normalizePrefix(prefix) + "/" + UUID.randomUUID() + extension(originalFilename);
    }

    static void requireContent(byte[] content) {
        if (content == null || content.length == 0) {
            throw new BadRequestException("FILE_EMPTY", "Файл пустой");
        }
    }

    static void validateKey(String key) {
        if (key == null || key.isBlank()) {
            throw new BadRequestException("INVALID_FILE_KEY", "Некорректный ключ файла");
        }
        String normalized = key.replace('\\', '/');
        if (normalized.startsWith("/") || normalized.contains("..")) {
            throw new BadRequestException("INVALID_FILE_KEY", "Некорректный ключ файла");
        }
    }

    static String sanitizeFileName(String originalFilename) {
        if (originalFilename == null || originalFilename.isBlank()) {
            return "file";
        }
        String name;
        try {
                                    name = Paths.get(originalFilename.replace('\\', '/')).getFileName().toString();
        } catch (RuntimeException exception) {
            name = originalFilename;
        }
        name = name.replaceAll("[\\p{Cntrl}]", "").trim();
        if (name.isBlank()) {
            return "file";
        }
        return name.length() > 255 ? name.substring(0, 255) : name;
    }

    private static String normalizePrefix(String prefix) {
        if (prefix == null || prefix.isBlank()) {
            throw new BadRequestException("INVALID_FILE_KEY", "Некорректный префикс файла");
        }
        String normalized = prefix.replace('\\', '/').replaceAll("^/+", "").replaceAll("/+$", "");
        if (normalized.isBlank() || normalized.contains("..")) {
            throw new BadRequestException("INVALID_FILE_KEY", "Некорректный префикс файла");
        }
        return normalized;
    }

    private static String extension(String originalFilename) {
        if (originalFilename == null) {
            return "";
        }
        int dot = originalFilename.lastIndexOf('.');
        if (dot < 0 || dot == originalFilename.length() - 1) {
            return "";
        }
        String candidate = originalFilename.substring(dot + 1);
        if (candidate.length() > MAX_EXTENSION_LENGTH
                || !candidate.chars().allMatch(character -> Character.isLetterOrDigit(character))) {
            return "";
        }
        return "." + candidate.toLowerCase(Locale.ROOT);
    }
}
