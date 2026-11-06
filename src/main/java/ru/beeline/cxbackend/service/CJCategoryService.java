/*
 * Copyright (c) 2024 PJSC VimpelCom
 */

package ru.beeline.cxbackend.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.beeline.cxbackend.domain.cj.CJCategory;
import ru.beeline.cxbackend.dto.CjCategoryCreateRequestDto;
import ru.beeline.cxbackend.exception.BadRequestException;
import ru.beeline.cxbackend.exception.NotFoundException;
import ru.beeline.cxbackend.repository.CJCategoryRepository;

@Slf4j
@Service
@RequiredArgsConstructor
public class CJCategoryService {

    private final CJCategoryRepository categoryRepository;

    @Transactional
    public Long create(CjCategoryCreateRequestDto body) {
        String name = requireName(body);
        Long parentId = body.getParentId();
        log.info("Создание категории CJ: name={}, parentId={}", name, parentId);
        if (parentId != null && !categoryRepository.existsById(parentId)) {
            throw new NotFoundException("Родительская категория с id = " + parentId + " не найдена");
        }
        if (nameExistsOnLevel(name, parentId)) {
            throw new BadRequestException("Категория с названием '" + name + "' уже существует на этом уровне");
        }

        CJCategory category = new CJCategory();
        category.setName(name);
        category.setParentId(parentId);
        Long id = categoryRepository.save(category).getId();
        log.info("Категория CJ создана: id={}, name={}, parentId={}", id, name, parentId);
        return id;
    }

    private static String requireName(CjCategoryCreateRequestDto body) {
        if (body == null || isBlank(body.getName())) {
            throw new BadRequestException("Название категории не передано");
        }
        return body.getName().trim();
    }

    private boolean nameExistsOnLevel(String name, Long parentId) {
        if (parentId == null) {
            return categoryRepository.existsByNameAndParentIdIsNull(name);
        }
        return categoryRepository.existsByNameAndParentId(name, parentId);
    }

    private static boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }
}
