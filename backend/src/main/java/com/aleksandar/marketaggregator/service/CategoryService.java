package com.aleksandar.marketaggregator.service;

import com.aleksandar.marketaggregator.dto.CategoryDtos.CategoryDto;
import com.aleksandar.marketaggregator.exception.ApiException;
import com.aleksandar.marketaggregator.model.Category;
import com.aleksandar.marketaggregator.repository.CategoryRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@Transactional(readOnly = true)
public class CategoryService {

    private final CategoryRepository categoryRepository;
    private final CatalogPolicy catalog;

    public CategoryService(CategoryRepository categoryRepository, CatalogPolicy catalog) {
        this.categoryRepository = categoryRepository;
        this.catalog = catalog;
    }

    public List<CategoryDto> getTree() {
        List<Category> all = categoryRepository.findAllWithParent();
        Map<Long, Long> counts = new HashMap<>();
        for (Object[] row : categoryRepository.countProductsPerCategory(catalog.minMarkets())) {
            counts.put((Long) row[0], (Long) row[1]);
        }

        Map<Long, List<Category>> childrenByParent = new HashMap<>();
        List<Category> roots = new ArrayList<>();
        for (Category category : all) {
            if (category.getParent() == null) {
                roots.add(category);
            } else {
                childrenByParent.computeIfAbsent(category.getParent().getId(), k -> new ArrayList<>()).add(category);
            }
        }
        Comparator<Category> order = Comparator.comparingInt(Category::getDisplayOrder).thenComparing(Category::getName);
        roots.sort(order);

        List<CategoryDto> tree = new ArrayList<>();
        for (Category root : roots) {
            List<Category> children = childrenByParent.getOrDefault(root.getId(), List.of());
            List<CategoryDto> childDtos = children.stream()
                    .sorted(order)
                    .map(c -> new CategoryDto(c.getId(), c.getName(), c.getSlug(), c.getIconUrl(), c.getDisplayOrder(),
                            counts.getOrDefault(c.getId(), 0L), List.of()))
                    .toList();
            long total = counts.getOrDefault(root.getId(), 0L)
                    + childDtos.stream().mapToLong(CategoryDto::productCount).sum();
            tree.add(new CategoryDto(root.getId(), root.getName(), root.getSlug(), root.getIconUrl(),
                    root.getDisplayOrder(), total, childDtos));
        }
        return tree;
    }

    public Category getBySlug(String slug) {
        return categoryRepository.findBySlug(slug)
                .orElseThrow(() -> ApiException.notFound("Категоријата не е пронајдена"));
    }

    public List<Long> resolveIds(String slug) {
        Category category = getBySlug(slug);
        List<Long> ids = new ArrayList<>();
        ids.add(category.getId());
        category.getChildren().forEach(child -> ids.add(child.getId()));
        return ids;
    }
}
