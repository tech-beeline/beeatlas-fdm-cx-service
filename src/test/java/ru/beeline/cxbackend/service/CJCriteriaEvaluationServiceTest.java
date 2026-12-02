/*
 * Copyright (c) 2024 PJSC VimpelCom
 */

package ru.beeline.cxbackend.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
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
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CJCriteriaEvaluationServiceTest {

    private static final String FORBIDDEN_MESSAGE =
            "Оценивать критичность может только бизнес-владелец сценария";

    @Mock
    private CJRepository cjRepository;

    @Mock
    private CJCriteriaRepository criteriaRepository;

    @Mock
    private CJCriteriaValueRepository criteriaValueRepository;

    @Mock
    private UserClient userClient;

    @Spy
    private ObjectMapper objectMapper = new ObjectMapper();

    @InjectMocks
    private CJCriteriaEvaluationService service;

    @Test
    void evaluate_createsNewValue_asBusinessOwner() {
        when(cjRepository.findById(10L)).thenReturn(Optional.of(cj(10L, 740955L)));
        when(criteriaRepository.findById(1)).thenReturn(Optional.of(criteria(1, 4)));
        when(criteriaValueRepository.findByCjIdAndCriteriaId(10L, 1)).thenReturn(Optional.empty());
        when(criteriaValueRepository.save(any())).thenAnswer(invocation -> {
            CJCriteriaValue entity = invocation.getArgument(0);
            entity.setId(100L);
            return entity;
        });

        CjCriteriaEvaluationResponseDto result = service.evaluate(
                10L, 1, request(new BigDecimal("3.52"), 3), 740955L);

        assertThat(result.getCriterion().getId()).isEqualTo(1);
        assertThat(result.getCriterion().getName()).isEqualTo("criticality");
        assertThat(result.getValue()).isEqualByComparingTo("3.52");
        assertThat(result.getGrade()).isEqualTo(3);
        assertThat(result.getComment()).isEqualTo("Оценка по методике E2E Criticality Calculator");
        assertThat(result.getEvaluatedBy()).isEqualTo(740955L);
        assertThat(result.getEvaluatedAt()).isNotNull();
        verify(userClient, never()).getUserInfo(any());

        ArgumentCaptor<CJCriteriaValue> captor = ArgumentCaptor.forClass(CJCriteriaValue.class);
        verify(criteriaValueRepository).save(captor.capture());
        assertThat(captor.getValue().getCjId()).isEqualTo(10L);
        assertThat(captor.getValue().getCriteriaId()).isEqualTo(1);
        assertThat(captor.getValue().getGrade()).isEqualTo((short) 3);
    }

    @Test
    void evaluate_allowsAdministratorWhoIsNotOwner() {
        when(cjRepository.findById(10L)).thenReturn(Optional.of(cj(10L, 100L)));
        when(userClient.getUserInfo(999L)).thenReturn(UserInfoDto.builder()
                .roles(List.of("ADMINISTRATOR"))
                .build());
        when(criteriaRepository.findById(1)).thenReturn(Optional.of(criteria(1, 4)));
        when(criteriaValueRepository.findByCjIdAndCriteriaId(10L, 1)).thenReturn(Optional.empty());
        when(criteriaValueRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        CjCriteriaEvaluationResponseDto result = service.evaluate(
                10L, 1, request(new BigDecimal("2.00"), 2), 999L);

        assertThat(result.getGrade()).isEqualTo(2);
        assertThat(result.getEvaluatedBy()).isEqualTo(999L);
        verify(userClient).getUserInfo(999L);
    }

    @Test
    void evaluate_nonOwnerWithoutAdmin_returns403() {
        when(cjRepository.findById(10L)).thenReturn(Optional.of(cj(10L, 100L)));
        when(userClient.getUserInfo(555L)).thenReturn(UserInfoDto.builder()
                .roles(List.of("CX_SPECIALIST"))
                .build());

        assertThatThrownBy(() -> service.evaluate(10L, 1, request(new BigDecimal("1.00"), 1), 555L))
                .isInstanceOf(ForbiddenException.class)
                .hasMessage(FORBIDDEN_MESSAGE);
        verify(criteriaValueRepository, never()).save(any());
        verify(criteriaRepository, never()).findById(any());
    }

    @Test
    void evaluate_authUnavailableForNonOwner_returns403() {
        when(cjRepository.findById(10L)).thenReturn(Optional.of(cj(10L, 100L)));
        when(userClient.getUserInfo(555L)).thenThrow(new RuntimeException("auth down"));

        assertThatThrownBy(() -> service.evaluate(10L, 1, request(new BigDecimal("1.00"), 1), 555L))
                .isInstanceOf(ForbiddenException.class)
                .hasMessage(FORBIDDEN_MESSAGE);
        verify(criteriaValueRepository, never()).save(any());
    }

    @Test
    void evaluate_updatesExisting() {
        CJCriteriaValue existing = new CJCriteriaValue();
        existing.setId(5L);
        existing.setCjId(10L);
        existing.setCriteriaId(1);
        existing.setValue(new BigDecimal("1.00"));
        existing.setGrade((short) 1);

        when(cjRepository.findById(10L)).thenReturn(Optional.of(cj(10L, 999L)));
        when(criteriaRepository.findById(1)).thenReturn(Optional.of(criteria(1, 4)));
        when(criteriaValueRepository.findByCjIdAndCriteriaId(10L, 1)).thenReturn(Optional.of(existing));
        when(criteriaValueRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        CjCriteriaEvaluationResponseDto result = service.evaluate(
                10L, 1, request(new BigDecimal("4.10"), 4), 999L);

        assertThat(result.getGrade()).isEqualTo(4);
        assertThat(result.getValue()).isEqualByComparingTo("4.10");
        assertThat(result.getEvaluatedBy()).isEqualTo(999L);
        assertThat(existing.getGrade()).isEqualTo((short) 4);
    }

    @Test
    void evaluate_missingCj_returns404() {
        when(cjRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.evaluate(99L, 1, request(new BigDecimal("1.00"), 1), 1L))
                .isInstanceOf(NotFoundException.class)
                .hasMessage("CJ с id = 99 не найден");
        verify(criteriaValueRepository, never()).save(any());
        verify(userClient, never()).getUserInfo(any());
    }

    @Test
    void evaluate_missingCriteria_returns404() {
        when(cjRepository.findById(10L)).thenReturn(Optional.of(cj(10L, 1L)));
        when(criteriaRepository.findById(99)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.evaluate(10L, 99, request(new BigDecimal("1.00"), 1), 1L))
                .isInstanceOf(NotFoundException.class)
                .hasMessage("Критерий с id = 99 не найден");
        verify(criteriaValueRepository, never()).save(any());
    }

    @Test
    void evaluate_valueOutOfRange_returns400() {
        when(cjRepository.findById(10L)).thenReturn(Optional.of(cj(10L, 1L)));
        when(criteriaRepository.findById(1)).thenReturn(Optional.of(criteria(1, 4)));

        assertThatThrownBy(() -> service.evaluate(10L, 1, request(new BigDecimal("5.01"), 1), 1L))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Значение коэффициента должно быть в диапазоне 0.00–5.00");
    }

    @Test
    void evaluate_gradeOutOfRange_returns400() {
        when(cjRepository.findById(10L)).thenReturn(Optional.of(cj(10L, 1L)));
        when(criteriaRepository.findById(1)).thenReturn(Optional.of(criteria(1, 4)));

        assertThatThrownBy(() -> service.evaluate(10L, 1, request(new BigDecimal("1.00"), 5), 1L))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Значение критерия должно быть в диапазоне 1–4");
    }

    @Test
    void evaluate_nullInterval_returns400() {
        when(cjRepository.findById(10L)).thenReturn(Optional.of(cj(10L, 1L)));
        when(criteriaRepository.findById(1)).thenReturn(Optional.of(criteria(1, null)));

        assertThatThrownBy(() -> service.evaluate(10L, 1, request(new BigDecimal("1.00"), 1), 1L))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("У критерия не задан interval");
    }

    @Test
    void evaluate_detailsTooLarge_returns400() {
        when(cjRepository.findById(10L)).thenReturn(Optional.of(cj(10L, 1L)));
        when(criteriaRepository.findById(1)).thenReturn(Optional.of(criteria(1, 4)));

        ObjectNode details = objectMapper.createObjectNode();
        details.put("payload", "x".repeat(16 * 1024));
        CjCriteriaEvaluationRequestDto body = request(new BigDecimal("1.00"), 1);
        body.setDetails(details);

        assertThatThrownBy(() -> service.evaluate(10L, 1, body, 1L))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Размер details не должен превышать 16 КБ");
    }

    private static CJ cj(Long id, Long businessOwnerId) {
        CJ cj = new CJ();
        cj.setId(id);
        cj.setIdBusinessOwner(businessOwnerId);
        return cj;
    }

    private static CJCriteria criteria(Integer id, Integer interval) {
        return CJCriteria.builder()
                .id(id)
                .name("criticality")
                .description("Критичность")
                .type("evaluative")
                .interval(interval)
                .revers(false)
                .minDesc("Стандартный")
                .maxDesc("Критичный")
                .build();
    }

    private static CjCriteriaEvaluationRequestDto request(BigDecimal value, Integer grade) {
        CjCriteriaEvaluationRequestDto dto = new CjCriteriaEvaluationRequestDto();
        dto.setValue(value);
        dto.setGrade(grade);
        dto.setComment("Оценка по методике E2E Criticality Calculator");
        return dto;
    }
}
