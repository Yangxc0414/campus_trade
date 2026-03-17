package com.campus.trade.controller;

import com.campus.trade.dto.ReviewDtos;
import com.campus.trade.model.UserInfo;
import com.campus.trade.service.ReviewService;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/products/{productId}/reviews")
@RequiredArgsConstructor
public class ReviewController {

    private final ReviewService reviewService;

    @GetMapping
    public List<ReviewDtos.ReviewView> list(@PathVariable Long productId) {
        return reviewService.listByProduct(productId);
    }

    @PostMapping
    public ReviewDtos.ReviewView create(@PathVariable Long productId,
                                        @AuthenticationPrincipal UserInfo currentUser,
                                        @Valid @RequestBody ReviewDtos.ReviewCreateRequest request) {
        return reviewService.createReview(productId, currentUser, request);
    }
}
