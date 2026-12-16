package com.ielts.backend.config;

import com.ielts.backend.security.JwtTokenService;
import com.ielts.backend.security.JwtUserAuthenticationConverter;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AccountStatusUserDetailsChecker;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationProvider;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.web.servlet.HandlerExceptionResolver;

@Configuration
public class SecurityConfig {

    /**
     * Security errors raised in the filter chain are handed to the MVC exception
     * resolver so they get the same JSON format as GlobalExceptionHandler.
     */
    private final HandlerExceptionResolver exceptionResolver;

    public SecurityConfig(@Qualifier("handlerExceptionResolver") HandlerExceptionResolver exceptionResolver) {
        this.exceptionResolver = exceptionResolver;
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /**
     * Account status (pending/locked) is checked only after the password matches,
     * so a wrong password never reveals whether an account exists or is locked.
     */
    @Bean
    public AuthenticationManager authenticationManager(UserDetailsService userDetailsService,
                                                       PasswordEncoder passwordEncoder) {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider(userDetailsService);
        provider.setPasswordEncoder(passwordEncoder);
        provider.setPreAuthenticationChecks(user -> { });
        provider.setPostAuthenticationChecks(new AccountStatusUserDetailsChecker());
        return new ProviderManager(provider);
    }

    @Bean
    public JwtDecoder jwtDecoder(JwtTokenService jwtTokenService) {
        return jwtTokenService.decoder();
    }

    /**
     * Requests are authenticated by a Bearer JWT (POST /api/auth/login). HTTP Basic is off by default and
     * only turned on for the integration tests (src/test/resources/config/application.yaml).
     */
    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http,
                                                   AuthenticationManager authenticationManager,
                                                   JwtDecoder jwtDecoder,
                                                   JwtUserAuthenticationConverter jwtConverter,
                                                   @Value("${app.security.http-basic.enabled:false}") boolean httpBasicEnabled)
            throws Exception {
        AuthenticationEntryPoint entryPoint =
                (request, response, ex) -> exceptionResolver.resolveException(request, response, null, ex);
        AccessDeniedHandler accessDeniedHandler =
                (request, response, ex) -> exceptionResolver.resolveException(request, response, null, ex);
        // The Bearer filter needs its own manager: the one set on http below only knows passwords,
        // so the JWT provider registered by oauth2ResourceServer would never be used
        JwtAuthenticationProvider jwtProvider = new JwtAuthenticationProvider(jwtDecoder);
        jwtProvider.setJwtAuthenticationConverter(jwtConverter);
        AuthenticationManager jwtAuthenticationManager = new ProviderManager(jwtProvider);

        http
                .authenticationManager(authenticationManager)
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        // UC01, UC02
                        .requestMatchers(HttpMethod.POST, "/api/auth/register", "/api/auth/login").permitAll()
                        .requestMatchers("/api/admin/**").hasRole("ADMIN")
                        .requestMatchers("/api/teacher/**").hasRole("TEACHER")
                        // UC07: only learners can join a course
                        .requestMatchers(HttpMethod.POST, "/api/courses/*/enroll").hasRole("STUDENT")
                        // Exercise authoring: only teachers and admins can create exercises
                        .requestMatchers(HttpMethod.POST, "/api/exercises").hasAnyRole("TEACHER", "ADMIN")
                        // Final test unlock/lock: only owning teacher or admin
                        .requestMatchers(HttpMethod.POST,
                                "/api/sections/*/final-test/unlock",
                                "/api/sections/*/final-test/lock").hasAnyRole("TEACHER", "ADMIN")
                        // Public catalogue & exercise preview. Answers are guarded at service level
                        // UC09, UC12: only learners submit exercises (also checked in submission services)
                        .requestMatchers(HttpMethod.POST,
                                "/api/exercises/*/submit",
                                "/api/exercises/*/submit/writing",
                                "/api/exercises/*/submit/speaking").hasRole("STUDENT")
                        // Flashcard review & personal decks: learners only
                        .requestMatchers(HttpMethod.POST, "/api/flashcards/cards/*/review").hasRole("STUDENT")
                        .requestMatchers("/api/flashcards/personal/**", "/api/flashcards/hub", "/api/flashcards/due")
                        .hasRole("STUDENT")
                        // "My practice" tab: learners only
                        .requestMatchers("/api/practice/**").hasRole("STUDENT")
                        // Chatbot: learners only
                        .requestMatchers("/api/chat/**").hasRole("STUDENT")
                        // Realtime speaking WebSocket ticket & learner conversations (NFR-10, F2, F3)
                        .requestMatchers(HttpMethod.POST, "/api/ws/ticket").hasRole("STUDENT")
                        .requestMatchers("/api/conversations/**").hasRole("STUDENT")
                        .requestMatchers(HttpMethod.GET, "/api/scenarios/**").authenticated()
                        // Handshake ticket is validated by WsTicketHandshakeInterceptor
                        .requestMatchers("/ws/conversation").permitAll()
                        // Must come before the public /api/courses/** rule below
                        .requestMatchers(HttpMethod.GET, "/api/courses/my").authenticated()
                        .requestMatchers(HttpMethod.GET, "/api/categories").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/courses/**", "/api/lessons/**").permitAll()
                        // Only the exercise list (without content) is public. The detail needs login: its content
                        // can hold a Listening transcript, and access depends on enrolment and final test grants
                        .requestMatchers(HttpMethod.GET, "/api/exercises").permitAll()
                        // In-app notifications: any signed-in role (scoped to own recipient_id)
                        .requestMatchers("/api/notifications/**").authenticated()
                        // API docs, health check, demo UI and static assets
                        .requestMatchers("/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**",
                                "/actuator/health", "/error", "/listening-demo.html", "/", "/index.html", "/static/**").permitAll()
                        .anyRequest().authenticated())
                .oauth2ResourceServer(oauth2 -> oauth2
                        .jwt(jwt -> jwt.authenticationManager(jwtAuthenticationManager))
                        .authenticationEntryPoint(entryPoint)
                        .accessDeniedHandler(accessDeniedHandler))
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint(entryPoint)
                        .accessDeniedHandler(accessDeniedHandler));
        if (httpBasicEnabled) {
            http.httpBasic(basic -> basic.authenticationEntryPoint(entryPoint));
        }
        return http.build();
    }
}
