/*
 * Copyright (c) 2024 PJSC VimpelCom
 */

package ru.beeline.cxbackend.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.beeline.cxbackend.domain.cj.CJCriteria;
import ru.beeline.cxbackend.dto.CjCriteriaDto;
import ru.beeline.cxbackend.exception.BadRequestException;
import ru.beeline.cxbackend.exception.NotFoundException;
import ru.beeline.cxbackend.repository.CJCriteriaRepository;
import ru.beeline.cxbackend.repository.CJCriteriaValueRepository;

import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class CJCriteriaService {

    private static final Set<String> ALLOWED_TYPES = Set.of("continuous", "evaluative", "discrete");

    private final CJCriteriaRepository criteriaRepository;
    private final CJCriteriaValueRepository criteriaValueRepository;

    @Transactional(readOnly = true)
    public List<CjCriteriaDto> list() {
        List<CjCriteriaDto> criteria = criteriaRepository.findAllByOrderByIdAsc().stream()
                .map(this::toDto)
                .collect(Collectors.toList());
        log.info("Список критериев CJ: всего={}", criteria.size());
        return criteria;
    }

    @Transactional
    public CjCriteriaDto upsert(CjCriteriaDto body) {
        validate(body);
        String name = body.getName().trim();
        String type = body.getType().trim().toLowerCase(Locale.ROOT);
        String description = body.getDescription().trim();
        String minDesc = body.getMinDesc().trim();
        String maxDesc = body.getMaxDesc().trim();
        Integer interval = body.getInterval();
        Integer threshold = body.getThreshold();
        Boolean revers = body.getRevers();

        CJCriteria entity = criteriaRepository.findByNameIgnoreCase(name).orElse(null);
        if (entity == null) {
            log.info("Создание критерия CJ: name={}, type={}, interval={}", name, type, interval);
            entity = CJCriteria.builder()
                    .name(name)
                    .description(description)
                    .type(type)
                    .interval(interval)
                    .threshold(threshold)
                    .revers(revers)
                    .minDesc(minDesc)
                    .maxDesc(maxDesc)
                    .build();
        } else {
            log.info("Обновление критерия CJ: id={}, name={}, type={}, interval={}",
                    entity.getId(), entity.getName(), type, interval);
            entity.setDescription(description);
            entity.setType(type);
            entity.setInterval(interval);
            entity.setThreshold(threshold);
            entity.setRevers(revers);
            entity.setMinDesc(minDesc);
            entity.setMaxDesc(maxDesc);
        }

        CJCriteria saved = criteriaRepository.save(entity);
        log.info("Критерий CJ сохранён: id={}, name={}", saved.getId(), saved.getName());
        return toDto(saved);
    }

    @Transactional
    public void delete(Integer id) {
        if (!criteriaRepository.existsById(id)) {
            throw new NotFoundException("Критерий с id = " + id + " не найден");
        }
        log.info("Удаление критерия CJ: id={}", id);
        List<Long> cjIds = criteriaValueRepository.findCjIdsByCriteriaId(id);
        if (cjIds != null && !cjIds.isEmpty()) {
            String ids = cjIds.stream().map(String::valueOf).collect(Collectors.joining(", "));
            throw new BadRequestException("Значение используется: критерий оценён в CJ: (" + ids + ")");
        }
        criteriaRepository.deleteById(id);
        log.info("Критерий CJ удалён: id={}", id);
    }

    private void validate(CjCriteriaDto body) {
        if (body == null
                || isBlank(body.getName())
                || isBlank(body.getDescription())
                || isBlank(body.getType())
                || body.getInterval() == null
                || body.getRevers() == null
                || isBlank(body.getMinDesc())
                || isBlank(body.getMaxDesc())) {
            throw new BadRequestException("Тело запроса невалидно: обязательные поля отсутствуют или пустые");
        }
        String type = body.getType().trim().toLowerCase(Locale.ROOT);
        if (!ALLOWED_TYPES.contains(type)) {
            throw new BadRequestException("Тип метрики должен быть continuous, evaluative или discrete");
        }
        if (body.getInterval() < 1) {
            throw new BadRequestException("interval должен быть не меньше 1");
        }
    }

    private CjCriteriaDto toDto(CJCriteria item) {
        return new CjCriteriaDto(
                item.getId(),
                item.getName(),
                item.getDescription(),
                item.getType(),
                item.getInterval(),
                item.getThreshold(),
                item.getRevers(),
                item.getMinDesc(),
                item.getMaxDesc());
    }

    private boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }
}
