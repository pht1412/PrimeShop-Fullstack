package com.primeshop.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.primeshop.category.Category;
import com.primeshop.category.CategoryRepo;
import com.primeshop.category.CategoryService;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class CategoryServiceTest {
    @Mock
    private CategoryRepo categoryRepo;

    @InjectMocks
    private CategoryService categoryService;

    @Test
    void getAllCategoriesMapsRepositoryEntitiesToResponses() {
        Category category = new Category();
        category.setId(7L);
        category.setName("Phones");
        category.setSlug("phones");
        when(categoryRepo.findAll()).thenReturn(List.of(category));

        var responses = categoryService.getAllCategories();

        assertEquals(1, responses.size());
        assertEquals(7L, responses.get(0).getId());
        assertEquals("Phones", responses.get(0).getName());
        assertEquals("phones", responses.get(0).getSlug());
        verify(categoryRepo).findAll();
    }
}
