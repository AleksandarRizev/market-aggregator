package com.aleksandar.marketaggregator.service;

import com.aleksandar.marketaggregator.dto.ProductDtos.ProductSummary;
import com.aleksandar.marketaggregator.dto.UserFeatureDtos.FavouriteDto;
import com.aleksandar.marketaggregator.exception.ApiException;
import com.aleksandar.marketaggregator.model.Product;
import com.aleksandar.marketaggregator.model.UserFavourite;
import com.aleksandar.marketaggregator.repository.ProductRepository;
import com.aleksandar.marketaggregator.repository.UserFavouriteRepository;
import com.aleksandar.marketaggregator.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class FavouriteService {

    private final UserFavouriteRepository favouriteRepository;
    private final ProductRepository productRepository;
    private final UserRepository userRepository;
    private final ProductMapper mapper;

    public FavouriteService(UserFavouriteRepository favouriteRepository, ProductRepository productRepository,
                            UserRepository userRepository, ProductMapper mapper) {
        this.favouriteRepository = favouriteRepository;
        this.productRepository = productRepository;
        this.userRepository = userRepository;
        this.mapper = mapper;
    }

    @Transactional(readOnly = true)
    public List<FavouriteDto> list(Long userId) {
        List<UserFavourite> favourites = favouriteRepository.findByUserIdOrderByAddedAtDesc(userId);
        Map<Long, ProductSummary> summaries = mapper
                .toSummaries(favourites.stream().map(UserFavourite::getProduct).toList())
                .stream()
                .collect(Collectors.toMap(ProductSummary::id, Function.identity()));
        return favourites.stream()
                .map(f -> new FavouriteDto(summaries.get(f.getProduct().getId()), f.getAddedAt()))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<Long> listIds(Long userId) {
        return favouriteRepository.findProductIdsByUserId(userId);
    }

    @Transactional
    public void add(Long userId, Long productId) {
        if (favouriteRepository.existsByUserIdAndProductId(userId, productId)) {
            return;
        }
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> ApiException.notFound("Производот не е пронајден"));
        favouriteRepository.save(new UserFavourite(userRepository.getReferenceById(userId), product));
    }

    @Transactional
    public void remove(Long userId, Long productId) {
        favouriteRepository.deleteByUserIdAndProductId(userId, productId);
    }
}
