package com.ielts.backend.security;

import com.ielts.backend.entity.Users;
import com.ielts.backend.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.authentication.AccountStatusUserDetailsChecker;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

/**
 * Turns a verified JWT into the same {@link UserDetails} principal as a password login, so controllers
 * keep using {@code @AuthenticationPrincipal UserDetails}. The account is read on every request:
 * a lock (FR-7.01), a role change or a password change (token version) applies at once,
 * without waiting for the token to expire.
 */
@Component
@RequiredArgsConstructor
public class JwtUserAuthenticationConverter implements Converter<Jwt, AbstractAuthenticationToken> {

    private final UserRepository userRepository;
    private final AccountStatusUserDetailsChecker statusChecker = new AccountStatusUserDetailsChecker();

    @Override
    public AbstractAuthenticationToken convert(Jwt jwt) {
        Users user = userRepository.findByUsername(DbUserDetailsService.normalize(jwt.getSubject()))
                .filter(u -> u.getPasswordHash() != null)
                .orElseThrow(() -> new BadCredentialsException("Invalid token"));

        Object version = jwt.getClaims().get(JwtTokenService.CLAIM_VERSION);
        if (!(version instanceof Number number) || number.intValue() != user.getTokenVersion()) {
            throw new BadCredentialsException("Token has been revoked");
        }

        UserDetails details = DbUserDetailsService.toUserDetails(user);
        // DisabledException -> ACCOUNT_PENDING, LockedException -> ACCOUNT_LOCKED (GlobalExceptionHandler)
        statusChecker.check(details);
        return UsernamePasswordAuthenticationToken.authenticated(details, null, details.getAuthorities());
    }
}
