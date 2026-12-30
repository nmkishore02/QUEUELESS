package com.queueless.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

import com.queueless.security.JwtAuthenticationFilter;
import com.queueless.security.JwtService;
import com.queueless.security.SecurityErrorWriter;

/**
 * Who may call what.
 *   public          : health, register, login
 *   ADMIN only      : /api/admin/**
 *   CUSTOMER only   : /api/tokens/**
 *   any logged-in   : everything else
 */
@Configuration
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http, JwtService jwtService,
            SecurityErrorWriter errorWriter) throws Exception {
        http
                // CSRF protection targets cookie-based sessions. This API is
                // stateless (token in a header), so it does not apply.
                .csrf(AbstractHttpConfigurer::disable)
                // Use the CorsConfigurationSource bean from CorsConfig.
                .cors(Customizer.withDefaults())
                // No HTTP session: every request must prove itself with its token.
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/api/health").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/auth/register", "/api/auth/login").permitAll()
                        .requestMatchers("/api/admin/**").hasRole("ADMIN")
                        .requestMatchers("/api/tokens/**").hasRole("CUSTOMER")
                        .anyRequest().authenticated())
                .exceptionHandling(handling -> handling
                        .authenticationEntryPoint(errorWriter)
                        .accessDeniedHandler(errorWriter))
                // Our JWT filter runs before Spring's own login filter.
                .addFilterBefore(new JwtAuthenticationFilter(jwtService), UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }

    /**
     * BCrypt is a deliberately slow, salted, one-way hash. The salt is stored
     * inside the hash, so two users with the same password get different
     * hashes, and the original password can never be read back.
     */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
