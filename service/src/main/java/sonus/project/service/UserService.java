package sonus.project.service;

import sonus.project.common.validation.ImageType;
import sonus.project.common.validation.PasswordPolicy;
import sonus.project.common.validation.ValidationUtils;
import sonus.project.dto.common.PageResponse;
import sonus.project.dto.user.CreateUserRequest;
import sonus.project.dto.user.UpdateProfileRequest;
import sonus.project.dto.user.UserResponse;
import sonus.project.dto.user.UserSummaryResponse;
import sonus.project.entity.User;
import sonus.project.exception.BadRequestException;
import sonus.project.exception.ConflictException;
import sonus.project.exception.NotFoundException;
import sonus.project.repository.UserRepository;
import org.springframework.core.io.Resource;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
public class UserService {

    private static final long MAX_AVATAR_SIZE_BYTES = 10L * 1024 * 1024;

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final ConcertAccessService accessService;
    private final FileStorage fileStorage;
    private final PresenceService presenceService;

    public UserService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            ConcertAccessService accessService,
            FileStorage fileStorage,
            PresenceService presenceService
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.accessService = accessService;
        this.fileStorage = fileStorage;
        this.presenceService = presenceService;
    }

    @Transactional(readOnly = true)
    public UserResponse getProfile(UUID userId) {
        return UserResponse.from(accessService.requireActiveUser(userId));
    }

    @Transactional(readOnly = true)
    public List<UserResponse> listUsers(UUID actorId) {
        accessService.requireAdmin(actorId);
        return userRepository.findAllByOrderByLastNameAscFirstNameAsc()
                .stream()
                .filter(user -> !user.isDeleted())
                .map(UserResponse::from)
                .toList();
    }

    @Transactional
    public UserResponse createUser(UUID actorId, CreateUserRequest request) {
        accessService.requireAdmin(actorId);
        CreateUserRequest safeRequest = ValidationUtils.requireField(request, "Тело запроса");
        String email = ValidationUtils.requireEmail(safeRequest.email());
        String password = PasswordPolicy.require(safeRequest.password());
        String firstName = ValidationUtils.requireText(safeRequest.firstName(), "Имя", 100);
        String lastName = ValidationUtils.requireText(safeRequest.lastName(), "Фамилия", 100);
        String phone = ValidationUtils.optionalText(safeRequest.phone(), "Телефон", 30);

        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new ConflictException("EMAIL_ALREADY_EXISTS", "Пользователь с таким email уже существует");
        }

        User user = new User();
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(password));
        user.setFirstName(firstName);
        user.setLastName(lastName);
        user.setPhone(phone);
        user.setManager(safeRequest.manager());
        user.setAdmin(false);
        user.setBlocked(false);

        try {
            userRepository.saveAndFlush(user);
        } catch (DataIntegrityViolationException exception) {
            throw new ConflictException("EMAIL_ALREADY_EXISTS", "Пользователь с таким email уже существует");
        }

        return UserResponse.from(user);
    }

    @Transactional(readOnly = true)
    public PageResponse<UserSummaryResponse> searchDirectory(
            UUID actorId,
            String query,
            int page,
            int size
    ) {
        accessService.requireActiveUser(actorId);

        PageRequest pageable = ValidationUtils.pageRequest(page, size);
        String normalizedQuery = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);

        Page<User> users = normalizedQuery.isEmpty()
                ? userRepository.findByBlockedFalseOrderByLastNameAscFirstNameAsc(pageable)
                : userRepository.searchActive(likePattern(normalizedQuery), pageable);

        return PageResponse.from(users, UserSummaryResponse::from);
    }

    private static String likePattern(String normalizedQuery) {
        String escaped = normalizedQuery
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
        return "%" + escaped + "%";
    }

    @Transactional
    public UserResponse updateProfile(UUID userId, UpdateProfileRequest request) {
        User user = accessService.requireActiveUser(userId);
        UpdateProfileRequest safeRequest = ValidationUtils.requireField(request, "Тело запроса");

        user.setFirstName(ValidationUtils.requireText(safeRequest.firstName(), "Имя", 100));
        user.setLastName(ValidationUtils.requireText(safeRequest.lastName(), "Фамилия", 100));
        user.setPhone(ValidationUtils.optionalText(safeRequest.phone(), "Телефон", 30));
        user.setAvatarUrl(ValidationUtils.optionalText(safeRequest.avatarUrl(), "Ссылка на аватар", 2048));

        return UserResponse.from(user);
    }

    @Transactional
    public UserResponse uploadAvatar(UUID userId, MultipartFile file) {
        User user = accessService.requireActiveUser(userId);
                user = userRepository.findForUpdate(userId).orElse(user);
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("FILE_REQUIRED", "Выберите файл аватара");
        }

        byte[] content;
        try {
            content = file.getBytes();
        } catch (IOException exception) {
            throw new BadRequestException("FILE_READ_ERROR", "Не удалось прочитать файл");
        }
        if (content.length > MAX_AVATAR_SIZE_BYTES) {
            throw new BadRequestException(
                    "FILE_TOO_LARGE",
                    "Аватар не может быть больше " + (MAX_AVATAR_SIZE_BYTES / (1024 * 1024)) + " МБ"
            );
        }

        ImageType imageType = ImageType.detect(content)
                .orElseThrow(() -> new BadRequestException(
                        "INVALID_IMAGE",
                        "Аватар должен быть изображением JPEG, PNG, GIF или WEBP"
                ));

        String previousKey = user.getAvatarKey();
        FileStorage.StoredFile stored = fileStorage.store(
                "avatars/" + user.getId(),
                "avatar" + imageType.extension(),
                imageType.mediaType(),
                content
        );

                        user.setAvatarKey(stored.key());
        FileCleanup.deleteIfNotCommitted(fileStorage, List.of(stored.key()));
        deleteFilesAfterCommit(previousKey == null ? List.of() : List.of(previousKey));
        return UserResponse.from(user);
    }

    @Transactional
    public void deleteAvatar(UUID userId) {
        User user = accessService.requireActiveUser(userId);
                user = userRepository.findForUpdate(userId).orElse(user);
        String previousKey = user.getAvatarKey();
        if (previousKey == null) {
            return;
        }

        user.setAvatarKey(null);
        deleteFilesAfterCommit(List.of(previousKey));
    }

    @Transactional(readOnly = true)
    public Resource loadAvatar(UUID actorId, UUID targetUserId) {
        accessService.requireActiveUser(actorId);
        UUID safeTargetUserId = ValidationUtils.requireField(targetUserId, "ID пользователя");
        User target = accessService.requireUser(safeTargetUserId);
        if (target.getAvatarKey() == null) {
            throw new NotFoundException("AVATAR_NOT_FOUND", "Аватар не загружен");
        }
        return fileStorage.load(target.getAvatarKey());
    }

    @Transactional
    public UserResponse setManager(UUID actorId, UUID targetUserId, boolean value) {
        accessService.requireAdmin(actorId);
        UUID safeTargetUserId = ValidationUtils.requireField(targetUserId, "ID пользователя");
        User target = accessService.requireUser(safeTargetUserId);
        if (target.isDeleted()) {
            throw new ConflictException("USER_DELETED", "Пользователь удалён");
        }
        target.setManager(value);
        return UserResponse.from(target);
    }

    @Transactional
    public UserResponse setBlocked(UUID actorId, UUID targetUserId, boolean value) {
        accessService.requireAdmin(actorId);
        UUID safeTargetUserId = ValidationUtils.requireField(targetUserId, "ID пользователя");
        if (value && actorId.equals(safeTargetUserId)) {
            throw new ConflictException("CANNOT_BLOCK_SELF", "Нельзя заблокировать самого себя");
        }
        User target = accessService.requireUser(safeTargetUserId);
        if (target.isDeleted()) {
            throw new ConflictException("USER_DELETED", "Пользователь удалён");
        }
        target.setBlocked(value);
        if (value) {
                                    presenceService.markOffline(safeTargetUserId);
        }
        return UserResponse.from(target);
    }

    @Transactional
    public void deleteUser(UUID actorId, UUID targetUserId) {
        accessService.requireAdmin(actorId);
        UUID safeTargetUserId = ValidationUtils.requireField(targetUserId, "ID пользователя");
        if (actorId.equals(safeTargetUserId)) {
            throw new ConflictException("CANNOT_DELETE_SELF", "Нельзя удалить самого себя");
        }
        User target = accessService.requireUser(safeTargetUserId);
        if (target.isAdmin()) {
            throw new ConflictException("CANNOT_DELETE_ADMIN", "Нельзя удалить администратора");
        }
        if (target.isDeleted()) {
            throw new ConflictException("USER_ALREADY_DELETED", "Пользователь уже удалён");
        }

        String avatarKey = target.getAvatarKey();
        target.setDeleted(true);
        target.setBlocked(true);
        target.setManager(false);
        target.setEmail("deleted-" + safeTargetUserId + "@invalid.local");
        target.setFirstName("Удалён");
        target.setLastName("пользователь");
        target.setPhone(null);
        target.setAvatarKey(null);
        target.setAvatarUrl(null);
        target.setPasswordHash(passwordEncoder.encode(UUID.randomUUID().toString()));
        presenceService.markOffline(safeTargetUserId);

        if (avatarKey != null && !avatarKey.isBlank()) {
            deleteFilesAfterCommit(List.of(avatarKey));
        }
    }

    private void deleteFilesAfterCommit(List<String> keys) {
        FileCleanup.deleteAfterCommit(fileStorage, keys);
    }
}
