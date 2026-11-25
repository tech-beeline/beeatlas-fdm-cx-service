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
import ru.beeline.cxbackend.dto.CjCategoryDto;
import ru.beeline.cxbackend.dto.CjCategoryTreeNodeDto;
import ru.beeline.cxbackend.dto.CjCategoryUpdateRequestDto;
import ru.beeline.cxbackend.exception.BadRequestException;
import ru.beeline.cxbackend.exception.NotFoundException;
import ru.beeline.cxbackend.repository.CJCategoryRelationRepository;
import ru.beeline.cxbackend.repository.CJCategoryRepository;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class CJCategoryService {

    private final CJCategoryRepository categoryRepository;
    private final CJCategoryRelationRepository relationRepository;

    @Transactional(readOnly = true)
    public List<CjCategoryDto> list() {
        List<CJCategory> categories = new ArrayList<>(categoryRepository.findAll());
        categories.sort(Comparator.comparing(CJCategory::getId));
        log.info("Список категорий CJ: всего={}", categories.size());
        return categories.stream()
                .map(category -> new CjCategoryDto(category.getId(), category.getName(), category.getParentId()))
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<CjCategoryTreeNodeDto> tree() {
        List<CJCategory> categories = categoryRepository.findAll();
        Map<Long, List<CJCategory>> childrenByParent = new HashMap<>();
        List<CJCategory> roots = new ArrayList<>();
        for (CJCategory category : categories) {
            if (category.getParentId() == null) {
                roots.add(category);
            } else {
                childrenByParent.computeIfAbsent(category.getParentId(), key -> new ArrayList<>()).add(category);
            }
        }
        Comparator<CJCategory> byId = Comparator.comparing(CJCategory::getId);
        roots.sort(byId);
        childrenByParent.values().forEach(children -> children.sort(byId));
        log.info("Дерево категорий CJ: всего={}, корней={}", categories.size(), roots.size());

        Set<Long> visited = new HashSet<>();
        List<CjCategoryTreeNodeDto> tree = new ArrayList<>();
        for (CJCategory root : roots) {
            CjCategoryTreeNodeDto node = toNode(root, childrenByParent, visited);
            if (node != null) {
                tree.add(node);
            }
        }
        return tree;
    }

    @Transactional
    public Long create(CjCategoryCreateRequestDto body, Long userId) {
        String name = requireName(body);
        Long parentId = body == null ? null : body.getParentId();
        log.info("Создание категории CJ: name={}, parentId={}, userId={}", name, parentId, userId);
        if (parentId != null && !categoryRepository.existsByIdAndDeletedDateIsNull(parentId)) {
            throw new NotFoundException("Родительская категория с id = " + parentId + " не найдена");
        }
        if (nameExistsOnActiveLevel(name, parentId)) {
            throw new BadRequestException("Категория с названием '" + name + "' уже существует на этом уровне");
        }

        Date now = new Date();
        CJCategory category = new CJCategory();
        category.setName(name);
        category.setParentId(parentId);
        category.setOwnerId(userId);
        category.setCreatedDate(now);
        category.setLastModifiedDate(now);
        category.setDeletedDate(null);
        Long id = categoryRepository.save(category).getId();
        log.info("Категория CJ создана: id={}, name={}, parentId={}, ownerId={}", id, name, parentId, userId);
        return id;
    }

    @Transactional
    public void update(Long id, CjCategoryUpdateRequestDto body, Long userId) {
        if (body == null || (body.getName() == null && body.getParentId() == null)) {
            throw new BadRequestException("Тело запроса не передано");
        }
        CJCategory category = categoryRepository.findByIdAndDeletedDateIsNull(id)
                .orElseThrow(() -> new NotFoundException("Категория с id = " + id + " не найдена"));
        log.info("Изменение категории CJ: id={}, name={}, parentId={}, userId={}",
                id, body.getName(), body.getParentId(), userId);

        String name = category.getName();
        Long parentId = category.getParentId();
        if (body.getName() != null) {
            if (isBlank(body.getName())) {
                throw new BadRequestException("Название категории не передано");
            }
            name = body.getName().trim();
        }
        if (body.getParentId() != null) {
            parentId = resolveParentId(id, body.getParentId());
        }
        if (nameTakenByAnotherActive(name, parentId, id)) {
            throw new BadRequestException("Категория с названием '" + name + "' уже существует на этом уровне");
        }

        category.setName(name);
        category.setParentId(parentId);
        category.setOwnerId(userId);
        category.setLastModifiedDate(new Date());
        categoryRepository.save(category);
        log.info("Категория CJ изменена: id={}, name={}, parentId={}, ownerId={}", id, name, parentId, userId);
    }

    @Transactional
    public void delete(Long id) {
        if (!categoryRepository.existsById(id)) {
            throw new NotFoundException("Категория с id = " + id + " не найдена");
        }
        log.info("Удаление категории CJ: id={}", id);

        List<CJCategory> children = categoryRepository.findByParentIdOrderByIdAsc(id);
        if (children != null && !children.isEmpty()) {
            String names = children.stream().map(CJCategory::getName).collect(Collectors.joining(", "));
            throw new BadRequestException("Категория используется: есть дочерние категории (" + names + ")");
        }
        List<Long> cjIds = relationRepository.findCjIdsByCategoryId(id);
        if (cjIds != null && !cjIds.isEmpty()) {
            String ids = cjIds.stream().map(String::valueOf).collect(Collectors.joining(", "));
            throw new BadRequestException("Категория используется: есть привязанные CJ (" + ids + ")");
        }

        categoryRepository.deleteById(id);
        log.info("Категория CJ удалена: id={}", id);
    }

    private CjCategoryTreeNodeDto toNode(CJCategory category,
                                         Map<Long, List<CJCategory>> childrenByParent,
                                         Set<Long> visited) {
        if (!visited.add(category.getId())) {
            return null;
        }
        List<CjCategoryTreeNodeDto> children = new ArrayList<>();
        for (CJCategory child : childrenByParent.getOrDefault(category.getId(), List.of())) {
            CjCategoryTreeNodeDto node = toNode(child, childrenByParent, visited);
            if (node != null) {
                children.add(node);
            }
        }
        return new CjCategoryTreeNodeDto(category.getId(), category.getName(), children);
    }

    private String requireName(CjCategoryCreateRequestDto body) {
        if (body == null || isBlank(body.getName())) {
            throw new BadRequestException("Название категории не передано");
        }
        return body.getName().trim();
    }

    private Long resolveParentId(Long id, Long parentId) {
        if (parentId == null) {
            return null;
        }
        if (parentId.equals(id) || isDescendant(id, parentId)) {
            throw new BadRequestException("Категория не может быть родителем самой себя или своего потомка");
        }
        if (!categoryRepository.existsByIdAndDeletedDateIsNull(parentId)) {
            throw new NotFoundException("Родительская категория с id = " + parentId + " не найдена");
        }
        return parentId;
    }

    private boolean isDescendant(Long ancestorId, Long candidateId) {
        Set<Long> visited = new HashSet<>();
        ArrayDeque<Long> queue = new ArrayDeque<>(childIds(ancestorId));
        while (!queue.isEmpty()) {
            Long current = queue.removeFirst();
            if (!visited.add(current)) {
                continue;
            }
            if (current.equals(candidateId)) {
                return true;
            }
            queue.addAll(childIds(current));
        }
        return false;
    }

    private List<Long> childIds(Long parentId) {
        List<Long> ids = categoryRepository.findIdsByParentId(parentId);
        return ids == null ? List.of() : ids;
    }

    private boolean nameExistsOnLevel(String name, Long parentId) {
        if (parentId == null) {
            return categoryRepository.existsByNameAndParentIdIsNull(name);
        }
        return categoryRepository.existsByNameAndParentId(name, parentId);
    }

    private boolean nameExistsOnActiveLevel(String name, Long parentId) {
        if (parentId == null) {
            return categoryRepository.existsByNameAndParentIdIsNullAndDeletedDateIsNull(name);
        }
        return categoryRepository.existsByNameAndParentIdAndDeletedDateIsNull(name, parentId);
    }

    private boolean nameTakenByAnother(String name, Long parentId, Long id) {
        if (parentId == null) {
            return categoryRepository.existsByNameAndParentIdIsNullAndIdNot(name, id);
        }
        return categoryRepository.existsByNameAndParentIdAndIdNot(name, parentId, id);
    }

    private boolean nameTakenByAnotherActive(String name, Long parentId, Long id) {
        if (parentId == null) {
            return categoryRepository.existsByNameAndParentIdIsNullAndDeletedDateIsNullAndIdNot(name, id);
        }
        return categoryRepository.existsByNameAndParentIdAndDeletedDateIsNullAndIdNot(name, parentId, id);
    }

    private boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }
}
