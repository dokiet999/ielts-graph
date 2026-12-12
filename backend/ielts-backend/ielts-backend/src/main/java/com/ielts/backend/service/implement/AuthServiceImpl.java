package com.ielts.backend.service.implement;

import com.ielts.backend.dto.request.ChangePasswordRequest;
import com.ielts.backend.dto.request.LoginRequest;
import com.ielts.backend.dto.request.RegisterRequest;
import com.ielts.backend.dto.response.AuthResponse;
import com.ielts.backend.entity.Users;
import com.ielts.backend.enums.Role;
import com.ielts.backend.enums.UserStatus;
import com.ielts.backend.exception.customException.BadRequestException;
import com.ielts.backend.exception.customException.ConflictException;
import com.ielts.backend.exception.customException.UnauthorizedException;
import com.ielts.backend.mapper.UserMapper;
import com.ielts.backend.notification.event.TeacherRegisteredEvent;
import com.ielts.backend.repository.UserRepository;
import com.ielts.backend.security.DbUserDetailsService;
import com.ielts.backend.security.JwtTokenService;
import com.ielts.backend.security.LoginAttemptLimiter;
import com.ielts.backend.security.PasswordPolicy;
import com.ielts.backend.security.UserConflicts;
import com.ielts.backend.service.AuthService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.authentication.AccountStatusException;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;

@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    private static final String TOKEN_TYPE = "Bearer";
    /** BCrypt cannot check a longer password: such input is simply a wrong password. */
    private static final int BCRYPT_MAX_BYTES = 72;

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtTokenService jwtTokenService;
    private final LoginAttemptLimiter loginAttemptLimiter;
    private final UserMapper userMapper;
    private final ApplicationEventPublisher eventPublisher;

    @Override
    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String username = DbUserDetailsService.normalize(request.getUsername());
        PasswordPolicy.checkUsername(username);
        // Admin accounts are created by the team, never through registration (SRS 2.4, note 1)
        if (request.getRole() != Role.STUDENT && request.getRole() != Role.TEACHER) {
            throw new BadRequestException("INVALID_ROLE", "Only STUDENT or TEACHER can register");
        }
        PasswordPolicy.checkPassword(request.getPassword());
        String email = DbUserDetailsService.normalizeEmail(request.getEmail());

        if (userRepository.existsByUsername(username)) {
            throw new ConflictException("USERNAME_TAKEN", "Username already exists");
        }
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new ConflictException("EMAIL_TAKEN", "Email already exists");
        }

        // FR-1.02: a teacher can only log in once an admin approves the account
        boolean teacher = request.getRole() == Role.TEACHER;
        Users user = Users.builder()
                .username(username)
                .email(email)
                .passwordHash(passwordEncoder.encode(request.getPassword()))
                .fullName(request.getFullName().trim())
                .role(request.getRole())
                .status(teacher ? UserStatus.PENDING : UserStatus.ACTIVE)
                .isActive(!teacher)
                .emailVerified(false)
                .build();
        try {
            user = userRepository.saveAndFlush(user);
        } catch (DataIntegrityViolationException ex) {
            // Two registrations with the same username or email at the same time
            throw UserConflicts.from(ex);
        }

        if (teacher) {
            eventPublisher.publishEvent(new TeacherRegisteredEvent(
                    user.getId(),
                    user.getFullName(),
                    user.getUsername(),
                    user.getEmail()));
            return AuthResponse.builder().user(userMapper.toResponse(user)).build();
        }
        return tokenResponse(user);
    }

    @Override
    public AuthResponse login(LoginRequest request, String clientIp) {
        String username = DbUserDetailsService.normalize(request.getUsername());
        String attemptKey = clientIp + "|" + username;
        // Counted from the start, so parallel guesses cannot all slip in before the first failure is recorded
        loginAttemptLimiter.acquire(attemptKey);

        try {
            if (tooLongForBcrypt(request.getPassword())) {
                throw new BadCredentialsException("Bad credentials");
            }
            // Password first, then account status: a PENDING or LOCKED account is only reported
            // to someone who knows its password (see SecurityConfig.authenticationManager)
            authenticationManager.authenticate(
                    UsernamePasswordAuthenticationToken.unauthenticated(username, request.getPassword()));
        } catch (BadCredentialsException ex) {
            loginAttemptLimiter.recordFailure(attemptKey);
            throw new UnauthorizedException("Invalid username or password");
        } catch (AccountStatusException ex) {
            // Right password on a PENDING or LOCKED account: not a guess
            loginAttemptLimiter.reset(attemptKey);
            throw ex;
        } catch (RuntimeException ex) {
            loginAttemptLimiter.release(attemptKey);
            throw ex;
        }
        loginAttemptLimiter.reset(attemptKey);

        Users user = userRepository.findByUsername(username)
                .orElseThrow(() -> new UnauthorizedException("Invalid username or password"));
        return tokenResponse(user);
    }

    @Override
    @Transactional
    public AuthResponse changePassword(String username, ChangePasswordRequest request) {
        Users user = userRepository.findByUsername(DbUserDetailsService.normalize(username))
                .orElseThrow(() -> new UnauthorizedException("Unknown user"));

        // 400, not 401: the session itself is valid, and a 401 makes the app log out
        if (tooLongForBcrypt(request.getCurrentPassword())
                || !passwordEncoder.matches(request.getCurrentPassword(), user.getPasswordHash())) {
            throw new BadRequestException("WRONG_CURRENT_PASSWORD", "Current password is incorrect");
        }
        PasswordPolicy.checkPassword(request.getNewPassword());
        if (passwordEncoder.matches(request.getNewPassword(), user.getPasswordHash())) {
            throw new BadRequestException("SAME_PASSWORD", "New password must differ from the current one");
        }

        user.setPasswordHash(passwordEncoder.encode(request.getNewPassword()));
        // Every token issued before (other devices included) stops working
        user.setTokenVersion(user.getTokenVersion() + 1);
        return tokenResponse(userRepository.saveAndFlush(user));
    }

    private AuthResponse tokenResponse(Users user) {
        JwtTokenService.IssuedToken token = jwtTokenService.issue(user);
        return AuthResponse.builder()
                .accessToken(token.value())
                .tokenType(TOKEN_TYPE)
                .expiresIn(token.expiresInSeconds())
                .user(userMapper.toResponse(user))
                .build();
    }

    private static boolean tooLongForBcrypt(String password) {
        return password != null && password.getBytes(StandardCharsets.UTF_8).length > BCRYPT_MAX_BYTES;
    }
}
