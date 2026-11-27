/*
 * Copyright (c) 2024 PJSC VimpelCom
 */

package ru.beeline.cxbackend.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.beeline.cxbackend.client.UserClient;
import ru.beeline.cxbackend.domain.cj.CJ;
import ru.beeline.cxbackend.domain.cj.CJCriteria;
import ru.beeline.cxbackend.domain.cj.CJCriteriaValue;
import ru.beeline.cxbackend.dto.CjCriteriaEvaluationRequestDto;
import ru.beeline.cxbackend.dto.CjCriteriaEvaluationResponseDto;
import ru.beeline.cxbackend.dto.UserInfoDto;
import ru.beeline.cxbackend.exception.BadRequestException;
import ru.beeline.cxbackend.exception.ForbiddenException;
import ru.beeline.cxbackend.exception.NotFoundException;
import ru.beeline.cxbackend.repository.CJCriteriaRepository;
import ru.beeline.cxbackend.repository.CJCriteriaValueRepository;
import ru.beeline.cxbackend.repository.CJRepository;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class CJCriteriaEvaluationService {

    private static final BigDecimal VALUE_MIN = new BigDecimal("0.00");
    private static final BigDecimal VALUE_MAX = new BigDecimal("5.00");
    private static final int DETAILS_MAX_BYTES = 16 * 1024;
    private static final String ADMINISTRATOR_ROLE = "ADMINISTRATOR";
    private static final String FORBIDDEN_MESSAGE =
            "Оценивать критичность может только бизнес-владелец сценария";

    private final CJRepository cjRepository;
    private final CJCriteriaRepository criteriaRepository;
    private final CJCriteriaValueRepository criteriaValueRepository;
    private final UserClient userClient;
    private final ObjectMapper objectMapper;

    /**
     * Доступ: бизнес-владелец CJ ({@code id_business_owner}) или ADMINISTRATOR
     * (роль из fdm-auth по user-id). Gateway {@code user-roles} не использует.
     */
    @Transactional
    public CjCriteriaEvaluationResponseDto evaluate(Long cjId,
                                                    Integer criterionId,
                                                    CjCriteriaEvaluationRequestDto body,
                                                    Long userId) {
        CJ cj = cjRepository.findById(cjId)
                .orElseThrow(() -> new NotFoundException("CJ с id = " + cjId + " не найден"));
        assertCanEvaluate(cj, userId);

        CJCriteria criteria = criteriaRepository.findById(criterionId)
                .orElseThrow(() -> new NotFoundException("Критерий с id = " + criterionId + " не найден"));

        validateBody(body, criteria);

        Date now = new Date();
        CJCriteriaValue entity = criteriaValueRepository.findByCjIdAndCriteriaId(cjId, criterionId)
                .orElseGet(CJCriteriaValue::new);
        boolean created = entity.getId() == null;
        entity.setCjId(cjId);
        entity.setCriteriaId(criterionId);
        entity.setValue(body.getValue());
        entity.setGrade(body.getGrade().shortValue());
        entity.setComment(body.getComment());
        entity.setDetails(body.getDetails());
        entity.setEvaluatedBy(userId);
        entity.setEvaluatedAt(now);

        CJCriteriaValue saved = criteriaValueRepository.save(entity);
        log.info("Оценка критерия CJ {}: cjId={}, criterionId={}, value={}, grade={}, evaluatedBy={}",
                created ? "создана" : "обновлена",
                cjId, criterionId, saved.getValue(), saved.getGrade(), userId);

        return toResponse(criteria, saved);
    }

    private void assertCanEvaluate(CJ cj, Long userId) {
        if (userId != null && userId.equals(cj.getIdBusinessOwner())) {
            return;
        }
        if (isAdministrator(userId)) {
            return;
        }
        throw new ForbiddenException(FORBIDDEN_MESSAGE);
    }

    private boolean isAdministrator(Long userId) {
        if (userId == null) {
            return false;
        }
        try {
            UserInfoDto info = userClient.getUserInfo(userId);
            List<String> roles = info != null ? info.getRoles() : null;
            return roles != null && roles.stream()
                    .filter(role -> role != null && !role.isBlank())
                    .anyMatch(role -> ADMINISTRATOR_ROLE.equalsIgnoreCase(role.trim()));
        } catch (Exception e) {
            log.warn("Не удалось получить роли пользователя userId={}: {}", userId, e.getMessage());
            return false;
        }
    }

    private void validateBody(CjCriteriaEvaluationRequestDto body, CJCriteria criteria) {
        if (body == null || body.getValue() == null || body.getGrade() == null) {
            throw new BadRequestException("Тело запроса невалидно: обязательные поля отсутствуют или пустые");
        }
        BigDecimal value = body.getValue();
        if (value.compareTo(VALUE_MIN) < 0 || value.compareTo(VALUE_MAX) > 0) {
            throw new BadRequestException("Значение коэффициента должно быть в диапазоне 0.00–5.00");
        }

        Integer interval = criteria.getInterval();
        if (interval == null) {
            throw new BadRequestException("У критерия не задан interval");
        }
        int grade = body.getGrade();
        if (grade < 1 || grade > interval) {
            throw new BadRequestException("Значение критерия должно быть в диапазоне 1–" + interval);
        }

        validateDetailsSize(body.getDetails());
    }

    private void validateDetailsSize(JsonNode details) {
        if (details == null || details.isNull()) {
            return;
        }
        try {
            int size = objectMapper.writeValueAsString(details).getBytes(StandardCharsets.UTF_8).length;
            if (size > DETAILS_MAX_BYTES) {
                throw new BadRequestException("Размер details не должен превышать 16 КБ");
            }
        } catch (JsonProcessingException e) {
            throw new BadRequestException("Некорректный формат details");
        }
    }

    private CjCriteriaEvaluationResponseDto toResponse(CJCriteria criteria, CJCriteriaValue value) {
        return new CjCriteriaEvaluationResponseDto(
                new CjCriteriaEvaluationResponseDto.CriterionRef(
                        criteria.getId(),
                        criteria.getName(),
                        criteria.getDescription()),
                value.getValue(),
                value.getGrade() == null ? null : value.getGrade().intValue(),
                value.getComment(),
                value.getEvaluatedBy(),
                value.getEvaluatedAt());
    }
}
