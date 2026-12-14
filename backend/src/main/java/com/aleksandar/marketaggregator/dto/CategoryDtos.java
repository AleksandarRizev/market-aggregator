package com.aleksandar.marketaggregator.dto;

import com.aleksandar.marketaggregator.model.Category;

import java.util.List;

public final class CategoryDtos {

    private CategoryDtos() {
    }

    public record CategoryDto(Long id,
                              String name,
                              String slug,
                              String iconUrl,
                              int displayOrder,
                              long productCount,
                              List<CategoryDto> children) {
    }

    public record CategoryRef(Long id, String name, String slug, CategoryRef parent) {

        public static CategoryRef of(Category category) {
            if (category == null) {
                return null;
            }
            return new CategoryRef(category.getId(), category.getName(), category.getSlug(),
                    category.getParent() == null ? null : of(category.getParent()));
        }

        public static CategoryRef shallow(Category category) {
            return category == null ? null
                    : new CategoryRef(category.getId(), category.getName(), category.getSlug(), null);
        }
    }
}
