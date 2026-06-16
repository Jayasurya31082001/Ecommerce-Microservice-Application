package com.example.productCategoryService.Service;


import com.example.productCategoryService.DTO.CategoryRequestDTO;
import com.example.productCategoryService.Model.Category;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface ICategoryService {
    Category createCategory(CategoryRequestDTO categoryRequestDTO);

    Category getCategoryById(Long id);

    List<Category> getAllCategories();

    Page<Category> getAllCategories(Pageable pageable);

    Category updateCategory(Long id, CategoryRequestDTO categoryRequestDTO);

    boolean deleteCategory(Long id);

    boolean softDeleteCategory(Long id);
}
