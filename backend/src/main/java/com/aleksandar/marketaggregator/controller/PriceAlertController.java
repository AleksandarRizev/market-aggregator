package com.aleksandar.marketaggregator.controller;

import com.aleksandar.marketaggregator.dto.UserFeatureDtos.AlertDto;
import com.aleksandar.marketaggregator.dto.UserFeatureDtos.AlertRequest;
import com.aleksandar.marketaggregator.dto.UserFeatureDtos.AlertUpdateRequest;
import com.aleksandar.marketaggregator.dto.UserFeatureDtos.NotificationSummary;
import com.aleksandar.marketaggregator.security.AuthUser;
import com.aleksandar.marketaggregator.service.PriceAlertService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/alerts")
public class PriceAlertController {

    private final PriceAlertService alertService;

    public PriceAlertController(PriceAlertService alertService) {
        this.alertService = alertService;
    }

    @GetMapping
    public List<AlertDto> list(@AuthenticationPrincipal AuthUser user) {
        return alertService.list(user.id());
    }

    @PostMapping
    public ResponseEntity<AlertDto> create(@AuthenticationPrincipal AuthUser user,
                                           @Valid @RequestBody AlertRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(alertService.create(user.id(), request));
    }

    @PutMapping("/{id}")
    public AlertDto update(@AuthenticationPrincipal AuthUser user, @PathVariable Long id,
                           @Valid @RequestBody AlertUpdateRequest request) {
        return alertService.update(user.id(), id, request);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@AuthenticationPrincipal AuthUser user, @PathVariable Long id) {
        alertService.delete(user.id(), id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/notifications")
    public NotificationSummary notifications(@AuthenticationPrincipal AuthUser user) {
        return alertService.notifications(user.id());
    }

    @PostMapping("/mark-seen")
    public ResponseEntity<Void> markSeen(@AuthenticationPrincipal AuthUser user) {
        alertService.markAllSeen(user.id());
        return ResponseEntity.noContent().build();
    }
}
