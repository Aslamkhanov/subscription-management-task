package com.example.service.subscription.controller;

import com.example.service.subscription.dto.ActivateSubscriptionRequest;
import com.example.service.subscription.dto.DeactivateSubscriptionRequest;
import com.example.service.subscription.entity.Subscription;
import com.example.service.subscription.service.SubscriptionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/subscriptions")
@RequiredArgsConstructor
public class SubscriptionController {

    private final SubscriptionService subscriptionService;

    @PostMapping("/activate")
    public ResponseEntity<Subscription> activate(@Valid @RequestBody ActivateSubscriptionRequest request) {
        Subscription subscription = subscriptionService.activate(
                request.userId(),
                request.type(),
                request.activationDate()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(subscription);
    }

    @PostMapping("/deactivate")
    public ResponseEntity<String> deactivate(@Valid @RequestBody DeactivateSubscriptionRequest request) {
        subscriptionService.deactivate(request.userId(), request.type());
        return ResponseEntity.ok("Subscription successfully deactivated");
    }

    @ExceptionHandler({IllegalArgumentException.class, IllegalStateException.class})
    public ResponseEntity<String> handleBusinessExceptions(RuntimeException ex) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(ex.getMessage());
    }
}
