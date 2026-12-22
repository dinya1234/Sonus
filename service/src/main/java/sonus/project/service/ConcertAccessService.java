package sonus.project.service;

import sonus.project.entity.Concert;
import sonus.project.entity.ConcertRole;
import sonus.project.entity.EmploymentStatus;
import sonus.project.entity.User;
import sonus.project.exception.ForbiddenException;
import sonus.project.exception.NotFoundException;
import sonus.project.repository.ConcertRepository;
import sonus.project.repository.EmploymentRepository;
import sonus.project.repository.UserRepository;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

@Service
public class ConcertAccessService {

    private static final String NOT_ASSIGNED_CODE = "NOT_ASSIGNED";
    private static final String NOT_ASSIGNED_MESSAGE = "Вы не работаете на этом концерте";

    private final UserRepository userRepository;
    private final ConcertRepository concertRepository;
    private final EmploymentRepository employmentRepository;

    public ConcertAccessService(
            UserRepository userRepository,
            ConcertRepository concertRepository,
            EmploymentRepository employmentRepository
    ) {
        this.userRepository = userRepository;
        this.concertRepository = concertRepository;
        this.employmentRepository = employmentRepository;
    }

    public User requireUser(UUID userId) {
        if (userId == null) {
            throw new NotFoundException("USER_NOT_FOUND", "Пользователь не найден");
        }
        return userRepository.findById(userId)
                .orElseThrow(() -> new NotFoundException("USER_NOT_FOUND", "Пользователь не найден"));
    }

    public User requireActiveUser(UUID userId) {
        User user = requireUser(userId);
        if (user.isBlocked()) {
            throw new ForbiddenException("USER_BLOCKED", "Пользователь заблокирован");
        }
        return user;
    }

    public Concert requireConcert(UUID concertId) {
        if (concertId == null) {
            throw new NotFoundException("CONCERT_NOT_FOUND", "Концерт не найден");
        }
        return concertRepository.findById(concertId)
                .orElseThrow(() -> new NotFoundException("CONCERT_NOT_FOUND", "Концерт не найден"));
    }

    public Concert requireConcertForUpdate(UUID concertId) {
        return concertRepository.findForUpdate(concertId).orElseGet(() -> requireConcert(concertId));
    }

    public void requireAdmin(UUID userId) {
        User user = requireActiveUser(userId);
        if (!user.isAdmin()) {
            throw new ForbiddenException("ADMIN_REQUIRED", "Действие доступно только администратору");
        }
    }

    public User requirePlatformManagerOrAdmin(UUID userId) {
        User user = requireActiveUser(userId);
        if (!user.isAdmin() && !user.isManager()) {
            throw new ForbiddenException(
                    "MANAGER_REQUIRED",
                    "Создавать концерты может только менеджер или администратор"
            );
        }
        return user;
    }

    public void requireAccess(UUID userId, UUID concertId) {
        User user = requireActiveUser(userId);
        if (user.isAdmin()) {
            return;
        }
        if (!employmentRepository.existsByUserIdAndConcertIdAndStatus(
                userId,
                concertId,
                EmploymentStatus.ACTIVE
        )) {
            throw new ForbiddenException(NOT_ASSIGNED_CODE, NOT_ASSIGNED_MESSAGE);
        }
    }

    public void requireManagerOfConcert(UUID userId, UUID concertId) {
        User user = requireActiveUser(userId);
        if (user.isAdmin()) {
            return;
        }
        if (!employmentRepository.existsByUserIdAndConcertIdAndStatus(
                userId,
                concertId,
                EmploymentStatus.ACTIVE
        )) {
            throw new ForbiddenException(NOT_ASSIGNED_CODE, NOT_ASSIGNED_MESSAGE);
        }
        if (!employmentRepository.existsByUserIdAndConcertIdAndRoleAndStatus(
                userId,
                concertId,
                ConcertRole.MANAGER,
                EmploymentStatus.ACTIVE
        )) {
            throw new ForbiddenException(
                    "ACCESS_DENIED",
                    "Недостаточно прав для управления этим концертом"
            );
        }
    }

    public User requireAnyRoleUser(UUID userId, UUID concertId, ConcertRole... roles) {
        User user = requireActiveUser(userId);
        if (user.isAdmin()) {
            return user;
        }
        if (!employmentRepository.existsByUserIdAndConcertIdAndStatus(
                userId,
                concertId,
                EmploymentStatus.ACTIVE
        )) {
            throw new ForbiddenException(NOT_ASSIGNED_CODE, NOT_ASSIGNED_MESSAGE);
        }
        if (roles.length == 0) {
            return user;
        }
        if (!employmentRepository.existsByUserIdAndConcertIdAndRoleInAndStatus(
                userId,
                concertId,
                List.of(roles),
                EmploymentStatus.ACTIVE
        )) {
            throw new ForbiddenException(
                    "ACCESS_DENIED",
                    "Недостаточно прав для этого действия на концерте"
            );
        }
        return user;
    }

    public void requireAnyRole(UUID userId, UUID concertId, ConcertRole... roles) {
        requireAnyRoleUser(userId, concertId, roles);
    }

    public boolean hasAnyRole(UUID userId, UUID concertId, ConcertRole... roles) {
        if (roles.length == 0) {
            return employmentRepository.existsByUserIdAndConcertIdAndStatus(
                    userId,
                    concertId,
                    EmploymentStatus.ACTIVE
            );
        }
        return employmentRepository.existsByUserIdAndConcertIdAndRoleInAndStatus(
                userId,
                concertId,
                List.of(roles),
                EmploymentStatus.ACTIVE
        );
    }
}
