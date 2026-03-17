package com.campus.trade.controller;

import com.campus.trade.dto.CategoryDtos;
import com.campus.trade.service.CategoryService;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/categories")
@RequiredArgsConstructor
public class CategoryController {

    private final CategoryService categoryService;

    @GetMapping
    public List<CategoryDtos.CategoryView> list() {
        return categoryService.listCategories();
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public CategoryDtos.CategoryView create(@Valid @RequestBody CategoryDtos.CategoryForm form) {
        return categoryService.create(form);
    }

    @PutMapping("/{categoryId}")
    @PreAuthorize("hasRole('ADMIN')")
    public CategoryDtos.CategoryView update(@PathVariable Long categoryId,
                                            @Valid @RequestBody CategoryDtos.CategoryForm form) {
        return categoryService.update(categoryId, form);
    }

    @DeleteMapping("/{categoryId}")
    @PreAuthorize("hasRole('ADMIN')")
    public void delete(@PathVariable Long categoryId) {
        categoryService.delete(categoryId);
    }
}
