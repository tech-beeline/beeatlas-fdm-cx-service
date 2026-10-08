/*
 * Copyright (c) 2024 PJSC VimpelCom
 */

package ru.beeline.cxbackend.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ru.beeline.cxbackend.client.ProductClient;
import ru.beeline.cxbackend.client.ProjectClient;
import ru.beeline.cxbackend.dto.BIDtoV3;
import ru.beeline.cxbackend.dto.BiStepDtoV3;
import ru.beeline.cxbackend.dto.CJFullDtoV3;
import ru.beeline.cxbackend.dto.StepDtoV3;
import ru.beeline.cxbackend.dto.bistep.BiStepE2eGroupDto;
import ru.beeline.cxbackend.dto.bistep.BiStepE2eItemDto;
import ru.beeline.cxbackend.dto.bistep.BiStepUseCaseGroupDto;
import ru.beeline.cxbackend.dto.bistep.BiStepUseCaseItemDto;
import ru.beeline.cxbackend.exception.BadGatewayException;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BiStepImplementationsServiceTest {

    private static final String CODE_A = "Step.00.00.02.77";
    private static final String CODE_B = "Step.00.00.02.84";

    @Mock
    private ProductClient productClient;
    @Mock
    private ProjectClient projectClient;

    @InjectMocks
    private BiStepImplementationsService service;

    @Test
    void enrich_stepWithE2eAndUseCase() {
        CJFullDtoV3 cj = cjWithSteps(
                step(277, CODE_A, "Система демонстрирует раздел \"Профиль\"")
        );
        BiStepE2eItemDto e2e = BiStepE2eItemDto.builder()
                .id(1L).name("Оформление заказа").code("checkout-flow").source("SPARX").build();
        BiStepUseCaseItemDto useCase = BiStepUseCaseItemDto.builder()
                .id(7L).name("Оформление заказа").code("UC-ORDER").projectId(1L).build();

        when(productClient.getE2eByBiStepCodes(List.of(CODE_A))).thenReturn(List.of(
                BiStepE2eGroupDto.builder().biStepCode(CODE_A).e2e(List.of(e2e)).build()
        ));
        when(projectClient.getUseCasesByBiStepCodes(List.of(CODE_A))).thenReturn(List.of(
                BiStepUseCaseGroupDto.builder().biStepCode(CODE_A).useCases(List.of(useCase)).build()
        ));

        service.enrich(cj);

        BiStepDtoV3 biStep = cj.getSteps().get(0).getBi().get(0).getBiSteps().get(0);
        assertThat(biStep.getE2e()).containsExactly(e2e);
        assertThat(biStep.getUseCases()).containsExactly(useCase);
        verify(productClient).getE2eByBiStepCodes(List.of(CODE_A));
        verify(projectClient).getUseCasesByBiStepCodes(List.of(CODE_A));
    }

    @Test
    void enrich_stepWithoutImplementations_returnsEmptyArrays() {
        CJFullDtoV3 cj = cjWithSteps(step(284, CODE_B, "Шаг без реализаций"));

        when(productClient.getE2eByBiStepCodes(List.of(CODE_B))).thenReturn(List.of(
                BiStepE2eGroupDto.builder().biStepCode(CODE_B).e2e(List.of()).build()
        ));
        when(projectClient.getUseCasesByBiStepCodes(List.of(CODE_B))).thenReturn(List.of(
                BiStepUseCaseGroupDto.builder().biStepCode(CODE_B).useCases(List.of()).build()
        ));

        service.enrich(cj);

        BiStepDtoV3 biStep = cj.getSteps().get(0).getBi().get(0).getBiSteps().get(0);
        assertThat(biStep.getE2e()).isEmpty();
        assertThat(biStep.getUseCases()).isEmpty();
        assertThat(biStep.getE2e()).isNotNull();
        assertThat(biStep.getUseCases()).isNotNull();
    }

    @Test
    void enrich_twoStepsSameCode_oneCallEachService() {
        CJFullDtoV3 cj = cjWithSteps(
                step(1, CODE_A, "Шаг 1"),
                step(2, "step.00.00.02.77", "Шаг 2 тот же код")
        );
        BiStepE2eItemDto e2e = BiStepE2eItemDto.builder()
                .id(1L).name("E2E").code("checkout-flow").source("SPARX").build();
        BiStepUseCaseItemDto useCase = BiStepUseCaseItemDto.builder()
                .id(7L).name("UC").code("UC-ORDER").projectId(1L).build();

        when(productClient.getE2eByBiStepCodes(List.of(CODE_A))).thenReturn(List.of(
                BiStepE2eGroupDto.builder().biStepCode(CODE_A).e2e(List.of(e2e)).build()
        ));
        when(projectClient.getUseCasesByBiStepCodes(List.of(CODE_A))).thenReturn(List.of(
                BiStepUseCaseGroupDto.builder().biStepCode(CODE_A).useCases(List.of(useCase)).build()
        ));

        service.enrich(cj);

        verify(productClient).getE2eByBiStepCodes(List.of(CODE_A));
        verify(projectClient).getUseCasesByBiStepCodes(List.of(CODE_A));

        List<BiStepDtoV3> steps = cj.getSteps().get(0).getBi().get(0).getBiSteps();
        assertThat(steps.get(0).getE2e()).containsExactly(e2e);
        assertThat(steps.get(1).getE2e()).containsExactly(e2e);
        assertThat(steps.get(0).getUseCases()).containsExactly(useCase);
        assertThat(steps.get(1).getUseCases()).containsExactly(useCase);
    }

    @Test
    void enrich_noCodes_noExternalCalls_emptyArrays() {
        CJFullDtoV3 cj = cjWithSteps(
                step(1, null, "Без кода"),
                step(2, "   ", "Пробелы")
        );

        service.enrich(cj);

        verify(productClient, never()).getE2eByBiStepCodes(anyList());
        verify(projectClient, never()).getUseCasesByBiStepCodes(anyList());

        for (BiStepDtoV3 biStep : cj.getSteps().get(0).getBi().get(0).getBiSteps()) {
            assertThat(biStep.getE2e()).isEmpty();
            assertThat(biStep.getUseCases()).isEmpty();
        }
    }

    @Test
    void enrich_productError_throws502() {
        CJFullDtoV3 cj = cjWithSteps(step(277, CODE_A, "Шаг"));
        when(productClient.getE2eByBiStepCodes(List.of(CODE_A)))
                .thenThrow(new BadGatewayException("Сервис product недоступен"));

        assertThatThrownBy(() -> service.enrich(cj))
                .isInstanceOf(BadGatewayException.class)
                .hasMessage("Сервис product недоступен");

        verify(projectClient, never()).getUseCasesByBiStepCodes(anyList());
    }

    @Test
    void enrich_projectError_throws502() {
        CJFullDtoV3 cj = cjWithSteps(step(277, CODE_A, "Шаг"));
        when(productClient.getE2eByBiStepCodes(List.of(CODE_A))).thenReturn(List.of(
                BiStepE2eGroupDto.builder().biStepCode(CODE_A).e2e(List.of()).build()
        ));
        when(projectClient.getUseCasesByBiStepCodes(List.of(CODE_A)))
                .thenThrow(new BadGatewayException("Сервис project недоступен"));

        assertThatThrownBy(() -> service.enrich(cj))
                .isInstanceOf(BadGatewayException.class)
                .hasMessage("Сервис project недоступен");
    }

    private static CJFullDtoV3 cjWithSteps(BiStepDtoV3... biSteps) {
        BIDtoV3 bi = BIDtoV3.builder()
                .id(10L)
                .biSteps(new ArrayList<>(List.of(biSteps)))
                .build();
        StepDtoV3 step = StepDtoV3.builder()
                .id(1L)
                .bi(new ArrayList<>(List.of(bi)))
                .build();
        return CJFullDtoV3.builder()
                .id(100L)
                .steps(new ArrayList<>(List.of(step)))
                .build();
    }

    private static BiStepDtoV3 step(Integer id, String uniqueIdent, String name) {
        return BiStepDtoV3.builder()
                .id(id)
                .name(name)
                .uniqueIdent(uniqueIdent)
                .e2e(new ArrayList<>())
                .useCases(new ArrayList<>())
                .build();
    }
}
