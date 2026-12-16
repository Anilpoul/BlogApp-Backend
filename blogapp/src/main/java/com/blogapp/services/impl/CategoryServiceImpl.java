package com.blogapp.services.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.transaction.annotation.Transactional;
import com.blogapp.payloads.CategoryRequest;
import com.blogapp.exceptions.ResourceNotFoundException;
import com.blogapp.models.Category;
import com.blogapp.payloads.CategoryDto;
import com.blogapp.repositories.CategoryRepo;
import com.blogapp.services.CategoryService;
import com.blogapp.mapper.BlogMapper;
import org.springframework.stereotype.Service;
import java.util.List;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class CategoryServiceImpl implements CategoryService {
    private final CategoryRepo categoryRepo;

    private final BlogMapper mapper;

    @Override
    @Transactional
    public CategoryDto createCategory(CategoryRequest categoryDto) {
        Category cat = new Category();
        cat.setCategoryTitle(categoryDto.categoryTitle());
        cat.setCategoryDescription(categoryDto.categoryDescription());
        Category addedCategory = this.categoryRepo.save(cat);
        return mapper.category(addedCategory);
    }

    @Override
    @Transactional
    public CategoryDto updateCategory(CategoryRequest categoryDto, Integer categoryId) {
        Category cat = this.categoryRepo.findById(categoryId)
                .orElseThrow(()-> new ResourceNotFoundException("category "," category Id ", categoryId ));

        cat.setCategoryTitle(categoryDto.categoryTitle());
        cat.setCategoryDescription(categoryDto.categoryDescription());

        Category updatedCategory = this.categoryRepo.save(cat);
        return mapper.category(updatedCategory);
    }

    @Override
    @Transactional
    public void deleteCategory(Integer categoryId) {
        Category cat = this.categoryRepo.findById(categoryId)
                .orElseThrow(()-> new ResourceNotFoundException("category "," category Id ", categoryId ));
        if (!cat.getPosts().isEmpty()) {
            throw new org.springframework.dao.DataIntegrityViolationException("Category contains articles");
        }
        this.categoryRepo.delete(cat);
    }

    @Override
    public CategoryDto getCategory(Integer categoryId) {
        Category cat = this.categoryRepo.findById(categoryId)
                .orElseThrow(()-> new ResourceNotFoundException("category "," category Id ", categoryId ));
        return mapper.category(cat);
    }

    @Override
    public List<CategoryDto> getAllCategories() {
        List<Category> categories = this.categoryRepo.findAll();
        return categories.stream().map((cat)-> mapper.category(cat)).collect(Collectors.toList());
    }
}
