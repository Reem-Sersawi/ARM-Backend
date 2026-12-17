package com.armshop.arm.middleware;

import com.armshop.arm.exception.JsonErrorWriter;
import com.armshop.arm.model.User;
import com.armshop.arm.repository.UserRepository;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;
import java.util.Optional;

public class AccountSyncFilter extends OncePerRequestFilter {

    private final UserRepository userRepository;
    private final HttpSessionSecurityContextRepository contextRepository =
            new HttpSessionSecurityContextRepository();

    public AccountSyncFilter(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {

        Authentication auth = SecurityContextHolder.getContext().getAuthentication();

        if (auth == null
                || !auth.isAuthenticated()
                || auth instanceof AnonymousAuthenticationToken) {
            filterChain.doFilter(request, response);
            return;
        }

        Optional<User> user = userRepository.findByEmail(auth.getName());

        if (user.isEmpty()) {
            SecurityContextHolder.clearContext();
            HttpSession session = request.getSession(false);
            if (session != null) {
                session.invalidate();
            }
            JsonErrorWriter.write(response, HttpStatus.UNAUTHORIZED,
                    "Your account is no longer available. Please sign in again.",
                    request.getRequestURI());
            return;
        }

        String expectedAuthority = "ROLE_" + user.get().getRole().name();
        boolean roleMatches = auth.getAuthorities().size() == 1
                && auth.getAuthorities().stream()
                        .map(GrantedAuthority::getAuthority)
                        .anyMatch(expectedAuthority::equals);

        if (!roleMatches) {
            UsernamePasswordAuthenticationToken refreshed =
                    UsernamePasswordAuthenticationToken.authenticated(
                            auth.getPrincipal(),
                            null,
                            List.of(new SimpleGrantedAuthority(expectedAuthority)));

            SecurityContext context = SecurityContextHolder.createEmptyContext();
            context.setAuthentication(refreshed);
            SecurityContextHolder.setContext(context);

            if (request.getSession(false) != null) {
                contextRepository.saveContext(context, request, response);
            }
        }

        filterChain.doFilter(request, response);
    }
}
