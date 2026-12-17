package com.armshop.arm.controller;

import com.armshop.arm.common.MessageResponse;
import com.armshop.arm.common.PageResponse;
import com.armshop.arm.dto.LoginRequest;
import com.armshop.arm.dto.ProfileUpdateRequest;
import com.armshop.arm.dto.RegisterRequest;
import com.armshop.arm.dto.RoleUpdateRequest;
import com.armshop.arm.dto.UserResponse;
import com.armshop.arm.exception.ResourceNotFoundException;
import com.armshop.arm.model.User;
import com.armshop.arm.security.CurrentUserService;
import com.armshop.arm.service.UserService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/users")
public class UserController {

    private final UserService userService;
    private final AuthenticationManager authenticationManager;
    private final CurrentUserService currentUserService;

    private final HttpSessionSecurityContextRepository securityContextRepository =
            new HttpSessionSecurityContextRepository();

    public UserController(
            UserService userService,
            AuthenticationManager authenticationManager,
            CurrentUserService currentUserService) {
        this.userService = userService;
        this.authenticationManager = authenticationManager;
        this.currentUserService = currentUserService;
    }

    @PostMapping("/register")
    public ResponseEntity<UserResponse> registerUser(@Valid @RequestBody RegisterRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(userService.registerUser(request));
    }

    @PostMapping("/login")
    public UserResponse loginUser(
            @Valid @RequestBody LoginRequest request,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse) {

        Authentication authentication = authenticationManager.authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated(
                        request.getEmail().trim(),
                        request.getPassword()));

        HttpSession existing = httpRequest.getSession(false);
        if (existing != null) {
            httpRequest.changeSessionId();
        }

        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);
        securityContextRepository.saveContext(context, httpRequest, httpResponse);

        return userService.getByEmail(authentication.getName());
    }

    @PostMapping("/logout")
    public MessageResponse logout(HttpServletRequest request) {
        SecurityContextHolder.clearContext();

        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }

        return new MessageResponse("Logged out successfully");
    }

    @GetMapping("/me")
    public UserResponse currentUser() {
        String email = currentUserService.currentEmail()
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        return userService.getByEmail(email);
    }

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public List<UserResponse> getAllUsers() {
        return userService.getAllUsers();
    }

    @GetMapping("/page")
    @PreAuthorize("hasRole('ADMIN')")
    public PageResponse<UserResponse> searchUsers(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) User.Role role,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "DESC") String direction) {
        return userService.searchUsers(keyword, role, page, size, sortBy, direction);
    }

    @GetMapping("/{id}")
    @PreAuthorize("@userSecurity.isOwner(#id, authentication)")
    public UserResponse getUserById(@PathVariable Long id) {
        return userService.getUserById(id);
    }

    @PutMapping("/{id}")
    @PreAuthorize("@userSecurity.isOwner(#id, authentication)")
    public UserResponse updateUser(
            @PathVariable Long id,
            @Valid @RequestBody ProfileUpdateRequest request) {
        return userService.updateUser(id, request, currentUserService.isAdmin());
    }

    @PatchMapping("/{id}/role")
    @PreAuthorize("hasRole('ADMIN')")
    public UserResponse updateUserRole(
            @PathVariable Long id,
            @Valid @RequestBody RoleUpdateRequest request) {
        return userService.updateUserRole(
                id, request.getRole(), currentUserService.currentEmail().orElse(""));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public MessageResponse deleteUser(@PathVariable Long id) {
        userService.deleteUser(id, currentUserService.currentEmail().orElse(""));
        return new MessageResponse("User deleted successfully");
    }
}
