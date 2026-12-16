
package com.armshop.arm.service;

import com.armshop.arm.model.Review;
import com.armshop.arm.model.User;
import com.armshop.arm.model.Product;

import com.armshop.arm.repository.ReviewRepository;
import com.armshop.arm.repository.UserRepository;
import com.armshop.arm.repository.ProductRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class ReviewService {

    private final ReviewRepository reviewRepository;
    private final UserRepository userRepository;
    private final ProductRepository productRepository;

    public ReviewService(
            ReviewRepository reviewRepository,
            UserRepository userRepository,
            ProductRepository productRepository) {

        this.reviewRepository = reviewRepository;
        this.userRepository = userRepository;
        this.productRepository = productRepository;
    }

    // Add a new review
    @Transactional
    public Review addReview(
            Long userId,
            Long productId,
            Integer rating,
            String comment) {

        if (rating == null || rating < 1 || rating > 5) {
            throw new RuntimeException("Rating must be between 1 and 5");
        }

        User user = userRepository.findById(userId)
                .orElseThrow(() ->
                        new RuntimeException("User not found"));

        Product product = productRepository.findById(productId)
                .orElseThrow(() ->
                        new RuntimeException("Product not found"));

        if (reviewRepository.existsByUserIdAndProductId(userId, productId)) {
            throw new RuntimeException(
                    "You have already reviewed this product");
        }

        Review review = new Review();
        review.setUser(user);
        review.setProduct(product);
        review.setRating(rating);
        review.setComment(comment);

        return reviewRepository.save(review);
    }

    // Get all reviews for a product
    public List<Review> getReviewsByProduct(Long productId) {

        if (!productRepository.existsById(productId)) {
            throw new RuntimeException("Product not found");
        }

        return reviewRepository.findByProductId(productId);
    }

    // Get review by ID
    public Review getReviewById(Long reviewId) {
        return reviewRepository.findById(reviewId)
                .orElseThrow(() ->
                        new RuntimeException("Review not found"));
    }

    // Update an existing review
    @Transactional
    public Review updateReview(
            Long reviewId,
            Long userId,
            Integer rating,
            String comment) {

        Review review = getReviewById(reviewId);

        if (!review.getUser().getId().equals(userId)) {
            throw new RuntimeException(
                    "You are not allowed to update this review");
        }

        if (rating == null || rating < 1 || rating > 5) {
            throw new RuntimeException("Rating must be between 1 and 5");
        }

        review.setRating(rating);
        review.setComment(comment);

        return reviewRepository.save(review);
    }

    // Delete a review
    @Transactional
    public void deleteReview(Long reviewId, Long userId) {

        Review review = getReviewById(reviewId);

        if (!review.getUser().getId().equals(userId)) {
            throw new RuntimeException(
                    "You are not allowed to delete this review");
        }

        reviewRepository.delete(review);
    }
}
