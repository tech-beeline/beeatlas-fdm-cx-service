/*
 * Copyright (c) 2024 PJSC VimpelCom
 */

package ru.beeline.cxbackend.service;


import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.modelmapper.Converter;
import org.modelmapper.ModelMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.beeline.cxbackend.client.UserClient;
import ru.beeline.cxbackend.domain.bi.BI;
import ru.beeline.cxbackend.domain.bi.BIInCJStep;
import ru.beeline.cxbackend.domain.cj.CJ;
import ru.beeline.cxbackend.domain.cj.CJCategory;
import ru.beeline.cxbackend.domain.cj.CJCategoryRelation;
import ru.beeline.cxbackend.domain.cj.CJCriteria;
import ru.beeline.cxbackend.domain.cj.CJCriteriaValue;
import ru.beeline.cxbackend.domain.cj.CJLink;
import ru.beeline.cxbackend.domain.cj.CJStatus;
import ru.beeline.cxbackend.domain.cj.CJStep;
import ru.beeline.cxbackend.domain.cj.CJTag;
import ru.beeline.cxbackend.domain.cj.CJTechOwner;
import ru.beeline.cxbackend.domain.cj.CJType;
import ru.beeline.cxbackend.dto.*;
import ru.beeline.cxbackend.exception.*;
import ru.beeline.cxbackend.mapper.BIMapper;
import ru.beeline.cxbackend.repository.*;

import jakarta.annotation.PostConstruct;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
public class CJService {

    @Autowired
    private CJRepository cjRepository;

    @Autowired
    private BusinessInteractionRepository biRepository;

    @Autowired
    private CJStepRepository cjStepRepository;

    @Autowired
    private BIInCJStepRepository biInCJStepRepository;

    @Autowired
    private CJTagRepository cjTagRepository;

    @Autowired
    private CJCategoryRelationRepository cjCategoryRelationRepository;

    @Autowired
    private CJCategoryRepository cjCategoryRepository;

    @Autowired
    private CJTechOwnerRepository cjTechOwnerRepository;

    @Autowired
    private CJTypeRepository cjTypeRepository;

    @Autowired
    private CJStatusRepository cjStatusRepository;

    @Autowired
    private ModelMapper modelMapper;

    @Autowired
    private BIMapper biMapper;

    @Autowired
    private UserClient userClient;

    @Autowired
    private BiStepImplementationsService biStepImplementationsService;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private CJCriteriaValueRepository cjCriteriaValueRepository;

    @Autowired
    private CJCriteriaRepository cjCriteriaRepository;

    @PostConstruct
    public void initModelMapperMapping() {
        modelMapper.addConverter((Converter<Date, LocalDate>) ctx -> toLocalDate(ctx.getSource()));
        modelMapper.typeMap(CJ.class, CJFullDtoV2.class)
                .addMapping(CJ::getIdProductExt, CJFullDtoV2::setProductId);
        Converter<Set<CJTag>, List<String>> tagsListConverter = ctx -> {
            Set<CJTag> src = ctx.getSource();
            if (src == null) {
                return null;
            }
            return src.stream()
                    .map(CJTag::getName)
                    .collect(Collectors.toList());
        };
        modelMapper.typeMap(CJ.class, CJFullDtoV2.class)
                .addMappings(mapper -> mapper.using(tagsListConverter)
                        .map(CJ::getTags, CJFullDtoV2::setTags));

        modelMapper.typeMap(CJ.class, CjResponseDtoV2.class)
                .addMapping(CJ::getIdProductExt, CjResponseDtoV2::setIdProductExt)
                .addMapping(CJ::getDashboardLink, CjResponseDtoV2::setDashboardLink);
        Converter<Set<CJTag>, Set<String>> tagsSetConverter = ctx -> {
            Set<CJTag> src = ctx.getSource();
            if (src == null) {
                return null;
            }
            return src.stream()
                    .map(CJTag::getName)
                    .collect(Collectors.toSet());
        };
        modelMapper.typeMap(CJ.class, CjResponseDtoV2.class)
                .addMappings(mapper -> mapper.using(tagsSetConverter)
                        .map(CJ::getTags, CjResponseDtoV2::setTags));
        modelMapper.typeMap(CJ.class, CJFullDtoV3.class)
                .addMappings(mapper -> mapper.using(tagsSetConverter)
                        .map(CJ::getTags, CJFullDtoV3::setTags));
    }

    @Transactional
    public CjResponseDto createNewCJ(CJTagsDto cj, Long userId) {
        validateBody(cj);
        validateLinks(cj.getLink());

        if (Objects.nonNull(cj.getBusinessOwner()) && !userClient.userExists(cj.getBusinessOwner())) {
            log.warn("cj business owners not found. Id={}", cj.getBusinessOwner());
            throw new BadRequestException("Указан несуществующий пользователь в поле бизнес ответственный");
        }
        if (Objects.nonNull(cj.getTechOwners()) && !cj.getTechOwners().isEmpty()) {
            cj.setTechOwners(cj.getTechOwners().stream()
                    .distinct()
                    .collect(Collectors.toList()));
            if (cj.getTechOwners().size() != userClient.getUsersByIds(cj.getTechOwners()).size()) {
                throw new BadRequestException("Указан несуществующий пользователь в поле тех. ответственный");
            }
        }

        validateClassificationOnCreate(
                cj.getCjType(), cj.getCjStatus(),
                cj.getDateStartPlan(), cj.getDateEndPlan(),
                cj.getCategories());

        CJ newCJ = createCJ(cj, userId);

        processTags(newCJ, cj.getTags());
        cjRepository.save(newCJ);

        persistTechOwnersIfProvided(newCJ, cj.getTechOwners());
        persistCategoriesIfProvided(newCJ.getId(), cj.getCategories());
        persistLinks(newCJ, cj.getLink());

        log.info("New cj created: " + newCJ);
        return buildCjResponseWithOwners(newCJ);
    }

    private List<Long> persistTechOwnersIfProvided(CJ cj, List<Long> techOwners) {
        if (techOwners == null || techOwners.isEmpty()) {
            return techOwners;
        }

        List<Long> uniqueOwners = new ArrayList<>(new LinkedHashSet<>(techOwners));
        List<CJTechOwner> rows = uniqueOwners.stream()
                .filter(Objects::nonNull)
                .map(ownerId -> CJTechOwner.builder()
                        .cj(cj)
                        .idUserProfile(ownerId)
                        .build())
                .collect(Collectors.toList());

        if (!rows.isEmpty()) {
            cjTechOwnerRepository.saveAll(rows);
        }
        return uniqueOwners;
    }

    private void processTags(CJ cj, List<String> tagNames) {
        cj.getTags().clear();
        if (tagNames != null && !tagNames.isEmpty()) {
            for (String tagName : tagNames) {
                CJTag tag = findOrCreateTag(tagName);
                cj.getTags().add(tag);
                cj.setLastModifiedDate(new Date(System.currentTimeMillis()));
            }
        }
    }

    private CJTag findOrCreateTag(String tagName) {
        return cjTagRepository.findByName(tagName)
                .orElseGet(() -> {
                    CJTag newTag = CJTag.builder().name(tagName).build();
                    return cjTagRepository.save(newTag);
                });
    }

    private void validateBody(CJTagsDto cj) {
        if (cj.getName() == null || cj.getName().trim().isEmpty()) {
            throw new ConflictException("Поле name не может быть пустым.");
        }
    }

    public CJ createCJ(CJTagsDto cj, Long userId) {
        CJType type = resolveCjTypeOrNull(cj.getCjType());
        CJStatus status = resolveCjStatusOrNull(cj.getCjStatus());

        CJ newCJ = CJ.builder()
                .name(cj.getName())
                .userPortrait(cj.getUserPortrait())
                .lastModifiedDate(new Date())
                .createdDate(new Date())
                .authorId(userId)
                .idProductExt(cj.getIdProduct())
                .bDraft(true)
                .uniqueIdent("temporary")
                .idBusinessOwner(cj.getBusinessOwner())
                .cjType(type)
                .cjStatus(status)
                .dateStartPlan(toSqlDate(cj.getDateStartPlan()))
                .dateEndPlan(toSqlDate(cj.getDateEndPlan()))
                .userStory(cj.getUserStory())
                .tags(new HashSet<>())
                .build();
        cjRepository.saveAndFlush(newCJ);
        newCJ.setUniqueIdent(generateUniqueIdent(newCJ.getId()));
        return cjRepository.save(newCJ);
    }

    @Transactional
    public CJ createBpmnDraft(CjBpmnCreateForm form, Long userId) {
        List<LinkDTO> links = parseLinkJson(form.getLink());
        validateLinks(links);
        validateBpmnCreateForm(form);

        CJType type = resolveCjTypeOrNull(form.getCjType());
        CJStatus status = resolveCjStatusOrNull(form.getCjStatus());

        CJ newCJ = CJ.builder()
                .name(form.getName().trim())
                .userPortrait(form.getUserPortrait())
                .lastModifiedDate(new Date())
                .createdDate(new Date())
                .authorId(userId)
                .idProductExt(form.getIdProduct())
                .bDraft(true)
                .bpmn(true)
                .uniqueIdent("temporary")
                .idBusinessOwner(form.getBusinessOwner())
                .cjType(type)
                .cjStatus(status)
                .dateStartPlan(toSqlDate(form.getDateStartPlan()))
                .dateEndPlan(toSqlDate(form.getDateEndPlan()))
                .userStory(form.getUserStory())
                .tags(new HashSet<>())
                .build();
        cjRepository.saveAndFlush(newCJ);
        newCJ.setUniqueIdent(generateUniqueIdent(newCJ.getId()));
        processTags(newCJ, form.getTags());
        cjRepository.save(newCJ);

        persistTechOwnersIfProvided(newCJ, form.getTechOwners());
        persistCategoriesIfProvided(newCJ.getId(), form.getCategories());
        persistLinks(newCJ, links);
        return newCJ;
    }

    private CJType resolveCjTypeOrNull(Long typeId) {
        if (typeId == null) {
            return null;
        }
        return cjTypeRepository.findById(typeId)
                .orElseThrow(() -> new BadRequestException(
                        "Значение типа/статуса с id = " + typeId + " не найдено"));
    }

    private CJStatus resolveCjStatusOrNull(Long statusId) {
        if (statusId == null) {
            return null;
        }
        return cjStatusRepository.findById(statusId)
                .orElseThrow(() -> new BadRequestException(
                        "Значение типа/статуса с id = " + statusId + " не найдено"));
    }

    private void validateClassificationOnCreate(Long cjTypeId, Long cjStatusId,
                                                LocalDate dateStartPlan, LocalDate dateEndPlan,
                                                List<Long> categories) {
        if (dateStartPlan != null && dateEndPlan != null && dateEndPlan.isBefore(dateStartPlan)) {
            throw new BadRequestException("Дата вывода из эксплуатации не может быть раньше даты ввода");
        }
        if (cjTypeId != null && !cjTypeRepository.existsById(cjTypeId)) {
            throw new BadRequestException(
                    "Значение типа/статуса с id = " + cjTypeId + " не найдено");
        }
        if (cjStatusId != null && !cjStatusRepository.existsById(cjStatusId)) {
            throw new BadRequestException(
                    "Значение типа/статуса с id = " + cjStatusId + " не найдено");
        }
        if (categories != null) {
            for (Long categoryId : new LinkedHashSet<>(categories)) {
                if (categoryId == null) {
                    continue;
                }
                if (!cjCategoryRepository.existsByIdAndDeletedDateIsNull(categoryId)) {
                    throw new BadRequestException("Категория с id = " + categoryId + " не найдена");
                }
            }
        }
    }

    @Transactional
    public void softDeleteDraft(Long cjId) {
        CJ cj = cjRepository.findById(cjId).orElse(null);
        if (cj == null || cj.getDeletedDate() != null) {
            return;
        }
        cj.setDeletedDate(new Date());
        cj.setLastModifiedDate(new Date());
        cjRepository.save(cj);
    }

    @Transactional
    public void patchAttributes(Long id, CjAttributesPatchDto dto, Long userId) {
        final CjAttributesPatchDto patch = dto != null ? dto : new CjAttributesPatchDto();

        CJ cj = cjRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("CJ with id " + id + " does not exist"));
        if (cj.getDeletedDate() != null) {
            throw new NotFoundException("CJ with id " + id + " does not exist");
        }

        validateAttributesPatch(patch, cj);

        boolean changed = false;

        if (patch.isNameProvided()) {
            cj.setName(patch.getName().trim());
            changed = true;
        }
        if (patch.isUserPortraitProvided()) {
            cj.setUserPortrait(patch.getUserPortrait());
            changed = true;
        }
        if (patch.isIdProductProvided()) {
            cj.setIdProductExt(patch.getIdProduct());
            changed = true;
        }
        if (patch.isBusinessOwnerProvided()) {
            cj.setIdBusinessOwner(patch.getBusinessOwner());
            changed = true;
        }
        if (patch.isCjTypeProvided()) {
            Long typeId = patch.getCjType();
            if (typeId == null) {
                cj.setCjType(null);
            } else {
                cj.setCjType(cjTypeRepository.findById(typeId)
                        .orElseThrow(() -> new BadRequestException("Тип CJ с id = " + typeId + " не найден")));
            }
            changed = true;
        }
        if (patch.isCjStatusProvided()) {
            Long statusId = patch.getCjStatus();
            if (statusId == null) {
                cj.setCjStatus(null);
            } else {
                cj.setCjStatus(cjStatusRepository.findById(statusId)
                        .orElseThrow(() -> new BadRequestException("Статус CJ с id = " + statusId + " не найден")));
            }
            changed = true;
        }
        if (patch.isDateStartPlanProvided()) {
            cj.setDateStartPlan(toSqlDate(patch.getDateStartPlan()));
            changed = true;
        }
        if (patch.isDateEndPlanProvided()) {
            cj.setDateEndPlan(toSqlDate(patch.getDateEndPlan()));
            changed = true;
        }
        if (patch.isUserStoryProvided()) {
            cj.setUserStory(patch.getUserStory());
            changed = true;
        }
        if (patch.isDashboardLinkProvided()) {
            cj.setDashboardLink(patch.getDashboardLink());
            changed = true;
        }
        if (patch.isTagsProvided()) {
            processTags(cj, patch.getTags());
            changed = true;
        }
        if (patch.isTechOwnersProvided()) {
            syncTechOwnersWithAudit(cj.getId(), patch.getTechOwners(), userId);
        }
        if (patch.isCategoriesProvided()) {
            syncCategoriesWithAudit(cj.getId(), patch.getCategories(), userId);
        }

        if (changed) {
            cj.setLastModifiedDate(new Date());
            cjRepository.save(cj);
        }
    }

    private void validateAttributesPatch(CjAttributesPatchDto dto, CJ cj) {
        if (dto.isNameProvided() && (dto.getName() == null || dto.getName().trim().isEmpty())) {
            throw new BadRequestException("Поле name не может быть пустым");
        }

        LocalDate effectiveStart = dto.isDateStartPlanProvided()
                ? dto.getDateStartPlan()
                : toLocalDate(cj.getDateStartPlan());
        LocalDate effectiveEnd = dto.isDateEndPlanProvided()
                ? dto.getDateEndPlan()
                : toLocalDate(cj.getDateEndPlan());
        if (effectiveStart != null && effectiveEnd != null && effectiveEnd.isBefore(effectiveStart)) {
            throw new BadRequestException("dateEndPlan не может быть раньше dateStartPlan");
        }

        if (dto.isCjTypeProvided() && dto.getCjType() != null
                && !cjTypeRepository.existsById(dto.getCjType())) {
            throw new BadRequestException("Тип CJ с id = " + dto.getCjType() + " не найден");
        }
        if (dto.isCjStatusProvided() && dto.getCjStatus() != null
                && !cjStatusRepository.existsById(dto.getCjStatus())) {
            throw new BadRequestException("Статус CJ с id = " + dto.getCjStatus() + " не найден");
        }

        if (dto.isBusinessOwnerProvided() && dto.getBusinessOwner() != null
                && !userClient.userExists(dto.getBusinessOwner())) {
            throw new BadRequestException("Указан несуществующий пользователь в поле бизнес ответственный");
        }

        if (dto.isTechOwnersProvided() && dto.getTechOwners() != null && !dto.getTechOwners().isEmpty()) {
            List<Long> unique = dto.getTechOwners().stream()
                    .filter(Objects::nonNull)
                    .distinct()
                    .collect(Collectors.toList());
            dto.setTechOwners(unique);
            if (unique.size() != userClient.getUsersByIds(unique).size()) {
                throw new BadRequestException("Указан несуществующий пользователь в поле тех. ответственный");
            }
        }

        if (dto.isCategoriesProvided() && dto.getCategories() != null) {
            for (Long categoryId : new LinkedHashSet<>(dto.getCategories())) {
                if (categoryId == null) {
                    continue;
                }
                if (!cjCategoryRepository.existsByIdAndDeletedDateIsNull(categoryId)) {
                    throw new BadRequestException("Категория с id = " + categoryId + " не найдена");
                }
            }
        }
    }

    private void syncCategoriesWithAudit(Long cjId, List<Long> categories, Long userId) {
        List<Long> desired = categories == null
                ? List.of()
                : categories.stream().filter(Objects::nonNull).distinct().collect(Collectors.toList());

        List<CJCategoryRelation> existing = cjCategoryRelationRepository.findAllByCjId(cjId);
        Set<Long> existingIds = existing.stream()
                .map(CJCategoryRelation::getCategoryId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Set<Long> desiredSet = new LinkedHashSet<>(desired);

        List<CJCategoryRelation> toDelete = existing.stream()
                .filter(row -> row.getCategoryId() == null || !desiredSet.contains(row.getCategoryId()))
                .collect(Collectors.toList());
        if (!toDelete.isEmpty()) {
            cjCategoryRelationRepository.deleteAll(toDelete);
        }

        List<CJCategoryRelation> toAdd = desired.stream()
                .filter(id -> !existingIds.contains(id))
                .map(id -> {
                    CJCategoryRelation relation = new CJCategoryRelation();
                    relation.setCjId(cjId);
                    relation.setCategoryId(id);
                    return relation;
                })
                .collect(Collectors.toList());
        if (!toAdd.isEmpty()) {
            cjCategoryRelationRepository.saveAll(toAdd);
        }

        Set<Long> removed = existingIds.stream()
                .filter(id -> !desiredSet.contains(id))
                .collect(Collectors.toCollection(LinkedHashSet::new));
        Set<Long> added = desiredSet.stream()
                .filter(id -> !existingIds.contains(id))
                .collect(Collectors.toCollection(LinkedHashSet::new));
        if (!added.isEmpty() || !removed.isEmpty()) {
            log.info("CJ attributes categories diff: cjId={}, source=API, changed_by={}, added={}, removed={}",
                    cjId, userId, added, removed);
        }
    }

    private void syncTechOwnersWithAudit(Long cjId, List<Long> techOwners, Long userId) {
        List<Long> desired = techOwners == null
                ? List.of()
                : techOwners.stream().filter(Objects::nonNull).distinct().collect(Collectors.toList());

        List<CJTechOwner> existing = cjTechOwnerRepository.findAllByCj_Id(cjId);
        Set<Long> existingIds = existing.stream()
                .map(CJTechOwner::getIdUserProfile)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Set<Long> desiredSet = new LinkedHashSet<>(desired);

        List<CJTechOwner> toDelete = existing.stream()
                .filter(row -> row.getIdUserProfile() == null || !desiredSet.contains(row.getIdUserProfile()))
                .collect(Collectors.toList());
        if (!toDelete.isEmpty()) {
            cjTechOwnerRepository.deleteAll(toDelete);
        }

        List<CJTechOwner> toAdd = desired.stream()
                .filter(id -> !existingIds.contains(id))
                .map(id -> CJTechOwner.builder()
                        .cj(CJ.builder().id(cjId).build())
                        .idUserProfile(id)
                        .build())
                .collect(Collectors.toList());
        if (!toAdd.isEmpty()) {
            cjTechOwnerRepository.saveAll(toAdd);
        }

        Set<Long> removed = existingIds.stream()
                .filter(id -> !desiredSet.contains(id))
                .collect(Collectors.toCollection(LinkedHashSet::new));
        Set<Long> added = desiredSet.stream()
                .filter(id -> !existingIds.contains(id))
                .collect(Collectors.toCollection(LinkedHashSet::new));
        if (!added.isEmpty() || !removed.isEmpty()) {
            log.info("CJ attributes techOwners diff: cjId={}, source=API, changed_by={}, added={}, removed={}",
                    cjId, userId, added, removed);
        }
    }

    private static Date toSqlDate(LocalDate value) {
        return value == null ? null : java.sql.Date.valueOf(value);
    }

    private static LocalDate toLocalDate(Date value) {
        if (value == null) {
            return null;
        }
        if (value instanceof java.sql.Date) {
            return ((java.sql.Date) value).toLocalDate();
        }
        return new java.sql.Date(value.getTime()).toLocalDate();
    }

    private void validateBpmnCreateForm(CjBpmnCreateForm form) {
        if (form == null || form.getName() == null || form.getName().trim().isEmpty()) {
            throw new BadRequestException("Поле name не может быть пустым");
        }
        validateClassificationOnCreate(
                form.getCjType(), form.getCjStatus(),
                form.getDateStartPlan(), form.getDateEndPlan(),
                form.getCategories());
        if (form.getBusinessOwner() != null && !userClient.userExists(form.getBusinessOwner())) {
            throw new BadRequestException("Указан несуществующий пользователь в поле бизнес ответственный");
        }
        if (form.getTechOwners() != null && !form.getTechOwners().isEmpty()) {
            List<Long> unique = form.getTechOwners().stream()
                    .filter(Objects::nonNull)
                    .distinct()
                    .collect(Collectors.toList());
            form.setTechOwners(unique);
            if (unique.size() != userClient.getUsersByIds(unique).size()) {
                throw new BadRequestException("Указан несуществующий пользователь в поле тех. ответственный");
            }
        }
    }

    List<LinkDTO> parseLinkJson(String linkJson) {
        if (linkJson == null || linkJson.isBlank()) {
            return null;
        }
        try {
            return objectMapper.readValue(linkJson, new TypeReference<List<LinkDTO>>() {});
        } catch (Exception e) {
            throw new BadRequestException("Некорректный формат поля link");
        }
    }

    void validateLinks(List<LinkDTO> links) {
        if (links == null) {
            return;
        }
        for (LinkDTO link : links) {
            if (link == null || link.getUrl() == null || link.getUrl().trim().isEmpty()) {
                throw new BadRequestException("Поле url ссылки не может быть пустым");
            }
            String url = link.getUrl().trim();
            if (url.length() > 4000) {
                throw new BadRequestException("Длина url ссылки не должна превышать 4000 символов");
            }
            if (link.getDescr() != null && link.getDescr().length() > 50) {
                throw new BadRequestException("Длина descr ссылки не должна превышать 50 символов");
            }
        }
    }

    private void persistLinks(CJ cj, List<LinkDTO> links) {
        if (links == null || links.isEmpty()) {
            return;
        }
        replaceLinks(cj, links);
    }

    private void replaceLinks(CJ cj, List<LinkDTO> links) {
        if (cj.getLinks() == null) {
            cj.setLinks(new HashSet<>());
        }
        cj.getLinks().clear();
        if (links != null) {
            for (LinkDTO dto : links) {
                CJLink entity = CJLink.builder()
                        .url(dto.getUrl().trim())
                        .descr(dto.getDescr())
                        .cj(cj)
                        .build();
                cj.getLinks().add(entity);
            }
        }
        cjRepository.save(cj);
    }

    private void persistCategoriesIfProvided(Long cjId, List<Long> categories) {
        if (categories == null || categories.isEmpty()) {
            return;
        }
        List<Long> desired = categories.stream()
                .filter(Objects::nonNull)
                .distinct()
                .collect(Collectors.toList());
        Set<Long> existing = cjCategoryRelationRepository.findAllByCjId(cjId).stream()
                .map(CJCategoryRelation::getCategoryId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        List<CJCategoryRelation> toAdd = desired.stream()
                .filter(id -> !existing.contains(id))
                .map(id -> {
                    CJCategoryRelation relation = new CJCategoryRelation();
                    relation.setCjId(cjId);
                    relation.setCategoryId(id);
                    return relation;
                })
                .collect(Collectors.toList());
        if (!toAdd.isEmpty()) {
            cjCategoryRelationRepository.saveAll(toAdd);
        }
    }

    private String generateUniqueIdent(Long id) {
        String padded = String.format("%08d", id);
        return "CJ." +
                padded.substring(0, 2) + "." +
                padded.substring(2, 4) + "." +
                padded.substring(4, 6) + "." +
                padded.substring(6, 8);
    }

    @Transactional
    public CjResponseDto replaceCJ(CJ cj, CJTagsDto cjDto) {


        if (cjDto.getBDraft() == null) {
            throw new ConflictException("Поле bDraft обязательно для редактирования CJ");
        }

        cj.setName(cjDto.getName());
        cj.setBDraft(cjDto.getBDraft());
        cj.setUserPortrait(cjDto.getUserPortrait());
        processTags(cj, cjDto.getTags());
        cj.setLastModifiedDate(new Date(System.currentTimeMillis()));
        cj = cjRepository.save(cj);

        return buildCjResponseWithOwners(cj);
    }

    @Transactional
    public CjResponseDto patchCJ(CJ cj, CJTagsDto cjDto) {
        if (!(cj.isBDraft() || Boolean.TRUE.equals(cjDto.getBDraft()))) {
            throw new ConflictException("Не допускается обработка CJ. Обработка возможна, только в статусе черновика");
        }
        if (Objects.nonNull(cjDto.getBDraft()) && !cjDto.getBDraft() && isCjHaveDraftBI(cj)) {
            throw new RuntimeException("Не допускается публикация CJ. Публикация возможна, с опубликованными шагами BI");
        }

        if (Objects.nonNull(cjDto.getBusinessOwner()) && !userClient.userExists(cjDto.getBusinessOwner())) {
            log.warn("cj business owners not found. Id={}", cjDto.getBusinessOwner());
            throw new BadRequestException("Указан несуществующий пользователь в поле бизнес ответственный");
        }


        if (Objects.nonNull(cjDto.getTechOwners()) && !cjDto.getTechOwners().isEmpty()) {
            cjDto.setTechOwners(cjDto.getTechOwners().stream()
                    .distinct()
                    .collect(Collectors.toList()));
            if (cjDto.getTechOwners().size() != userClient.getUsersByIds(cjDto.getTechOwners()).size()) {
                throw new BadRequestException("Указан несуществующий пользователь в поле тех. ответственный");
            }
        }

        validateProductCjClassificationPatch(cjDto, cj);
        if (cjDto.getLink() != null) {
            validateLinks(cjDto.getLink());
        }

        boolean changed = false;
        boolean ownersChanged = false;
        boolean categoriesChanged = false;
        boolean linksChanged = false;

        if (cjDto.getName() != null && !cjDto.getName().equals(cj.getName())) {
            cj.setName(cjDto.getName());
            changed = true;
        }

        if (cjDto.isUserPortraitProvided()) {
            if (!Objects.equals(cjDto.getUserPortrait(), cj.getUserPortrait())) {
                cj.setUserPortrait(cjDto.getUserPortrait());
                changed = true;
            }
        }

        if (cjDto.isIdProductProvided()) {
            if (!Objects.equals(cjDto.getIdProduct(), cj.getIdProductExt())) {
                cj.setIdProductExt(cjDto.getIdProduct());
                changed = true;
            }
        }

        if (cjDto.getBDraft() != null && !cjDto.getBDraft().equals(cj.isBDraft())) {
            cj.setBDraft(cjDto.getBDraft());
            changed = true;
        }

        if (cjDto.getTags() != null) {
            Set<String> incoming = new HashSet<>(cjDto.getTags());
            Set<String> existing = cj.getTags().stream()
                    .map(tag -> tag.getName())
                    .collect(Collectors.toSet());
            if (!incoming.equals(existing)) {
                processTags(cj, cjDto.getTags());
                changed = true;
            }
        }

        if (cjDto.isBusinessOwnerProvided()) {
            if (!Objects.equals(cj.getIdBusinessOwner(), cjDto.getBusinessOwner())) {
                cj.setIdBusinessOwner(cjDto.getBusinessOwner());
                changed = true;
            }
        }

        if (cjDto.isTechOwnersProvided()) {
            syncTechOwners(cj.getId(), cjDto.getTechOwners());
            ownersChanged = true;
        }

        if (cjDto.isCjTypeProvided()) {
            Long typeId = cjDto.getCjType();
            if (typeId == null) {
                if (cj.getCjType() != null) {
                    cj.setCjType(null);
                    changed = true;
                }
            } else {
                CJType type = cjTypeRepository.findById(typeId)
                        .orElseThrow(() -> new BadRequestException(
                                "Значение типа/статуса с id = " + typeId + " не найдено"));
                if (!Objects.equals(
                        cj.getCjType() == null ? null : cj.getCjType().getId(),
                        typeId)) {
                    cj.setCjType(type);
                    changed = true;
                }
            }
        }

        if (cjDto.isCjStatusProvided()) {
            Long statusId = cjDto.getCjStatus();
            if (statusId == null) {
                if (cj.getCjStatus() != null) {
                    cj.setCjStatus(null);
                    changed = true;
                }
            } else {
                CJStatus status = cjStatusRepository.findById(statusId)
                        .orElseThrow(() -> new BadRequestException(
                                "Значение типа/статуса с id = " + statusId + " не найдено"));
                if (!Objects.equals(
                        cj.getCjStatus() == null ? null : cj.getCjStatus().getId(),
                        statusId)) {
                    cj.setCjStatus(status);
                    changed = true;
                }
            }
        }

        if (cjDto.isDateStartPlanProvided()) {
            Date newStart = toSqlDate(cjDto.getDateStartPlan());
            if (!Objects.equals(toLocalDate(cj.getDateStartPlan()), cjDto.getDateStartPlan())) {
                cj.setDateStartPlan(newStart);
                changed = true;
            }
        }

        if (cjDto.isDateEndPlanProvided()) {
            Date newEnd = toSqlDate(cjDto.getDateEndPlan());
            if (!Objects.equals(toLocalDate(cj.getDateEndPlan()), cjDto.getDateEndPlan())) {
                cj.setDateEndPlan(newEnd);
                changed = true;
            }
        }

        if (cjDto.isUserStoryProvided()) {
            if (!Objects.equals(cj.getUserStory(), cjDto.getUserStory())) {
                cj.setUserStory(cjDto.getUserStory());
                changed = true;
            }
        }

        if (cjDto.isCategoriesProvided()) {
            syncCategoriesWithAudit(cj.getId(), cjDto.getCategories(), null);
            categoriesChanged = true;
        }

        if (cjDto.getLink() != null) {
            replaceLinks(cj, cjDto.getLink());
            linksChanged = true;
        }

        if (!changed && !ownersChanged && !categoriesChanged && !linksChanged) {
            return buildCjResponseWithOwners(cj);
        }

        if (changed || categoriesChanged || linksChanged) {
            cj.setLastModifiedDate(new Date(System.currentTimeMillis()));
            cj = cjRepository.save(cj);
        }

        return buildCjResponseWithOwners(cj);
    }

    private void validateProductCjClassificationPatch(CJTagsDto dto, CJ cj) {
        LocalDate effectiveStart = dto.isDateStartPlanProvided()
                ? dto.getDateStartPlan()
                : toLocalDate(cj.getDateStartPlan());
        LocalDate effectiveEnd = dto.isDateEndPlanProvided()
                ? dto.getDateEndPlan()
                : toLocalDate(cj.getDateEndPlan());
        if (effectiveStart != null && effectiveEnd != null && effectiveEnd.isBefore(effectiveStart)) {
            throw new BadRequestException("Дата вывода из эксплуатации не может быть раньше даты ввода");
        }

        if (dto.isCjTypeProvided() && dto.getCjType() != null
                && !cjTypeRepository.existsById(dto.getCjType())) {
            throw new BadRequestException(
                    "Значение типа/статуса с id = " + dto.getCjType() + " не найдено");
        }
        if (dto.isCjStatusProvided() && dto.getCjStatus() != null
                && !cjStatusRepository.existsById(dto.getCjStatus())) {
            throw new BadRequestException(
                    "Значение типа/статуса с id = " + dto.getCjStatus() + " не найдено");
        }

        if (dto.isCategoriesProvided() && dto.getCategories() != null) {
            for (Long categoryId : new LinkedHashSet<>(dto.getCategories())) {
                if (categoryId == null) {
                    continue;
                }
                if (!cjCategoryRepository.existsByIdAndDeletedDateIsNull(categoryId)) {
                    throw new BadRequestException("Категория с id = " + categoryId + " не найдена");
                }
            }
        }
    }

    private void syncTechOwners(Long cjId, List<Long> techOwners) {
        if (techOwners == null) {
            return;
        }

        List<Long> desired = new ArrayList<>(new LinkedHashSet<>(techOwners)).stream()
                .filter(Objects::nonNull)
                .collect(Collectors.toList());

        if (desired.isEmpty()) {
            cjTechOwnerRepository.deleteAllByCj_Id(cjId);
            return;
        }

        List<CJTechOwner> existing = cjTechOwnerRepository.findAllByCj_Id(cjId);
        Set<Long> existingIds = existing.stream()
                .map(CJTechOwner::getIdUserProfile)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        List<CJTechOwner> toDelete = existing.stream()
                .filter(row -> row.getIdUserProfile() == null || !desired.contains(row.getIdUserProfile()))
                .collect(Collectors.toList());
        if (!toDelete.isEmpty()) {
            cjTechOwnerRepository.deleteAll(toDelete);
        }

        List<CJTechOwner> toAdd = desired.stream()
                .filter(id -> !existingIds.contains(id))
                .map(id -> CJTechOwner.builder()
                        .cj(CJ.builder().id(cjId).build())
                        .idUserProfile(id)
                        .build())
                .collect(Collectors.toList());
        if (!toAdd.isEmpty()) {
            cjTechOwnerRepository.saveAll(toAdd);
        }
    }

    private CjResponseDto buildCjResponseWithOwners(CJ cj) {
        CjResponseDto dto = modelMapper.map(cj, CjResponseDto.class);
        dto.setBusinessOwner(cj.getIdBusinessOwner());
        List<Long> techOwners = cjTechOwnerRepository.findAllByCj_Id(cj.getId()).stream()
                .map(CJTechOwner::getIdUserProfile)
                .filter(Objects::nonNull)
                .distinct()
                .collect(Collectors.toList());
        dto.setTechOwners(techOwners);
        fillClassificationOnResponse(dto, cj);
        return dto;
    }

    private void fillClassificationOnResponse(CjResponseDto dto, CJ cj) {
        dto.setCjType(toCjTypeDto(cj.getCjType()));
        dto.setCjStatus(toCjStatusDto(cj.getCjStatus()));
        dto.setDateStartPlan(toLocalDate(cj.getDateStartPlan()));
        dto.setDateEndPlan(toLocalDate(cj.getDateEndPlan()));
        dto.setUserStory(cj.getUserStory());
        dto.setCategories(loadCategories(cj.getId()));
    }

    @Transactional
    public void deleteCJbyId(CJ cj) {
        if (!cj.isBDraft()) {
            throw new RuntimeException("Не допускается удаление опубликованных CJ.");
        }
        List<CJStep> cjStepList = cjStepRepository.findAllByCjId(cj.getId());
        if (!cjStepList.isEmpty()) {
            List<Long> stepIds = cjStepList.stream()
                    .map(CJStep::getId)
                    .collect(Collectors.toList());
            biInCJStepRepository.deleteAllByCjStepIdIn(stepIds);
        }
        cjStepRepository.deleteAllByCjId(cj.getId());
        cj.setDeletedDate(new Date(System.currentTimeMillis()));
        cjRepository.save(cj);
    }

    public CJ getById(Long id) {
        return cjRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("CJ with id " + id + " does not exist"));
    }

    public CJFullDto getFullDtoById(Long id) {
        CJ cj = getAndValidateCJ(id);
        CJFullDto cjFullDto = modelMapper.map(cj, CJFullDto.class);
        List<CJStep> cjStepList = cjStepRepository.findAllByCjId(cjFullDto.getId());
        List<StepDto> stepDtos = cjStepList.stream().map(cjStep -> {
                    StepDto stepDto = modelMapper.map(cjStep, StepDto.class);
                    List<BIInCJStep> biInCJStepList = biInCJStepRepository.findAllByCjStepId(stepDto.getId());
                    if (!biInCJStepList.isEmpty()) {
                        List<BI> biList = biRepository.findAllByIdIn(cjStep.getId(), biInCJStepList.stream()
                                .map(BIInCJStep::getBiId).collect(Collectors.toList()));
                        stepDto.setBi(biMapper.biToBIDto(biList.stream().distinct().collect(Collectors.toList())));
                    }
                    return stepDto;
                }).sorted(Comparator.comparing(StepDto::getOrder))
                .collect(Collectors.toList());
        cjFullDto.setSteps(stepDtos);
        return cjFullDto;
    }

    public CJFullDtoV3 getFullDtoByIdV3(Long id) {
        log.info("getFullDtoByIdV3: начало, cjId={}", id);
        CJ cj = cjRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("CJ с id = " + id + " не найден"));
        if (cj.getDeletedDate() != null) {
            throw new NotFoundException("CJ с id = " + id + " не найден");
        }
        Long authorId = cj.getAuthorId();
        Long businessOwnerId = cj.getIdBusinessOwner();
        List<Long> techOwnerIds = cjTechOwnerRepository.findAllByCj_Id(id).stream()
                .map(CJTechOwner::getIdUserProfile)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        List<Long> idsToFetch = new ArrayList<>();
        if (authorId != null) {
            idsToFetch.add(authorId);
        }
        if (businessOwnerId != null) {
            idsToFetch.add(businessOwnerId);
        }
        idsToFetch.addAll(techOwnerIds);
        idsToFetch = idsToFetch.stream().filter(Objects::nonNull).distinct().collect(Collectors.toList());
        Map<Long, UserShortDto> usersById = new HashMap<>();
        if (!idsToFetch.isEmpty()) {
            log.info("getFullDtoByIdV3: загрузка пользователей, cjId={}, userIdsCount={}", id, idsToFetch.size());
            try {
                List<AuthUserDto> users = userClient.getUsersByIds(idsToFetch);
                if (users != null) {
                    usersById = users.stream()
                            .filter(Objects::nonNull)
                            .filter(u -> u.getId() != null)
                            .collect(Collectors.toMap(
                                    AuthUserDto::getId,
                                    u -> UserShortDto.builder()
                                            .id(u.getId())
                                            .fullName(u.getFullName())
                                            .email(u.getEmail())
                                            .build(),
                                    (a, b) -> a
                            ));
                }
            } catch (Exception e) {
                log.error("getFullDtoByIdV3: ошибка сервиса авторизации, cjId={}", id, e);
                String msg = "Ошибка сервиса авторизации:" + (e.getMessage() == null ? "" : e.getMessage());
                throw new AuthServiceException(msg, e);
            }
        }
        UserShortDto authorDto = authorId == null ? null : usersById.get(authorId);
        UserShortDto businessOwnerDto = businessOwnerId == null ? null : usersById.get(businessOwnerId);
        List<UserShortDto> techOwnerDtos = techOwnerIds.stream()
                .map(usersById::get)
                .collect(Collectors.toList());

        CJFullDtoV3 cjFullDtoV3 = modelMapper.map(cj, CJFullDtoV3.class);
        cjFullDtoV3.setAuthor(authorDto);
        cjFullDtoV3.setBusinessOwner(businessOwnerDto);
        cjFullDtoV3.setTechOwners(techOwnerDtos);
        cjFullDtoV3.setSteps(getAndConvertSteps(cjFullDtoV3.getId()));
        cjFullDtoV3.setProductId(cj.getIdProductExt());
        cjFullDtoV3.setLink(cj.getLinks()
                .stream()
                .map(link -> LinkDTO.builder().descr(link.getDescr()).url(link.getUrl()).build())
                .collect(Collectors.toList()));
        cjFullDtoV3.setCjType(toCjTypeDto(cj.getCjType()));
        cjFullDtoV3.setCjStatus(toCjStatusDto(cj.getCjStatus()));
        cjFullDtoV3.setDateStartPlan(toLocalDate(cj.getDateStartPlan()));
        cjFullDtoV3.setDateEndPlan(toLocalDate(cj.getDateEndPlan()));
        cjFullDtoV3.setUserStory(cj.getUserStory());
        cjFullDtoV3.setCategories(loadCategories(id));
        cjFullDtoV3.setCriteria(loadCriteriaValues(id));
        biStepImplementationsService.enrich(cjFullDtoV3);
        int biCount = cjFullDtoV3.getSteps() == null ? 0 : cjFullDtoV3.getSteps().stream()
                .mapToInt(step -> step.getBi() == null ? 0 : step.getBi().size())
                .sum();
        log.info("getFullDtoByIdV3: завершён, cjId={}, stepsCount={}, biCount={}",
                id, cjFullDtoV3.getSteps() == null ? 0 : cjFullDtoV3.getSteps().size(), biCount);
        return cjFullDtoV3;
    }

    private CJ getAndValidateCJ(Long id) {
        CJ cj = getById(id);
        if (cj.getDeletedDate() != null) {
            throw new NotFoundException("CJ with id " + id + " does not exist");
        }
        return cj;
    }

    private List<StepDtoV3> getAndConvertSteps(Long cjId) {
        List<CJStep> cjStepList = cjStepRepository.findAllByCjId(cjId);
        log.info("getAndConvertSteps: cjId={}, cjStepsCount={}", cjId, cjStepList.size());
        return cjStepList.stream()
                .map(this::convertToStepDto)
                .sorted(Comparator.comparing(StepDtoV3::getOrder))
                .collect(Collectors.toList());
    }

    private StepDtoV3 convertToStepDto(CJStep cjStep) {
        StepDtoV3 stepDtoV3 = modelMapper.map(cjStep, StepDtoV3.class);
        stepDtoV3.setOrderTree(resolveOrderTree(cjStep.getOrderTree(), cjStep.getOrder()));
        List<BIInCJStep> biInCJStepList = biInCJStepRepository.findAllByCjStepId(stepDtoV3.getId());
        log.info("convertToStepDto: cjStepId={}, orderTree={}, biInCjStepCount={}",
                cjStep.getId(), stepDtoV3.getOrderTree(), biInCJStepList.size());
        if (!biInCJStepList.isEmpty()) {
            List<Long> biIds = biInCJStepList.stream()
                    .map(BIInCJStep::getBiId)
                    .filter(Objects::nonNull)
                    .collect(Collectors.toList());
            Map<Long, String> orderTreeByBiId = new HashMap<>();
            for (BIInCJStep link : biInCJStepList) {
                if (link.getBiId() == null) {
                    continue;
                }
                orderTreeByBiId.putIfAbsent(link.getBiId(),
                        resolveOrderTree(link.getOrderTree(), link.getOrder()));
            }
            List<BI> biList = biRepository.findAllByIdIn(cjStep.getId(), biIds).stream()
                    .distinct()
                    .collect(Collectors.toList());
            stepDtoV3.setBi(biMapper.biToBIDtoV3(biList, orderTreeByBiId));
        }
        return stepDtoV3;
    }

    private static String resolveOrderTree(String orderTree, Number order) {
        if (orderTree != null) {
            return orderTree;
        }
        return order != null ? String.valueOf(order) : null;
    }

    public List<CjResponseDto> getAll(Long idProduct, String sample, String search, Long userId) {
        List<CJ> result;
        if ("PUBLIC".equals(sample)) {
            result = cjRepository.findAllByNameContainsIgnoreCase(search).stream().filter(cj -> !cj.isBDraft()).collect(Collectors.toList());
        } else if ("DRAFT".equals(sample)) {
            result = cjRepository.findAllByNameContainsIgnoreCase(search).stream().filter(CJ::isBDraft).collect(Collectors.toList());
        } else {
            result = cjRepository.findAllByNameContainsIgnoreCase(search);
        }
        if (idProduct != null) {
            result = result.stream().filter(cj -> Objects.equals(cj.getIdProductExt(), idProduct)).collect(Collectors.toList());
        }
        return result.stream()
                .filter(cj -> cj.getDeletedDate() == null)
                .map(cj -> {
                    return modelMapper.map(cj, CjResponseDto.class);
                })
                .collect(Collectors.toList());
    }

    public List<CjResponseDtoV2> getAllv2(Long idProduct, String sample, String search) {
        List<CJ> result = findForListBySearch(search);
        switch (sample) {
            case "PUBLIC":
                result = result.stream().filter(cj -> !cj.isBDraft()).collect(Collectors.toList());
                break;
            case "DRAFT":
                result = result.stream().filter(CJ::isBDraft).collect(Collectors.toList());
                break;
            default:
                break;
        }
        if (idProduct != null) {
            result = result.stream().filter(cj -> Objects.equals(cj.getIdProductExt(), idProduct)).collect(Collectors.toList());
        }
        return result.stream()
                .filter(cj -> cj.getDeletedDate() == null)
                .map(cj -> modelMapper.map(cj, CjResponseDtoV2.class))
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public CjPageDto getAllv3(Long idProduct, String sample, String search, Boolean bpmn, Boolean hasDashboard,
                              List<String> tags, List<Long> categories, String criticality,
                              String limitRaw, String offsetRaw) {
        Integer limit = parseLimit(limitRaw);
        int offset = parseOffset(offsetRaw);
        CriticalityFilter criticalityFilter = parseCriticalityFilter(criticality);
        List<CJ> selected = selectV3(idProduct, sample, search, bpmn, hasDashboard, tags, categories, criticalityFilter);
        List<CJ> page = slice(selected, limit, offset);
        List<CjResponseDtoV2> items = page.stream()
                .map(this::toListItemV2)
                .collect(Collectors.toList());
        return new CjPageDto(selected.size(), items);
    }

    private CjResponseDtoV2 toListItemV2(CJ cj) {
        CjResponseDtoV2 dto = modelMapper.map(cj, CjResponseDtoV2.class);
        dto.setCjType(toCjTypeDto(cj.getCjType()));
        dto.setCjStatus(toCjStatusDto(cj.getCjStatus()));
        dto.setDateStartPlan(toLocalDate(cj.getDateStartPlan()));
        dto.setDateEndPlan(toLocalDate(cj.getDateEndPlan()));
        dto.setUserStory(cj.getUserStory());
        dto.setCategories(loadCategories(cj.getId()));
        dto.setCriteria(loadCriteriaListItems(cj.getId()));
        return dto;
    }

    private static CjTypeDto toCjTypeDto(CJType type) {
        if (type == null) {
            return null;
        }
        return new CjTypeDto(type.getId(), type.getCode(), type.getName());
    }

    private static CjStatusDto toCjStatusDto(CJStatus status) {
        if (status == null) {
            return null;
        }
        return new CjStatusDto(status.getId(), status.getCode(), status.getName());
    }

    private List<CJ> selectV3(Long idProduct, String sample, String search, Boolean bpmn,
                              Boolean hasDashboard, List<String> tags, List<Long> categories,
                              CriticalityFilter criticalityFilter) {
        List<CJ> found = findForListBySearch(search);
        if ("PUBLIC".equals(sample)) {
            found = found.stream().filter(cj -> !cj.isBDraft()).collect(Collectors.toList());
        } else if ("DRAFT".equals(sample)) {
            found = found.stream().filter(CJ::isBDraft).collect(Collectors.toList());
        }
        Set<String> tagFilter = normalizeTagFilter(tags);
        Set<Long> categoryCjIds = resolveCategoryCjIds(categories);
        Set<Long> criticalityCjIds = resolveCriticalityCjIds(criticalityFilter);
        return found.stream()
                .filter(cj -> idProduct == null || Objects.equals(cj.getIdProductExt(), idProduct))
                .filter(cj -> cj.getDeletedDate() == null)
                .filter(cj -> matchesBpmn(cj, bpmn))
                .filter(cj -> matchesHasDashboard(cj, hasDashboard))
                .filter(cj -> matchesTags(cj, tagFilter))
                .filter(cj -> matchesCategories(cj, categoryCjIds))
                .filter(cj -> matchesCriticality(cj, criticalityFilter, criticalityCjIds))
                .sorted(Comparator.comparing(CJ::getId).reversed())
                .collect(Collectors.toList());
    }

    private static Set<String> normalizeTagFilter(List<String> tags) {
        if (tags == null || tags.isEmpty()) {
            return Set.of();
        }
        return tags.stream()
                .filter(Objects::nonNull)
                .filter(tag -> !tag.isEmpty())
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    private Set<Long> resolveCategoryCjIds(List<Long> categories) {
        if (categories == null || categories.isEmpty()) {
            return null;
        }
        List<Long> requested = categories.stream()
                .filter(Objects::nonNull)
                .distinct()
                .collect(Collectors.toList());
        if (requested.isEmpty()) {
            return null;
        }
        Set<Long> intersection = null;
        for (Long categoryId : requested) {
            Set<Long> expanded = expandCategorySubtree(List.of(categoryId));
            if (expanded.isEmpty()) {
                return Set.of();
            }
            Set<Long> cjIds = new HashSet<>(cjCategoryRelationRepository.findCjIdsByCategoryIdIn(expanded));
            if (intersection == null) {
                intersection = cjIds;
            } else {
                intersection.retainAll(cjIds);
            }
            if (intersection.isEmpty()) {
                return Set.of();
            }
        }
        return intersection == null ? Set.of() : intersection;
    }

    private Set<Long> expandCategorySubtree(List<Long> categoryIds) {
        Set<Long> expanded = new LinkedHashSet<>();
        ArrayDeque<Long> queue = new ArrayDeque<>();
        for (Long id : categoryIds) {
            if (id != null && expanded.add(id)) {
                queue.add(id);
            }
        }
        while (!queue.isEmpty()) {
            Long parentId = queue.poll();
            List<Long> children = cjCategoryRepository.findActiveIdsByParentId(parentId);
            if (children == null) {
                continue;
            }
            for (Long childId : children) {
                if (childId != null && expanded.add(childId)) {
                    queue.add(childId);
                }
            }
        }
        return expanded;
    }

    private List<CjCategoryDto> loadCategories(Long cjId) {
        List<CJCategory> categories = cjCategoryRepository.findAllByCjIdOrderByIdAsc(cjId);
        if (categories == null || categories.isEmpty()) {
            return new ArrayList<>();
        }
        return categories.stream()
                .map(category -> new CjCategoryDto(category.getId(), category.getName(), category.getParentId()))
                .collect(Collectors.toList());
    }

    private List<CjCriteriaValueCardDto> loadCriteriaValues(Long cjId) {
        List<CJCriteriaValue> values = cjCriteriaValueRepository.findByCjIdOrderByCriteriaIdAsc(cjId);
        if (values == null || values.isEmpty()) {
            return new ArrayList<>();
        }
        Map<Integer, CJCriteria> criteriaById = loadCriteriaByIds(values);
        List<CjCriteriaValueCardDto> result = new ArrayList<>();
        for (CJCriteriaValue value : values) {
            CJCriteria criteria = criteriaById.get(value.getCriteriaId());
            if (criteria == null) {
                continue;
            }
            result.add(CjCriteriaValueCardDto.builder()
                    .id(criteria.getId())
                    .name(criteria.getName())
                    .description(criteria.getDescription())
                    .value(value.getValue())
                    .grade(value.getGrade() == null ? null : value.getGrade().intValue())
                    .comment(value.getComment())
                    .details(value.getDetails())
                    .evaluatedBy(value.getEvaluatedBy())
                    .evaluatedAt(value.getEvaluatedAt())
                    .build());
        }
        return result;
    }

    private List<CjCriteriaListItemDto> loadCriteriaListItems(Long cjId) {
        List<CJCriteriaValue> values = cjCriteriaValueRepository.findByCjIdOrderByCriteriaIdAsc(cjId);
        if (values == null || values.isEmpty()) {
            return new ArrayList<>();
        }
        Map<Integer, CJCriteria> criteriaById = loadCriteriaByIds(values);
        List<CjCriteriaListItemDto> result = new ArrayList<>();
        for (CJCriteriaValue value : values) {
            CJCriteria criteria = criteriaById.get(value.getCriteriaId());
            if (criteria == null) {
                continue;
            }
            result.add(CjCriteriaListItemDto.builder()
                    .id(criteria.getId())
                    .name(criteria.getName())
                    .description(criteria.getDescription())
                    .value(value.getValue())
                    .grade(value.getGrade() == null ? null : value.getGrade().intValue())
                    .build());
        }
        return result;
    }

    private Map<Integer, CJCriteria> loadCriteriaByIds(List<CJCriteriaValue> values) {
        Set<Integer> criteriaIds = values.stream()
                .map(CJCriteriaValue::getCriteriaId)
                .filter(Objects::nonNull)
                .collect(Collectors.toCollection(LinkedHashSet::new));
        if (criteriaIds.isEmpty()) {
            return Map.of();
        }
        return cjCriteriaRepository.findAllById(criteriaIds).stream()
                .filter(Objects::nonNull)
                .collect(Collectors.toMap(CJCriteria::getId, c -> c, (a, b) -> a));
    }

    private CriticalityFilter parseCriticalityFilter(String criticalityRaw) {
        if (criticalityRaw == null || criticalityRaw.isBlank()) {
            return CriticalityFilter.absent();
        }
        List<String> tokens = Arrays.stream(criticalityRaw.split(","))
                .map(String::trim)
                .filter(token -> !token.isEmpty())
                .collect(Collectors.toList());
        if (tokens.isEmpty()) {
            return CriticalityFilter.absent();
        }

        CJCriteria criticality = cjCriteriaRepository.findByNameIgnoreCase("criticality")
                .orElseThrow(() -> new BadRequestException("Критерий criticality не найден"));
        Integer interval = criticality.getInterval();
        if (interval == null) {
            throw new BadRequestException("У критерия не задан interval");
        }

        boolean hasNone = tokens.stream().anyMatch(token -> "none".equalsIgnoreCase(token));
        if (hasNone) {
            if (tokens.size() > 1) {
                throw new BadRequestException(
                        "Параметр criticality: none нельзя комбинировать со значениями grade");
            }
            return CriticalityFilter.none(criticality.getId());
        }

        Set<Short> grades = new LinkedHashSet<>();
        for (String token : tokens) {
            int grade;
            try {
                grade = Integer.parseInt(token);
            } catch (NumberFormatException e) {
                throw new BadRequestException(
                        "Значение критичности должно быть из диапазона 1–" + interval);
            }
            if (grade < 1 || grade > interval) {
                throw new BadRequestException(
                        "Значение критичности должно быть из диапазона 1–" + interval);
            }
            grades.add((short) grade);
        }
        return CriticalityFilter.grades(criticality.getId(), grades);
    }

    private Set<Long> resolveCriticalityCjIds(CriticalityFilter filter) {
        if (filter == null || filter.mode == CriticalityFilter.Mode.ABSENT) {
            return null;
        }
        if (filter.mode == CriticalityFilter.Mode.NONE) {
            List<Long> evaluated = cjCriteriaValueRepository.findCjIdsByCriteriaId(filter.criteriaId);
            return evaluated == null ? Set.of() : new HashSet<>(evaluated);
        }
        List<Long> matched = cjCriteriaValueRepository.findCjIdsByCriteriaIdAndGradeIn(
                filter.criteriaId, filter.grades);
        return matched == null ? Set.of() : new HashSet<>(matched);
    }

    private static boolean matchesCriticality(CJ cj, CriticalityFilter filter, Set<Long> criticalityCjIds) {
        if (filter == null || filter.mode == CriticalityFilter.Mode.ABSENT) {
            return true;
        }
        boolean hasEvaluation = criticalityCjIds != null && criticalityCjIds.contains(cj.getId());
        if (filter.mode == CriticalityFilter.Mode.NONE) {
            return !hasEvaluation;
        }
        return hasEvaluation;
    }

    private static final class CriticalityFilter {
        private enum Mode { ABSENT, NONE, GRADES }

        private final Mode mode;
        private final Integer criteriaId;
        private final Set<Short> grades;

        private CriticalityFilter(Mode mode, Integer criteriaId, Set<Short> grades) {
            this.mode = mode;
            this.criteriaId = criteriaId;
            this.grades = grades;
        }

        private static CriticalityFilter absent() {
            return new CriticalityFilter(Mode.ABSENT, null, Set.of());
        }

        private static CriticalityFilter none(Integer criteriaId) {
            return new CriticalityFilter(Mode.NONE, criteriaId, Set.of());
        }

        private static CriticalityFilter grades(Integer criteriaId, Set<Short> grades) {
            return new CriticalityFilter(Mode.GRADES, criteriaId, grades);
        }
    }

    private static boolean matchesBpmn(CJ cj, Boolean bpmn) {
        if (bpmn == null) {
            return true;
        }
        return bpmn.equals(Boolean.TRUE.equals(cj.getBpmn()));
    }

    private static boolean matchesHasDashboard(CJ cj, Boolean hasDashboard) {
        if (!Boolean.TRUE.equals(hasDashboard)) {
            return true;
        }
        String link = cj.getDashboardLink();
        return link != null && !link.isBlank();
    }

    private static boolean matchesTags(CJ cj, Set<String> tagFilter) {
        if (tagFilter.isEmpty()) {
            return true;
        }
        Set<CJTag> cjTags = cj.getTags();
        if (cjTags == null || cjTags.isEmpty()) {
            return false;
        }
        return cjTags.stream()
                .map(CJTag::getName)
                .anyMatch(tagFilter::contains);
    }

    private static boolean matchesCategories(CJ cj, Set<Long> categoryCjIds) {
        if (categoryCjIds == null) {
            return true;
        }
        return cj.getId() != null && categoryCjIds.contains(cj.getId());
    }

    private List<CJ> slice(List<CJ> selected, Integer limit, int offset) {
        if (offset >= selected.size()) {
            return List.of();
        }
        int to = limit == null
                ? selected.size()
                : (int) Math.min(selected.size(), (long) offset + limit);
        return new ArrayList<>(selected.subList(offset, to));
    }

    private Integer parseLimit(String raw) {
        if (raw == null) {
            return null;
        }
        int value = parseWholeNumber(raw, "limit должен быть целым числом от 1");
        if (value < 1) {
            throw new BadRequestException("limit должен быть целым числом от 1");
        }
        return value;
    }

    private int parseOffset(String raw) {
        if (raw == null) {
            return 0;
        }
        int value = parseWholeNumber(raw, "offset должен быть целым числом от 0");
        if (value < 0) {
            throw new BadRequestException("offset должен быть целым числом от 0");
        }
        return value;
    }

    private int parseWholeNumber(String raw, String message) {
        String value = raw.trim();
        if (!value.matches("[+-]?\\d+")) {
            throw new BadRequestException(message);
        }
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            throw new BadRequestException(message);
        }
    }

    private List<CJ> findForListBySearch(String search) {
        String trimmed = search == null ? "" : search.trim();
        if (trimmed.isEmpty()) {
            return cjRepository.findAllByNameContainsIgnoreCase("");
        }
        String pattern = "%" + escapeLikePattern(trimmed) + "%";
        return cjRepository.findAllBySearchPattern(pattern);
    }

    private static String escapeLikePattern(String value) {
        return value
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
    }

    private boolean isCjHaveDraftBI(CJ cj) {
        return cjStepRepository.countByBiIdAndDraft(cj.getId()) > 0L;
    }

    public void savingLink(Long id, DashboardLinkDTO dashboardLinkDTO) {
        if(dashboardLinkDTO.getDashboardLink()==null || dashboardLinkDTO.getDashboardLink().isEmpty()){
            throw new BadRequestException("The dashboardLink field cannot be empty.");
        }
        CJ cj =  cjRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("CJ with id " + id + " does not exist"));
        cj.setDashboardLink(dashboardLinkDTO.getDashboardLink());
        cjRepository.save(cj);
    }

    @Transactional(readOnly = true)
    public List<String> getAllTagNames() {
        return cjTagRepository.findAllDistinctNames();
    }
}
