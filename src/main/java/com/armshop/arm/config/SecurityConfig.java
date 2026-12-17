package com.armshop.arm.config;

import com.armshop.arm.middleware.AccountSyncFilter;
import com.armshop.arm.middleware.LoginRateLimitFilter;
import com.armshop.arm.middleware.LoginRateLimiter;
import com.armshop.arm.middleware.RequestLoggingFilter;
import com.armshop.arm.repository.UserRepository;
import com.armshop.arm.security.JsonAccessDeniedHandler;
import com.armshop.arm.security.JsonAuthenticationEntryPoint;
import com.armshop.arm.service.AppUserDetailsService;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.session.DisableEncodeUrlFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.time.Clock;
import java.util.Arrays;
import java.util.List;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    private static final String[] PUBLIC_DOCS = {
            "/swagger-ui.html",
            "/swagger-ui/**",
            "/v3/api-docs/**"
    };

    private final AppUserDetailsService userDetailsService;
    private final PasswordEncoder passwordEncoder;
    private final UserRepository userRepository;
    private final String allowedOrigins;
    private final int loginMaxAttempts;
    private final long loginWindowSeconds;

    public SecurityConfig(
            AppUserDetailsService userDetailsService,
            PasswordEncoder passwordEncoder,
            UserRepository userRepository,
            @Value("${app.cors.allowed-origins:http://localhost:3000,http://localhost:5173,http://localhost:4200}")
            String allowedOrigins,
            @Value("${app.security.login-rate-limit.max-attempts:10}") int loginMaxAttempts,
            @Value("${app.security.login-rate-limit.window-seconds:60}") long loginWindowSeconds) {
        this.userDetailsService = userDetailsService;
        this.passwordEncoder = passwordEncoder;
        this.userRepository = userRepository;
        this.allowedOrigins = allowedOrigins;
        this.loginMaxAttempts = loginMaxAttempts;
        this.loginWindowSeconds = loginWindowSeconds;
    }

    @Bean
    public DaoAuthenticationProvider authenticationProvider() {
        DaoAuthenticationProvider provider =
                new DaoAuthenticationProvider(userDetailsService);
        provider.setPasswordEncoder(passwordEncoder);
        return provider;
    }

    @Bean
    public AuthenticationManager authenticationManager(
            AuthenticationConfiguration configuration) throws Exception {
        return configuration.getAuthenticationManager();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();

        List<String> origins = Arrays.stream(allowedOrigins.split(","))
                .map(String::trim)
                .filter(origin -> !origin.isBlank())
                .filter(origin -> !"*".equals(origin))
                .toList();

        configuration.setAllowedOrigins(origins);
        configuration.setAllowedMethods(List.of(
                "GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        configuration.setAllowedHeaders(List.of(
                "Authorization", "Content-Type", "Accept", "Origin",
                "X-Requested-With", RequestLoggingFilter.HEADER));
        configuration.setExposedHeaders(List.of(RequestLoggingFilter.HEADER, "Retry-After"));
        configuration.setAllowCredentials(true);
        configuration.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {

        RequestLoggingFilter requestLoggingFilter = new RequestLoggingFilter();
        LoginRateLimitFilter loginRateLimitFilter = new LoginRateLimitFilter(
                new LoginRateLimiter(loginMaxAttempts, loginWindowSeconds, Clock.systemUTC()));
        AccountSyncFilter accountSyncFilter = new AccountSyncFilter(userRepository);

        http
            .cors(Customizer.withDefaults())
            .csrf(csrf -> csrf.disable())
            .authenticationProvider(authenticationProvider())
            .formLogin(form -> form.disable())
            .httpBasic(basic -> basic.disable())
            .sessionManagement(session -> session
                .sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED))
            .exceptionHandling(exceptions -> exceptions
                .authenticationEntryPoint(new JsonAuthenticationEntryPoint())
                .accessDeniedHandler(new JsonAccessDeniedHandler()))
            .addFilterBefore(requestLoggingFilter, DisableEncodeUrlFilter.class)
            .addFilterBefore(loginRateLimitFilter, UsernamePasswordAuthenticationFilter.class)
            .addFilterBefore(accountSyncFilter, AuthorizationFilter.class)
            .authorizeHttpRequests(auth -> auth

                .requestMatchers(PUBLIC_DOCS).permitAll()
                .requestMatchers("/error").permitAll()
                .requestMatchers("/actuator/health", "/actuator/health/**").permitAll()

                .requestMatchers(HttpMethod.POST,
                    "/api/users/register",
                    "/api/users/login",
                    "/api/users/logout").permitAll()

                .requestMatchers("/api/users/**").authenticated()

                .requestMatchers(HttpMethod.GET,
                    "/api/products", "/api/products/**",
                    "/api/categories", "/api/categories/**",
                    "/api/reviews/product/**", "/api/reviews/*",
                    "/api/currency/**").permitAll()

                .requestMatchers(HttpMethod.POST,
                    "/api/products/**", "/api/categories/**").hasAnyRole("ADMIN", "STAFF")
                .requestMatchers(HttpMethod.PUT,
                    "/api/products/**", "/api/categories/**").hasAnyRole("ADMIN", "STAFF")
                .requestMatchers(HttpMethod.PATCH,
                    "/api/products/**", "/api/categories/**").hasAnyRole("ADMIN", "STAFF")
                .requestMatchers(HttpMethod.DELETE,
                    "/api/products/**", "/api/categories/**").hasAnyRole("ADMIN", "STAFF")

                .requestMatchers("/api/coupons/**").hasAnyRole("ADMIN", "STAFF")
                .requestMatchers("/api/dashboard/admin").hasAnyRole("ADMIN", "STAFF")

                .anyRequest().authenticated()
            );

        return http.build();
    }
}
