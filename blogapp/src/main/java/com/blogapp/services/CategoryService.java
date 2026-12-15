package com.blogapp.services;

import com.blogapp.payloads.CategoryRequest;
import com.blogapp.payloads.CategoryDto;
import java.util.List;

public interface CategoryService {

    CategoryDto createCategory(CategoryRequest categoryDto);
    CategoryDto updateCategory(CategoryRequest categoryDto, Integer categoryId);
    void deleteCategory(Integer categoryId);
    CategoryDto getCategory( Integer categoryId);
    List<CategoryDto> getAllCategories();
}
