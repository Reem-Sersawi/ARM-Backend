
package com.armshop.arm.controller;

import com.armshop.arm.model.Review;
import com.armshop.arm.service.ReviewService;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/reviews")
public class ReviewController {

    private final ReviewService reviewService;

    public ReviewController(ReviewService reviewService) {
        this.reviewService = reviewService;
    }

    // Add a review only for the authenticated user
    @PostMapping
    @PreAuthorize("@userSecurity.isOwner(#userId, authentication)")
    public Review addReview(
            @RequestParam Long userId,
            @RequestParam Long productId,
            @RequestParam Integer rating,
            @RequestParam(required = false) String comment) {

        return reviewService.addReview(
                userId, productId, rating, comment);
    }

    // Get reviews by product
    @GetMapping("/product/{productId}")
    public List<Review> getReviewsByProduct(
            @PathVariable Long productId) {

        return reviewService.getReviewsByProduct(productId);
    }

    // Get review by ID
    @GetMapping("/{reviewId}")
    public Review getReviewById(@PathVariable Long reviewId) {
        return reviewService.getReviewById(reviewId);
    }

    // Update a review only if it belongs to the authenticated user
    @PutMapping("/{reviewId}")
    @PreAuthorize("@userSecurity.isOwner(#userId, authentication)")
    public Review updateReview(
            @PathVariable Long reviewId,
            @RequestParam Long userId,
            @RequestParam Integer rating,
            @RequestParam(required = false) String comment) {

        return reviewService.updateReview(
                reviewId, userId, rating, comment);
    }

    // Delete a review only if it belongs to the authenticated user
    @DeleteMapping("/{reviewId}")
    @PreAuthorize("@userSecurity.isOwner(#userId, authentication)")
    public String deleteReview(
            @PathVariable Long reviewId,
            @RequestParam Long userId) {

        reviewService.deleteReview(reviewId, userId);

        return "Review deleted successfully";
    }
}
