package com.armshop.arm.middleware;

import com.armshop.arm.exception.JsonErrorWriter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

public class LoginRateLimitFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(LoginRateLimitFilter.class);
    private static final String LOGIN_PATH = "/api/users/login";

    private final LoginRateLimiter limiter;

    public LoginRateLimitFilter(LoginRateLimiter limiter) {
        this.limiter = limiter;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !("POST".equalsIgnoreCase(request.getMethod())
                && LOGIN_PATH.equals(request.getRequestURI()));
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {

        String clientIp = request.getRemoteAddr();

        if (!limiter.tryAcquire(clientIp)) {
            log.warn("Login rate limit exceeded for {}", clientIp);
            response.setHeader("Retry-After", String.valueOf(limiter.retryAfterSeconds(clientIp)));
            JsonErrorWriter.write(response, HttpStatus.TOO_MANY_REQUESTS,
                    "Too many login attempts. Please try again later.",
                    request.getRequestURI());
            return;
        }

        filterChain.doFilter(request, response);
    }
}
