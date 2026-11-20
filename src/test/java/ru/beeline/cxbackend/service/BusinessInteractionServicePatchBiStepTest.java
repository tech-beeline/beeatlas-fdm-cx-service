package ru.beeline.cxbackend.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ru.beeline.cxbackend.domain.bi.BiStep;
import ru.beeline.cxbackend.domain.bi.BiStepTypeEnum;
import ru.beeline.cxbackend.dto.PatchStepDto;
import ru.beeline.cxbackend.exception.BadRequestException;
import ru.beeline.cxbackend.repository.BiStepRepository;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BusinessInteractionServicePatchBiStepTest {

    @Mock
    private BiStepRepository biStepRepository;

    @InjectMocks
    private BusinessInteractionService service;

    @Test
    void patchBiStep_userTaskWithLatency_returns400() {
        when(biStepRepository.findById(10)).thenReturn(Optional.of(step("UserTask")));

        assertThatThrownBy(() -> service.patchBiStep(10, PatchStepDto.builder().latency(1.5f).build()))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Для шага клиента запрещено задание SLA-метрик");
        verify(biStepRepository, never()).save(any());
    }

    @Test
    void patchBiStep_userTaskWithRps_returns400() {
        when(biStepRepository.findById(10)).thenReturn(Optional.of(step("UserTask")));

        assertThatThrownBy(() -> service.patchBiStep(10, PatchStepDto.builder().rps(100f).build()))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Для шага клиента запрещено задание SLA-метрик");
        verify(biStepRepository, never()).save(any());
    }

    @Test
    void patchBiStep_userTaskWithErrorRate_returns400() {
        when(biStepRepository.findById(10)).thenReturn(Optional.of(step("UserTask")));

        assertThatThrownBy(() -> service.patchBiStep(10, PatchStepDto.builder().errorRate(0.1f).build()))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Для шага клиента запрещено задание SLA-метрик");
        verify(biStepRepository, never()).save(any());
    }

    @Test
    void patchBiStep_userTaskWithoutMetrics_saves() {
        BiStep biStep = step("UserTask");
        when(biStepRepository.findById(10)).thenReturn(Optional.of(biStep));

        service.patchBiStep(10, PatchStepDto.builder().build());

        verify(biStepRepository).save(biStep);
    }

    @Test
    void patchBiStep_serviceTaskWithMetrics_saves() {
        BiStep biStep = step("ServiceTask");
        when(biStepRepository.findById(11)).thenReturn(Optional.of(biStep));

        service.patchBiStep(11, PatchStepDto.builder().latency(2f).rps(50f).errorRate(0.01f).build());

        verify(biStepRepository).save(biStep);
    }

    private static BiStep step(String typeName) {
        return BiStep.builder()
                .id(10)
                .stepType(BiStepTypeEnum.builder().id(2).name(typeName).build())
                .build();
    }
}
