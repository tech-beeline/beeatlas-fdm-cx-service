/*
 * Copyright (c) 2024 PJSC VimpelCom
 */

package ru.beeline.cxbackend.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.beeline.cxbackend.domain.cj.CJCategory;
import ru.beeline.cxbackend.dto.CjCategoryCreateRequestDto;
import ru.beeline.cxbackend.exception.BadRequestException;
import ru.beeline.cxbackend.exception.NotFoundException;
import ru.beeline.cxbackend.repository.CJCategoryRepository;

@Service
@RequiredArgsConstructor
public class CJCategoryService {

    private final CJCategoryRepository categoryRepository;

    @Transactional
    public Long create(String userId,
                       String userRoles,
                       String userPermission,
                       String userProductIds,
                       CjCategoryCreateRequestDto body) {
        CxAdministratorAccess.require(userId, userRoles, userPermission, userProductIds);

        String name = requireName(body);
        Long parentId = body.getParentId();
        if (parentId != null && !categoryRepository.existsById(parentId)) {
            throw new NotFoundException("Родительская категория с id = " + parentId + " не найдена");
        }
        if (nameExistsOnLevel(name, parentId)) {
            throw new BadRequestException("Категория с названием '" + name + "' уже существует на этом уровне");
        }

        CJCategory category = new CJCategory();
        category.setName(name);
        category.setParentId(parentId);
        return categoryRepository.save(category).getId();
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
