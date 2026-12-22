package sonus.project.service;

import sonus.project.common.validation.ValidationUtils;
import sonus.project.dto.employment.AssignEmploymentRequest;
import sonus.project.dto.employment.EmploymentResponse;
import sonus.project.dto.employment.UpdateEmploymentRoleRequest;
import sonus.project.entity.Concert;
import sonus.project.entity.ConcertRole;
import sonus.project.entity.Employment;
import sonus.project.entity.EmploymentStatus;
import sonus.project.entity.User;
import sonus.project.exception.ConflictException;
import sonus.project.exception.NotFoundException;
import sonus.project.repository.EmploymentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class EmploymentService {

    private final EmploymentRepository employmentRepository;
    private final ConcertAccessService accessService;

    public EmploymentService(
            EmploymentRepository employmentRepository,
            ConcertAccessService accessService
    ) {
        this.employmentRepository = employmentRepository;
        this.accessService = accessService;
    }

    @Transactional
    public EmploymentResponse assign(UUID actorId, UUID concertId, AssignEmploymentRequest request) {
        AssignEmploymentRequest safeRequest = ValidationUtils.requireField(request, "Тело запроса");
        UUID targetUserId = ValidationUtils.requireField(safeRequest.userId(), "ID пользователя");
        ConcertRole role = ValidationUtils.requireField(safeRequest.role(), "Роль");

        authorizeRoleChange(actorId, concertId, role);
        Concert concert = accessService.requireConcert(concertId);

        User target = accessService.requireUser(targetUserId);
        if (target.isBlocked()) {
            throw new ConflictException("USER_BLOCKED", "Нельзя назначить заблокированного сотрудника");
        }
                employmentRepository.lockAssignment(
                "employment:" + concertId + ":" + targetUserId + ":" + role
        );
        if (employmentRepository.existsByUserIdAndConcertIdAndRoleAndStatus(
                targetUserId,
                concertId,
                role,
                EmploymentStatus.ACTIVE
        )) {
            throw new ConflictException(
                    "EMPLOYMENT_EXISTS",
                    "У сотрудника уже есть эта роль на концерте"
            );
        }

        Employment employment = employmentRepository
                .findByUserIdAndConcertIdAndRole(targetUserId, concertId, role)
                .orElseGet(() -> {
                    Employment created = new Employment();
                    created.setUser(target);
                    created.setConcert(concert);
                    created.setRole(role);
                    return created;
                });
        employment.setStatus(EmploymentStatus.ACTIVE);
        employmentRepository.save(employment);

        return EmploymentResponse.from(employment);
    }

    @Transactional
    public EmploymentResponse updateRole(
            UUID actorId,
            UUID concertId,
            UUID employmentId,
            UpdateEmploymentRoleRequest request
    ) {
        UpdateEmploymentRoleRequest safeRequest = ValidationUtils.requireField(request, "Тело запроса");
        ConcertRole newRole = ValidationUtils.requireField(safeRequest.role(), "Роль");
        UUID safeEmploymentId = ValidationUtils.requireField(employmentId, "ID назначения");

        authorizeRoleChange(actorId, concertId, newRole);

        Employment employment = findEmployment(concertId, safeEmploymentId);
        if (employment.getRole() == ConcertRole.MANAGER) {
            accessService.requireAdmin(actorId);
        }
        if (employment.getStatus() != EmploymentStatus.ACTIVE) {
            throw new ConflictException(
                    "EMPLOYMENT_NOT_ACTIVE",
                    "Нельзя изменить отменённое или завершённое назначение"
            );
        }
        if (employment.getUser().isBlocked()) {
            throw new ConflictException("USER_BLOCKED", "Нельзя изменить роль заблокированного сотрудника");
        }
        if (employment.getRole() == newRole) {
            return EmploymentResponse.from(employment);
        }

        UUID targetUserId = employment.getUser().getId();
        if (employmentRepository.existsByUserIdAndConcertIdAndRoleAndStatus(
                targetUserId,
                concertId,
                newRole,
                EmploymentStatus.ACTIVE
        )) {
            throw new ConflictException(
                    "EMPLOYMENT_EXISTS",
                    "У сотрудника уже есть эта роль на концерте"
            );
        }

                                Optional<Employment> inactiveDuplicate = employmentRepository
                .findByUserIdAndConcertIdAndRole(targetUserId, concertId, newRole);
        if (inactiveDuplicate.isPresent()) {
            Employment reactivated = inactiveDuplicate.get();
            reactivated.setStatus(EmploymentStatus.ACTIVE);
            employment.setStatus(EmploymentStatus.CANCELLED);
            return EmploymentResponse.from(reactivated);
        }

        employment.setRole(newRole);
        return EmploymentResponse.from(employment);
    }

    @Transactional
    public void remove(UUID actorId, UUID concertId, UUID employmentId) {
        UUID safeEmploymentId = ValidationUtils.requireField(employmentId, "ID назначения");

        accessService.requireManagerOfConcert(actorId, concertId);

        Employment employment = findEmployment(concertId, safeEmploymentId);
        if (employment.getRole() == ConcertRole.MANAGER) {
            accessService.requireAdmin(actorId);
        }

                        employment.setStatus(EmploymentStatus.CANCELLED);
    }

    @Transactional(readOnly = true)
    public List<EmploymentResponse> listStaff(UUID actorId, UUID concertId) {
        accessService.requireManagerOfConcert(actorId, concertId);
        accessService.requireConcert(concertId);

        return employmentRepository.findByConcertIdAndStatus(concertId, EmploymentStatus.ACTIVE)
                .stream()
                .sorted(Comparator
                        .comparing(Employment::getRole)
                        .thenComparing(employment -> employment.getUser().getLastName())
                        .thenComparing(employment -> employment.getUser().getFirstName()))
                .map(EmploymentResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<EmploymentResponse> listMine(UUID userId) {
        accessService.requireActiveUser(userId);

        return employmentRepository.findByUserId(userId)
                .stream()
                .sorted(Comparator
                        .comparing((Employment employment) -> employment.getConcert().getStartsAt())
                        .reversed())
                .map(EmploymentResponse::from)
                .toList();
    }

    private void authorizeRoleChange(UUID actorId, UUID concertId, ConcertRole role) {
        if (role == ConcertRole.MANAGER) {
            accessService.requireAdmin(actorId);
        } else {
            accessService.requireManagerOfConcert(actorId, concertId);
        }
    }

    private Employment findEmployment(UUID concertId, UUID employmentId) {
        Employment employment = employmentRepository.findById(employmentId)
                .orElseThrow(() -> new NotFoundException(
                        "EMPLOYMENT_NOT_FOUND",
                        "Назначение не найдено"
                ));

        if (!employment.getConcert().getId().equals(concertId)) {
            throw new NotFoundException("EMPLOYMENT_NOT_FOUND", "Назначение не найдено");
        }

        return employment;
    }
}
