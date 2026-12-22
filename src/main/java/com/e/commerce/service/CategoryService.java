package com.e.commerce.service;

import com.e.commerce.dto.request.CategoryRequest;
import com.e.commerce.dto.response.CategoryResponse;
import com.e.commerce.entity.Category;
import com.e.commerce.exception.DatabaseException;
import com.e.commerce.exception.ResourceNotFoundException;
import com.e.commerce.repository.CategoryRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

/**
 * Implementa as regras de negócio de categorias e a conversão para DTO de resposta.
 */
@Service
@RequiredArgsConstructor
public class CategoryService {

    private static final String DUPLICATE_NAME = "Ja existe uma categoria com esse nome";

    private final CategoryRepository categoryRepository;

    @Transactional(readOnly = true)
    public List<CategoryResponse> findAll() {
        return categoryRepository.findAll()
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public CategoryResponse findById(UUID id) {
        Category category = categoryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Categoria nao encontrada"));
        return toResponse(category);
    }

    @Transactional
    public CategoryResponse create(CategoryRequest request) {
        String name = request.getName().trim();
        if (!categoryRepository.findAllByNameIgnoreCase(name).isEmpty()) {
            throw new DatabaseException(DUPLICATE_NAME);
        }
        Category category = new Category();
        category.setName(name);
        return toResponse(saveUnique(category));
    }

    @Transactional
    public CategoryResponse update(UUID id, CategoryRequest request) {
        Category category = categoryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Categoria nao encontrada"));

        String name = request.getName().trim();
        if (categoryRepository.findAllByNameIgnoreCase(name).stream()
                .anyMatch(other -> !other.getId().equals(id))) {
            throw new DatabaseException(DUPLICATE_NAME);
        }
        category.setName(name);
        return toResponse(saveUnique(category));
    }

    @Transactional
    public void delete(UUID id) {
        if (!categoryRepository.existsById(id)) {
            throw new ResourceNotFoundException("Categoria nao encontrada");
        }

        try {
            categoryRepository.deleteById(id);
        } catch (DataIntegrityViolationException e) {
            throw new DatabaseException("Categoria nao pode ser removida pois possui produtos vinculados");
        }
    }

    /** O índice único decide quando duas requisições passam juntas pela consulta acima. */
    private Category saveUnique(Category category) {
        try {
            return categoryRepository.saveAndFlush(category);
        } catch (DataIntegrityViolationException e) {
            throw new DatabaseException(DUPLICATE_NAME);
        }
    }

    /**
     * Converte a entidade para o contrato de resposta da API.
     */
    private CategoryResponse toResponse(Category category) {
        return new CategoryResponse(category.getId(), category.getName());
    }
}
