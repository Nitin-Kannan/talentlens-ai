package com.talentlens.backend.auth;

import com.talentlens.backend.user.Role;
import com.talentlens.backend.user.User;
import com.talentlens.backend.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.Jwt;

import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.AdditionalAnswers.returnsFirstArg;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    private static final String EMAIL = "nitin@test.com";
    private static final String PASSWORD = "password123";

    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder(4);

    @Mock
    private UserRepository userRepository;
    @Mock
    private TokenService tokenService;

    private AuthService authService;

    @BeforeEach
    void setUp() {
        authService = new AuthService(userRepository, passwordEncoder, tokenService);
    }

    @Test
    void registerStoresAHashAndNeverThePassword() {
        when(userRepository.saveAndFlush(any(User.class))).then(returnsFirstArg());
        when(tokenService.issue(any(User.class))).thenReturn(token());

        AuthResponse response = authService.register(new RegisterRequest(EMAIL, PASSWORD, "Nitin Kannan"));

        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(userRepository).saveAndFlush(saved.capture());
        assertThat(saved.getValue().getPasswordHash()).isNotEqualTo(PASSWORD);
        assertThat(passwordEncoder.matches(PASSWORD, saved.getValue().getPasswordHash())).isTrue();
        assertThat(response.token()).isEqualTo("test-token");
    }

    @Test
    void registerSavesTheEmailInLowerCase() {
        when(userRepository.saveAndFlush(any(User.class))).then(returnsFirstArg());
        when(tokenService.issue(any(User.class))).thenReturn(token());

        AuthResponse response = authService.register(new RegisterRequest("Nitin@Test.com", PASSWORD, "Nitin Kannan"));

        assertThat(response.user().email()).isEqualTo(EMAIL);
    }

    @Test
    void registerRejectsAnEmailThatAlreadyExists() {
        when(userRepository.existsByEmail(EMAIL)).thenReturn(true);

        assertThatThrownBy(() -> authService.register(new RegisterRequest(EMAIL, PASSWORD, "Nitin Kannan")))
                .isInstanceOf(EmailAlreadyRegisteredException.class);
        verify(userRepository, never()).saveAndFlush(any(User.class));
    }

    @Test
    void registerHandlesTwoSignUpsAtTheSameMoment() {
        when(userRepository.saveAndFlush(any(User.class))).thenThrow(new DataIntegrityViolationException("duplicate"));

        assertThatThrownBy(() -> authService.register(new RegisterRequest(EMAIL, PASSWORD, "Nitin Kannan")))
                .isInstanceOf(EmailAlreadyRegisteredException.class);
    }

    @Test
    void loginReturnsATokenForTheRightPassword() {
        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(existingUser()));
        when(tokenService.issue(any(User.class))).thenReturn(token());

        AuthResponse response = authService.login(new LoginRequest(EMAIL, PASSWORD));

        assertThat(response.token()).isEqualTo("test-token");
    }

    @Test
    void wrongPasswordAndUnknownEmailGiveTheSameMessage() {
        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(existingUser()));
        when(userRepository.findByEmail("nobody@test.com")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.login(new LoginRequest(EMAIL, "wrong-password")))
                .isInstanceOf(InvalidCredentialsException.class)
                .hasMessage("Email or password is incorrect");
        assertThatThrownBy(() -> authService.login(new LoginRequest("nobody@test.com", PASSWORD)))
                .isInstanceOf(InvalidCredentialsException.class)
                .hasMessage("Email or password is incorrect");
    }

    private User existingUser() {
        return new User(EMAIL, passwordEncoder.encode(PASSWORD), "Nitin Kannan", Role.RECRUITER);
    }

    private Jwt token() {
        Instant now = Instant.now();
        return Jwt.withTokenValue("test-token")
                .header("alg", "HS256")
                .subject("1")
                .issuedAt(now)
                .expiresAt(now.plusSeconds(3600))
                .build();
    }
}
