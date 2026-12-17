package com.armshop.arm.service;

import com.armshop.arm.common.PageRequests;
import com.armshop.arm.common.PageResponse;
import com.armshop.arm.dto.ProfileUpdateRequest;
import com.armshop.arm.dto.RegisterRequest;
import com.armshop.arm.dto.UserResponse;
import com.armshop.arm.event.UserRegisteredEvent;
import com.armshop.arm.exception.BadRequestException;
import com.armshop.arm.exception.ConflictException;
import com.armshop.arm.exception.ResourceNotFoundException;
import com.armshop.arm.integration.currency.CurrencyService;
import com.armshop.arm.model.User;
import com.armshop.arm.repository.CartItemRepository;
import com.armshop.arm.repository.CartRepository;
import com.armshop.arm.repository.OrderRepository;
import com.armshop.arm.repository.ReviewRepository;
import com.armshop.arm.repository.UserRepository;
import com.armshop.arm.repository.WishlistItemRepository;
import com.armshop.arm.repository.WishlistRepository;
import com.armshop.arm.repository.spec.UserSpecifications;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;

@Service
public class UserService {

    private static final Logger log = LoggerFactory.getLogger(UserService.class);

    private static final Set<String> USER_SORT_FIELDS =
            Set.of("id", "fullName", "email", "role", "createdAt");

    private final UserRepository userRepository;
    private final OrderRepository orderRepository;
    private final CartRepository cartRepository;
    private final CartItemRepository cartItemRepository;
    private final WishlistRepository wishlistRepository;
    private final WishlistItemRepository wishlistItemRepository;
    private final ReviewRepository reviewRepository;
    private final PasswordEncoder passwordEncoder;
    private final CurrencyService currencyService;
    private final ApplicationEventPublisher eventPublisher;

    public UserService(
            UserRepository userRepository,
            OrderRepository orderRepository,
            CartRepository cartRepository,
            CartItemRepository cartItemRepository,
            WishlistRepository wishlistRepository,
            WishlistItemRepository wishlistItemRepository,
            ReviewRepository reviewRepository,
            PasswordEncoder passwordEncoder,
            CurrencyService currencyService,
            ApplicationEventPublisher eventPublisher) {
        this.userRepository = userRepository;
        this.orderRepository = orderRepository;
        this.cartRepository = cartRepository;
        this.cartItemRepository = cartItemRepository;
        this.wishlistRepository = wishlistRepository;
        this.wishlistItemRepository = wishlistItemRepository;
        this.reviewRepository = reviewRepository;
        this.passwordEncoder = passwordEncoder;
        this.currencyService = currencyService;
        this.eventPublisher = eventPublisher;
    }

    public UserResponse toResponse(User user) {
        return UserResponse.from(user, currencyService.baseCurrency());
    }

    @Transactional(readOnly = true)
    public List<UserResponse> getAllUsers() {
        return userRepository.findAll().stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public PageResponse<UserResponse> searchUsers(
            String keyword, User.Role role,
            int page, int size, String sortBy, String direction) {

        Pageable pageable = PageRequests.of(page, size, sortBy, direction, USER_SORT_FIELDS);

        return PageResponse.from(
                userRepository.findAll(
                        UserSpecifications.filter(PageRequests.normalizeKeyword(keyword), role),
                        pageable),
                this::toResponse);
    }

    public User findUser(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> ResourceNotFoundException.of("User", id));
    }

    @Transactional(readOnly = true)
    public UserResponse getUserById(Long id) {
        return toResponse(findUser(id));
    }

    @Transactional(readOnly = true)
    public UserResponse getByEmail(String email) {
        return userRepository.findByEmail(email)
                .map(this::toResponse)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    @Transactional
    public UserResponse registerUser(RegisterRequest request) {

        String email = request.email().trim();

        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new ConflictException("Email already exists");
        }

        User user = new User();
        user.setFullName(request.fullName().trim());
        user.setEmail(email);
        user.setPassword(passwordEncoder.encode(request.password()));
        user.setPhone(blankToNull(request.phone()));
        user.setRole(User.Role.CUSTOMER);
        user.setPreferredLanguage(
                request.preferredLanguage() != null ? request.preferredLanguage() : "en");
        user.setPreferredTheme(
                request.preferredTheme() != null ? request.preferredTheme() : "light");
        user.setPreferredCurrency(request.preferredCurrency() != null
                ? request.preferredCurrency().toUpperCase()
                : currencyService.baseCurrency());
        user.setEmailNotifications(true);

        User saved = userRepository.save(user);
        log.info("New customer registered with ID {}", saved.getId());

        eventPublisher.publishEvent(
                new UserRegisteredEvent(saved.getId(), saved.getEmail(), saved.getFullName()));

        return toResponse(saved);
    }

    @Transactional
    public UserResponse updateUser(Long id, ProfileUpdateRequest request, boolean actingAsAdmin) {

        User user = findUser(id);

        if (request.fullName() != null && !request.fullName().isBlank()) {
            user.setFullName(request.fullName().trim());
        }

        if (request.phone() != null) {
            user.setPhone(blankToNull(request.phone()));
        }

        if (request.password() != null && !request.password().isBlank()) {
            if (!actingAsAdmin) {
                if (request.currentPassword() == null
                        || !passwordEncoder.matches(request.currentPassword(), user.getPassword())) {
                    throw new BadRequestException("Current password is incorrect");
                }
            }
            user.setPassword(passwordEncoder.encode(request.password()));
        }

        if (request.preferredLanguage() != null) {
            user.setPreferredLanguage(request.preferredLanguage());
        }

        if (request.preferredTheme() != null) {
            user.setPreferredTheme(request.preferredTheme());
        }

        if (request.preferredCurrency() != null) {
            user.setPreferredCurrency(request.preferredCurrency().toUpperCase());
        }

        if (request.emailNotifications() != null) {
            user.setEmailNotifications(request.emailNotifications());
        }

        return toResponse(userRepository.save(user));
    }

    @Transactional
    public UserResponse updateUserRole(Long id, User.Role role, String actingEmail) {

        if (role == null) {
            throw new BadRequestException("User role is required");
        }

        User user = findUser(id);

        if (user.getEmail().equalsIgnoreCase(actingEmail)) {
            throw new BadRequestException("You cannot change your own role");
        }

        if (user.getRole() == User.Role.ADMIN
                && role != User.Role.ADMIN
                && userRepository.countByRole(User.Role.ADMIN) <= 1) {
            throw new ConflictException("The last administrator cannot be demoted");
        }

        User.Role previous = user.getRole();
        user.setRole(role);
        User saved = userRepository.save(user);

        log.info("Role of user {} changed from {} to {} by {}", id, previous, role, actingEmail);
        return toResponse(saved);
    }

    @Transactional
    public void deleteUser(Long id, String actingEmail) {

        User user = findUser(id);

        if (user.getEmail().equalsIgnoreCase(actingEmail)) {
            throw new BadRequestException("You cannot delete your own account");
        }

        if (user.getRole() == User.Role.ADMIN && userRepository.countByRole(User.Role.ADMIN) <= 1) {
            throw new ConflictException("The last administrator cannot be deleted");
        }

        if (orderRepository.existsByUserId(id)) {
            throw new ConflictException(
                    "This user has orders and cannot be deleted; change their role instead");
        }

        cartRepository.findByUserId(id).ifPresent(cart -> {
            cartItemRepository.deleteByCartId(cart.getId());
            cartRepository.delete(cart);
        });

        wishlistRepository.findByUserId(id).ifPresent(wishlist -> {
            wishlistItemRepository.deleteByWishlistId(wishlist.getId());
            wishlistRepository.delete(wishlist);
        });

        reviewRepository.deleteAll(reviewRepository.findByUserId(id));
        userRepository.delete(user);

        log.info("User {} deleted by {}", id, actingEmail);
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
