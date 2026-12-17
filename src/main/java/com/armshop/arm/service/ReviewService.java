package com.armshop.arm.service;

import com.armshop.arm.common.PageRequests;
import com.armshop.arm.common.PageResponse;
import com.armshop.arm.dto.RatingSummaryResponse;
import com.armshop.arm.dto.ReviewResponse;
import com.armshop.arm.exception.BadRequestException;
import com.armshop.arm.exception.ConflictException;
import com.armshop.arm.exception.ForbiddenOperationException;
import com.armshop.arm.exception.ResourceNotFoundException;
import com.armshop.arm.model.Product;
import com.armshop.arm.model.Review;
import com.armshop.arm.model.User;
import com.armshop.arm.repository.ProductRepository;
import com.armshop.arm.repository.ReviewRepository;
import com.armshop.arm.repository.UserRepository;

import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Set;

@Service
public class ReviewService {

    private static final int MAX_COMMENT_LENGTH = 2000;
    private static final Set<String> REVIEW_SORT_FIELDS = Set.of("createdAt", "rating", "id");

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

    private static void validate(Integer rating, String comment) {
        if (rating == null || rating < 1 || rating > 5) {
            throw new BadRequestException("Rating must be between 1 and 5");
        }
        if (comment != null && comment.length() > MAX_COMMENT_LENGTH) {
            throw new BadRequestException(
                    "Comment cannot exceed " + MAX_COMMENT_LENGTH + " characters");
        }
    }

    @Transactional
    public ReviewResponse addReview(Long userId, Long productId, Integer rating, String comment) {
        validate(rating, comment);

        User user = userRepository.findById(userId)
                .orElseThrow(() -> ResourceNotFoundException.of("User", userId));

        Product product = productRepository.findById(productId)
                .orElseThrow(() -> ResourceNotFoundException.of("Product", productId));

        if (reviewRepository.existsByUserIdAndProductId(userId, productId)) {
            throw new ConflictException("You have already reviewed this product");
        }

        Review review = new Review();
        review.setUser(user);
        review.setProduct(product);
        review.setRating(rating);
        review.setComment(comment);

        return ReviewResponse.from(reviewRepository.save(review));
    }

    @Transactional(readOnly = true)
    public List<ReviewResponse> getReviewsByProduct(Long productId) {
        if (!productRepository.existsById(productId)) {
            throw ResourceNotFoundException.of("Product", productId);
        }
        return reviewRepository.findByProductId(productId).stream()
                .map(ReviewResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public PageResponse<ReviewResponse> getReviewsPage(
            Long productId, Integer minRating,
            int page, int size, String sortBy, String direction) {

        if (!productRepository.existsById(productId)) {
            throw ResourceNotFoundException.of("Product", productId);
        }

        int min = minRating == null ? 1 : minRating;
        if (min < 1 || min > 5) {
            throw new BadRequestException("minRating must be between 1 and 5");
        }

        Pageable pageable = PageRequests.of(page, size, sortBy, direction, REVIEW_SORT_FIELDS);

        return PageResponse.from(
                reviewRepository.findByProductIdAndRatingGreaterThanEqual(productId, min, pageable),
                ReviewResponse::from);
    }

    @Transactional(readOnly = true)
    public RatingSummaryResponse getRatingSummary(Long productId) {
        if (!productRepository.existsById(productId)) {
            throw ResourceNotFoundException.of("Product", productId);
        }

        Double average = reviewRepository.averageRatingForProduct(productId);
        double rounded = average == null
                ? 0.0
                : BigDecimal.valueOf(average).setScale(1, RoundingMode.HALF_UP).doubleValue();

        return new RatingSummaryResponse(
                productId, rounded, reviewRepository.countByProductId(productId));
    }

    private Review findReview(Long reviewId) {
        return reviewRepository.findById(reviewId)
                .orElseThrow(() -> ResourceNotFoundException.of("Review", reviewId));
    }

    @Transactional(readOnly = true)
    public ReviewResponse getReviewById(Long reviewId) {
        return ReviewResponse.from(findReview(reviewId));
    }

    @Transactional
    public ReviewResponse updateReview(Long reviewId, Long userId, Integer rating, String comment) {
        validate(rating, comment);

        Review review = findReview(reviewId);

        if (!review.getUser().getId().equals(userId)) {
            throw new ForbiddenOperationException("You are not allowed to update this review");
        }

        review.setRating(rating);
        review.setComment(comment);

        return ReviewResponse.from(reviewRepository.save(review));
    }

    @Transactional
    public void deleteReview(Long reviewId, Long userId, boolean moderator) {
        Review review = findReview(reviewId);

        if (!moderator && !review.getUser().getId().equals(userId)) {
            throw new ForbiddenOperationException("You are not allowed to delete this review");
        }

        reviewRepository.delete(review);
    }
}
