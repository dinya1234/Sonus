package sonus.project.service;

import sonus.project.config.AdminBootstrapProperties;
import sonus.project.entity.User;
import sonus.project.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DataIntegrityViolationException;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminBootstrapServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    private AdminBootstrapService service;

    @BeforeEach
    void setUp() {
        service = new AdminBootstrapService(
                userRepository,
                passwordEncoder,
                new AdminBootstrapProperties(null, null, null, null)
        );
    }

    @Test
    void skipsWhenEmailIsNotConfigured() {
        service.bootstrap();

        verifyNoInteractions(userRepository, passwordEncoder);
    }

    @Test
    void skipsWhenAdminAlreadyExists() {
        service = serviceWith("admin@example.com", "password123", "Ivan", "Petrov");
        when(userRepository.existsByAdminTrue()).thenReturn(true);

        service.bootstrap();

        verify(userRepository, never()).findByEmailIgnoreCase(any());
        verify(userRepository, never()).saveAndFlush(any());
    }

    @Test
    void createsFirstAdminWithEncodedPassword() {
        service = serviceWith(" Admin@Example.com ", "password123", " Ivan ", " Petrov ");
        when(userRepository.existsByAdminTrue()).thenReturn(false);
        when(userRepository.findByEmailIgnoreCase("admin@example.com")).thenReturn(Optional.empty());
        when(passwordEncoder.encode("password123")).thenReturn("hash");

        service.bootstrap();

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).saveAndFlush(captor.capture());
        User saved = captor.getValue();
        assertThat(saved.getEmail()).isEqualTo("admin@example.com");
        assertThat(saved.getPasswordHash()).isEqualTo("hash");
        assertThat(saved.getFirstName()).isEqualTo("Ivan");
        assertThat(saved.getLastName()).isEqualTo("Petrov");
        assertThat(saved.isAdmin()).isTrue();
        assertThat(saved.isManager()).isFalse();
        assertThat(saved.isBlocked()).isFalse();
    }

    @Test
    void usesDefaultNamesWhenTheyAreBlank() {
        service = serviceWith("admin@example.com", "password123", " ", null);
        when(userRepository.existsByAdminTrue()).thenReturn(false);
        when(userRepository.findByEmailIgnoreCase("admin@example.com")).thenReturn(Optional.empty());
        when(passwordEncoder.encode("password123")).thenReturn("hash");

        service.bootstrap();

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).saveAndFlush(captor.capture());
        assertThat(captor.getValue().getFirstName()).isEqualTo("Admin");
        assertThat(captor.getValue().getLastName()).isEqualTo("Admin");
    }

    @Test
    void failsWhenConfiguredEmailBelongsToNonAdmin() {
        service = serviceWith("admin@example.com", "password123", "Ivan", "Petrov");
        User existing = new User();
        existing.setEmail("admin@example.com");
        when(userRepository.existsByAdminTrue()).thenReturn(false);
        when(userRepository.findByEmailIgnoreCase("admin@example.com"))
                .thenReturn(Optional.of(existing));

        assertThatThrownBy(service::bootstrap)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("не является администратором");

        verify(userRepository, never()).saveAndFlush(any());
    }

    @Test
    void failsWhenPasswordIsMissing() {
        service = serviceWith("admin@example.com", null, "Ivan", "Petrov");
        when(userRepository.existsByAdminTrue()).thenReturn(false);
        when(userRepository.findByEmailIgnoreCase("admin@example.com")).thenReturn(Optional.empty());

        assertThatThrownBy(service::bootstrap)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("BOOTSTRAP_ADMIN_PASSWORD");

        verify(userRepository, never()).saveAndFlush(any());
    }

    @Test
    void failsWhenPasswordIsTooShort() {
        service = serviceWith("admin@example.com", "short", "Ivan", "Petrov");
        when(userRepository.existsByAdminTrue()).thenReturn(false);
        when(userRepository.findByEmailIgnoreCase("admin@example.com")).thenReturn(Optional.empty());

        assertThatThrownBy(service::bootstrap)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("BOOTSTRAP_ADMIN_PASSWORD");
    }

    @Test
    void failsWhenPasswordIsPlaceholder() {
        service = serviceWith("admin@example.com", "change-me", "Ivan", "Petrov");
        when(userRepository.existsByAdminTrue()).thenReturn(false);
        when(userRepository.findByEmailIgnoreCase("admin@example.com")).thenReturn(Optional.empty());

        assertThatThrownBy(service::bootstrap)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("BOOTSTRAP_ADMIN_PASSWORD");

        verify(userRepository, never()).saveAndFlush(any());
    }

    @Test
    void concurrentBootstrapIsIdempotent() {
        service = serviceWith("admin@example.com", "password123", "Ivan", "Petrov");
        when(userRepository.existsByAdminTrue()).thenReturn(false, true);
        when(userRepository.findByEmailIgnoreCase("admin@example.com")).thenReturn(Optional.empty());
        when(passwordEncoder.encode("password123")).thenReturn("hash");
        doThrow(new DataIntegrityViolationException("duplicate email"))
                .when(userRepository).saveAndFlush(any());

        service.bootstrap();

        verify(userRepository, times(2)).existsByAdminTrue();
    }

    @Test
    void failsWhenEmailIsInvalid() {
        service = serviceWith("not-an-email", "password123", "Ivan", "Petrov");

        assertThatThrownBy(service::bootstrap)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("BOOTSTRAP_ADMIN_EMAIL");

        verifyNoInteractions(userRepository);
    }

    private AdminBootstrapService serviceWith(
            String email,
            String password,
            String firstName,
            String lastName
    ) {
        return new AdminBootstrapService(
                userRepository,
                passwordEncoder,
                new AdminBootstrapProperties(email, password, firstName, lastName)
        );
    }
}
