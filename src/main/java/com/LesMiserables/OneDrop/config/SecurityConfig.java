package com.LesMiserables.OneDrop.config;

import com.LesMiserables.OneDrop.security.JwtAuthFilter;
import com.LesMiserables.OneDrop.security.JwtService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    // The frontend is served by this app, so no CORS configuration is needed.
    @Bean
    SecurityFilterChain security(HttpSecurity http, JwtService jwtService) throws Exception {
        return http
                .csrf(csrf -> csrf.disable()) // no cookies: the token travels in a header
                .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/", "/*.html", "/assets/**", "/favicon.ico", "/error").permitAll()
                        .requestMatchers("/actuator/health", "/api/auth/**").permitAll()
                        .requestMatchers("/api/admin/**").hasRole("ADMIN")
                        .requestMatchers("/api/staff/**").hasRole("STAFF")
                        .requestMatchers("/api/organizations", "/api/notifications", "/api/notifications/**")
                                .authenticated()
                        .requestMatchers("/api/users/me", "/api/matches", "/api/health-profile",
                                "/api/health-profile/**").hasAnyRole("DONOR", "RECIPIENT")
                        .requestMatchers("/api/donors", "/api/matches/request/*").hasRole("RECIPIENT")
                        .requestMatchers("/api/recipients").hasRole("DONOR")
                        .requestMatchers("/api/requests/available", "/api/requests/donor/**",
                                "/api/requests/*/accept", "/api/requests/*/reject").hasRole("DONOR")
                        .requestMatchers("/api/requests", "/api/requests/**").hasRole("RECIPIENT")
                        .anyRequest().denyAll())
                .exceptionHandling(e -> e.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
                .httpBasic(httpBasic -> httpBasic.disable())
                .formLogin(form -> form.disable())
                .addFilterBefore(new JwtAuthFilter(jwtService), UsernamePasswordAuthenticationFilter.class)
                .build();
    }
}
