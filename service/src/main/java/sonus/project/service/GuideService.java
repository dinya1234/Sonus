package sonus.project.service;

import sonus.project.dto.guide.GuideResponse;
import sonus.project.entity.Employment;
import sonus.project.entity.EmploymentStatus;
import sonus.project.entity.Guide;
import sonus.project.exception.ForbiddenException;
import sonus.project.exception.NotFoundException;
import sonus.project.repository.EmploymentRepository;
import sonus.project.repository.GuideRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class GuideService {

    private final GuideRepository guideRepository;
    private final EmploymentRepository employmentRepository;
    private final ConcertAccessService accessService;

    public GuideService(
            GuideRepository guideRepository,
            EmploymentRepository employmentRepository,
            ConcertAccessService accessService
    ) {
        this.guideRepository = guideRepository;
        this.employmentRepository = employmentRepository;
        this.accessService = accessService;
    }

    @Transactional(readOnly = true)
    public GuideResponse guideForEmployment(UUID actorId, UUID employmentId) {
        accessService.requireActiveUser(actorId);

        Employment employment = employmentRepository.findById(employmentId)
                .orElseThrow(() -> new NotFoundException(
                        "EMPLOYMENT_NOT_FOUND",
                        "Назначение не найдено"
                ));
        if (!employment.getUser().getId().equals(actorId)) {
            throw new NotFoundException("EMPLOYMENT_NOT_FOUND", "Назначение не найдено");
        }
        if (employment.getStatus() != EmploymentStatus.ACTIVE) {
            throw new ForbiddenException(
                    "EMPLOYMENT_NOT_ACTIVE",
                    "Назначение отменено или завершено"
            );
        }

        Guide guide = guideRepository.findByRole(employment.getRole())
                .orElseThrow(() -> new NotFoundException(
                        "GUIDE_NOT_FOUND",
                        "Руководство для этой роли ещё не опубликовано"
                ));
        return GuideResponse.from(guide);
    }
}
