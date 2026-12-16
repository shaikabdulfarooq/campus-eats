package com.campuseats.service;

import com.campuseats.entity.Order;
import com.campuseats.entity.Product;
import com.campuseats.entity.Review;
import com.campuseats.entity.User;
import com.campuseats.exception.ResourceNotFoundException;
import com.campuseats.repository.OrderRepository;
import com.campuseats.repository.ProductRepository;
import com.campuseats.repository.ReviewRepository;
import com.campuseats.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ReviewService {

    private final ReviewRepository reviewRepository;
    private final OrderRepository orderRepository;
    private final ProductRepository productRepository;
    private final UserRepository userRepository;

    public record ReviewView(
            Long reviewId,
            String buyerName,
            int rating,
            String comment,
            LocalDateTime createdAt
    ) {}

    @Transactional(readOnly = true)
    public List<ReviewView> getReviewsForProduct(Long productId) {
        return reviewRepository.findByProductIdOrderByCreatedAtDesc(productId).stream()
                .map(r -> {
                    String name = userRepository.findById(r.getBuyerId())
                            .map(User::getFullName)
                            .orElse("Campus Buyer");
                    return new ReviewView(r.getReviewId(), name, r.getRating(), r.getComment(), r.getCreatedAt());
                })
                .toList();
    }

    @Transactional
    public Review submitReview(Long buyerId, Long orderId, Long productId, int rating, String comment) {
        if (rating < 1 || rating > 5) {
            throw new IllegalArgumentException("Rating must be between 1 and 5.");
        }
        Order order = orderRepository.findByOrderIdAndBuyerId(orderId, buyerId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found."));

        if (order.getOrderStatus() != Order.OrderStatus.COLLECTED
                && order.getOrderStatus() != Order.OrderStatus.DELIVERED) {
            throw new IllegalStateException("You can review dishes only after the order is collected.");
        }

        boolean containsProduct = order.getSubOrders().stream()
                .flatMap(s -> s.getItems().stream())
                .anyMatch(i -> i.getProductId().equals(productId));
        if (!containsProduct) {
            throw new IllegalArgumentException("Product was not part of this order.");
        }

        if (reviewRepository.findByOrderIdAndProductId(orderId, productId).isPresent()) {
            throw new IllegalStateException("You have already reviewed this dish for this order.");
        }

        Review saved = reviewRepository.save(Review.builder()
                .productId(productId)
                .buyerId(buyerId)
                .orderId(orderId)
                .rating(rating)
                .comment(comment != null ? comment.trim() : null)
                .build());

        List<Review> allReviews = reviewRepository.findByProductIdOrderByCreatedAtDesc(productId);
        double avg = allReviews.stream().mapToInt(Review::getRating).average().orElse(0.0);
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found"));
        product.setRatingAverage(BigDecimal.valueOf(avg).setScale(2, RoundingMode.HALF_UP));
        product.setRatingCount(allReviews.size());
        productRepository.save(product);

        return saved;
    }
}
