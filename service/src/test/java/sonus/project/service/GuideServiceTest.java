package sonus.project.service;

import sonus.project.dto.guide.GuideResponse;
import sonus.project.entity.Concert;
import sonus.project.entity.ConcertRole;
import sonus.project.entity.Employment;
import sonus.project.entity.EmploymentStatus;
import sonus.project.entity.Guide;
import sonus.project.entity.User;
import sonus.project.exception.ForbiddenException;
import sonus.project.exception.NotFoundException;
import sonus.project.repository.ConcertRepository;
import sonus.project.repository.EmploymentRepository;
import sonus.project.repository.GuideRepository;
import sonus.project.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GuideServiceTest {

    @Mock
    private GuideRepository guideRepository;

    @Mock
    private EmploymentRepository employmentRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private ConcertRepository concertRepository;

    private GuideService service;

    @BeforeEach
    void setUp() {
        ConcertAccessService accessService = new ConcertAccessService(
                userRepository,
                concertRepository,
                employmentRepository
        );
        service = new GuideService(guideRepository, employmentRepository, accessService);
    }

    @Test
    void returnsGuideForOwnActiveEmployment() {
        User actor = user();
        Employment employment = employment(actor, ConcertRole.SCAN, EmploymentStatus.ACTIVE);
        Guide guide = guide(ConcertRole.SCAN);
        when(userRepository.findById(actor.getId())).thenReturn(Optional.of(actor));
        when(employmentRepository.findById(employment.getId()))
                .thenReturn(Optional.of(employment));
        when(guideRepository.findByRole(ConcertRole.SCAN)).thenReturn(Optional.of(guide));

        GuideResponse response = service.guideForEmployment(actor.getId(), employment.getId());

        assertThat(response.role()).isEqualTo(ConcertRole.SCAN);
        assertThat(response.title()).isEqualTo("Руководство SCAN");
        assertThat(response.content()).isEqualTo("Инструкция");
    }

    @Test
    void otherUsersEmploymentLooksMissing() {
        User actor = user();
        User other = user();
        Employment employment = employment(other, ConcertRole.MANAGER, EmploymentStatus.ACTIVE);
        when(userRepository.findById(actor.getId())).thenReturn(Optional.of(actor));
        when(employmentRepository.findById(employment.getId()))
                .thenReturn(Optional.of(employment));

        assertThatThrownBy(() -> service.guideForEmployment(
                actor.getId(),
                employment.getId()
        )).isInstanceOfSatisfying(NotFoundException.class, exception ->
                assertThat(exception.getCode()).isEqualTo("EMPLOYMENT_NOT_FOUND"));
    }

    @Test
    void inactiveEmploymentIsForbidden() {
        User actor = user();
        Employment employment = employment(actor, ConcertRole.MERCH, EmploymentStatus.CANCELLED);
        when(userRepository.findById(actor.getId())).thenReturn(Optional.of(actor));
        when(employmentRepository.findById(employment.getId()))
                .thenReturn(Optional.of(employment));

        assertThatThrownBy(() -> service.guideForEmployment(
                actor.getId(),
                employment.getId()
        )).isInstanceOfSatisfying(ForbiddenException.class, exception ->
                assertThat(exception.getCode()).isEqualTo("EMPLOYMENT_NOT_ACTIVE"));
    }

    @Test
    void missingGuideReturnsNotFound() {
        User actor = user();
        Employment employment = employment(actor, ConcertRole.PHOTOGRAPHER, EmploymentStatus.ACTIVE);
        when(userRepository.findById(actor.getId())).thenReturn(Optional.of(actor));
        when(employmentRepository.findById(employment.getId()))
                .thenReturn(Optional.of(employment));
        when(guideRepository.findByRole(ConcertRole.PHOTOGRAPHER))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.guideForEmployment(
                actor.getId(),
                employment.getId()
        )).isInstanceOfSatisfying(NotFoundException.class, exception ->
                assertThat(exception.getCode()).isEqualTo("GUIDE_NOT_FOUND"));
    }

    private User user() {
        User user = new User();
        ReflectionTestUtils.setField(user, "id", UUID.randomUUID());
        user.setEmail("user@example.com");
        user.setFirstName("Ivan");
        user.setLastName("Petrov");
        return user;
    }

    private Employment employment(
            User user,
            ConcertRole role,
            EmploymentStatus status
    ) {
        Employment employment = new Employment();
        ReflectionTestUtils.setField(employment, "id", UUID.randomUUID());
        employment.setUser(user);
        employment.setConcert(new Concert());
        employment.setRole(role);
        employment.setStatus(status);
        return employment;
    }

    private Guide guide(ConcertRole role) {
        Guide guide = new Guide();
        ReflectionTestUtils.setField(guide, "id", UUID.randomUUID());
        guide.setRole(role);
        guide.setTitle("Руководство " + role);
        guide.setContent("Инструкция");
        return guide;
    }
}
