package com.aleksandar.marketaggregator.controller;

import com.aleksandar.marketaggregator.dto.UserFeatureDtos.FavouriteDto;
import com.aleksandar.marketaggregator.security.AuthUser;
import com.aleksandar.marketaggregator.service.FavouriteService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/favourites")
public class FavouriteController {

    private final FavouriteService favouriteService;

    public FavouriteController(FavouriteService favouriteService) {
        this.favouriteService = favouriteService;
    }

    @GetMapping
    public List<FavouriteDto> list(@AuthenticationPrincipal AuthUser user) {
        return favouriteService.list(user.id());
    }

    @GetMapping("/ids")
    public List<Long> ids(@AuthenticationPrincipal AuthUser user) {
        return favouriteService.listIds(user.id());
    }

    @PostMapping("/{productId}")
    public ResponseEntity<Void> add(@AuthenticationPrincipal AuthUser user, @PathVariable Long productId) {
        favouriteService.add(user.id(), productId);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{productId}")
    public ResponseEntity<Void> remove(@AuthenticationPrincipal AuthUser user, @PathVariable Long productId) {
        favouriteService.remove(user.id(), productId);
        return ResponseEntity.noContent().build();
    }
}
