package com.armshop.arm.controller;

import com.armshop.arm.common.MessageResponse;
import com.armshop.arm.common.PageResponse;
import com.armshop.arm.dto.RatingSummaryResponse;
import com.armshop.arm.dto.ReviewResponse;
import com.armshop.arm.security.CurrentUserService;
import com.armshop.arm.service.ReviewService;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/reviews")
public class ReviewController {

    private final ReviewService reviewService;
    private final CurrentUserService currentUserService;

    public ReviewController(ReviewService reviewService, CurrentUserService currentUserService) {
        this.reviewService = reviewService;
        this.currentUserService = currentUserService;
    }

    @PostMapping
    @PreAuthorize("@userSecurity.isOwner(#userId, authentication)")
    public ResponseEntity<ReviewResponse> addReview(
            @RequestParam Long userId,
            @RequestParam Long productId,
            @RequestParam Integer rating,
            @RequestParam(required = false) String comment) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(reviewService.addReview(userId, productId, rating, comment));
    }

    @GetMapping("/product/{productId}")
    public List<ReviewResponse> getReviewsByProduct(@PathVariable Long productId) {
        return reviewService.getReviewsByProduct(productId);
    }

    @GetMapping("/product/{productId}/page")
    public PageResponse<ReviewResponse> getReviewsPage(
            @PathVariable Long productId,
            @RequestParam(required = false) Integer minRating,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "DESC") String direction) {
        return reviewService.getReviewsPage(productId, minRating, page, size, sortBy, direction);
    }

    @GetMapping("/product/{productId}/summary")
    public RatingSummaryResponse getRatingSummary(@PathVariable Long productId) {
        return reviewService.getRatingSummary(productId);
    }

    @GetMapping("/{reviewId}")
    public ReviewResponse getReviewById(@PathVariable Long reviewId) {
        return reviewService.getReviewById(reviewId);
    }

    @PutMapping("/{reviewId}")
    @PreAuthorize("@userSecurity.isOwner(#userId, authentication)")
    public ReviewResponse updateReview(
            @PathVariable Long reviewId,
            @RequestParam Long userId,
            @RequestParam Integer rating,
            @RequestParam(required = false) String comment) {
        return reviewService.updateReview(reviewId, userId, rating, comment);
    }

    @DeleteMapping("/{reviewId}")
    @PreAuthorize("@userSecurity.isStaffOrAdmin(authentication) or @userSecurity.isOwner(#userId, authentication)")
    public MessageResponse deleteReview(
            @PathVariable Long reviewId,
            @RequestParam(required = false) Long userId) {
        reviewService.deleteReview(reviewId, userId, currentUserService.isStaffOrAdmin());
        return new MessageResponse("Review deleted successfully");
    }
}
