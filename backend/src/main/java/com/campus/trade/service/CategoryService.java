package com.campus.trade.service;

import com.campus.trade.common.ApiException;
import com.campus.trade.dto.CategoryDtos;
import com.campus.trade.model.Category;
import com.campus.trade.repository.CategoryRepository;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CategoryService {

    private final CategoryRepository categoryRepository;

    public List<CategoryDtos.CategoryView> listCategories() {
        return categoryRepository.findAll()
            .stream()
            .map(category -> new CategoryDtos.CategoryView(category.getCategoryId(), category.getCategoryName()))
            .toList();
    }

    public Category requireCategory(Long categoryId) {
        return categoryRepository.findById(categoryId)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "商品分类不存在"));
    }

    @Transactional
    public CategoryDtos.CategoryView create(CategoryDtos.CategoryForm form) {
        categoryRepository.findByCategoryNameIgnoreCase(form.getCategoryName().trim()).ifPresent(existing -> {
            throw new ApiException(HttpStatus.CONFLICT, "分类已存在");
        });
        Category saved = categoryRepository.save(Category.builder().categoryName(form.getCategoryName().trim()).build());
        return new CategoryDtos.CategoryView(saved.getCategoryId(), saved.getCategoryName());
    }

    @Transactional
    public CategoryDtos.CategoryView update(Long categoryId, CategoryDtos.CategoryForm form) {
        Category category = requireCategory(categoryId);
        category.setCategoryName(form.getCategoryName().trim());
        Category saved = categoryRepository.save(category);
        return new CategoryDtos.CategoryView(saved.getCategoryId(), saved.getCategoryName());
    }

    @Transactional
    public void delete(Long categoryId) {
        Category category = requireCategory(categoryId);
        categoryRepository.delete(category);
    }
}
