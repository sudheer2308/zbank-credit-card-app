package com.zbank.rating.controller;

import com.zbank.rating.entity.CreditRating;
import com.zbank.rating.repository.CreditRatingRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/ratings")
@RequiredArgsConstructor
public class RatingController {
    private final CreditRatingRepository repository;

    @GetMapping("/{applicationId}")
    public ResponseEntity<CreditRating> get(@PathVariable String applicationId) {
        return repository.findByApplicationId(applicationId)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }
}
