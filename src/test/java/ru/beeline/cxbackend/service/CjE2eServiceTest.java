/*
 * Copyright (c) 2024 PJSC VimpelCom
 */

package ru.beeline.cxbackend.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;
import ru.beeline.cxbackend.client.ProductClient;
import ru.beeline.cxbackend.client.ProjectClient;
import ru.beeline.cxbackend.dto.bistep.BiStepUseCaseItemDto;
import ru.beeline.cxbackend.dto.e2e.BiStepE2eDto;
import ru.beeline.cxbackend.dto.e2e.CjE2eDto;
import ru.beeline.cxbackend.dto.product.E2eCardDto;
import ru.beeline.cxbackend.dto.project.UseCaseCardDto;
import ru.beeline.cxbackend.repository.CJRepository;
import ru.beeline.cxbackend.repository.projection.CjAlertsFlatRow;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.http.HttpStatus.BAD_GATEWAY;

@ExtendWith(MockitoExtension.class)
class CjE2eServiceTest {

    @Mock
    private ProductClient productClient;
    @Mock
    private ProjectClient projectClient;
    @Mock
    private CJRepository cjRepository;

    @InjectMocks
    private CjE2eService service;

    @Test
    void getCjLinkedToE2e_stepWithE2eAndUseCase() {
        when(productClient.getE2eWithBiStep()).thenReturn(List.of(
                E2eCardDto.builder().code("checkout-flow").biStepCode("STEP_A").build(),
                E2eCardDto.builder().code("block-home-internet").biStepCode("STEP_A").build()
        ));
        when(projectClient.getUseCases()).thenReturn(List.of(
                UseCaseCardDto.builder().id(7L).name("Оформление заказа").code("UC-ORDER")
                        .projectId(1L).biStepCode("STEP_A").build(),
                UseCaseCardDto.builder().id(12L).name("Оформление заказа в другом проекте").code("UC-ORDER")
                        .projectId(4L).biStepCode("STEP_A").build()
        ));
        when(cjRepository.findCjAlertsFlat()).thenReturn(List.of(
                row(1L, "CJ_UID", "Оплата", 10L, "BI_UID", "Оформить", "STEP_A", "Шаг A")
        ));

        BiStepE2eDto step = service.getCjLinkedToE2e().get(0).getBi().get(0).getBiSteps().get(0);

        assertThat(step.getE2eCodes()).containsExactly("block-home-internet", "checkout-flow");
        assertThat(step.getUseCases()).extracting(BiStepUseCaseItemDto::getId).containsExactly(7L, 12L);
        assertThat(step.getUseCases().get(0).getProjectId()).isEqualTo(1L);
        assertThat(step.getUseCases().get(1).getProjectId()).isEqualTo(4L);
    }

    @Test
    void getCjLinkedToE2e_stepOnlyWithE2e_useCasesEmpty() {
        when(productClient.getE2eWithBiStep()).thenReturn(List.of(
                E2eCardDto.builder().code("E2E_1").biStepCode("STEP_A").build()
        ));
        when(projectClient.getUseCases()).thenReturn(List.of());
        when(cjRepository.findCjAlertsFlat()).thenReturn(List.of(
                row(1L, "CJ_UID", "Оплата", 10L, "BI_UID", "Оформить", "STEP_A", "Шаг A")
        ));

        BiStepE2eDto step = service.getCjLinkedToE2e().get(0).getBi().get(0).getBiSteps().get(0);

        assertThat(step.getE2eCodes()).containsExactly("E2E_1");
        assertThat(step.getUseCases()).isEmpty();
    }

    @Test
    void getCjLinkedToE2e_stepOnlyWithUseCase_entersTree() {
        when(productClient.getE2eWithBiStep()).thenReturn(List.of());
        when(projectClient.getUseCases()).thenReturn(List.of(
                UseCaseCardDto.builder().id(7L).name("Оформление заказа").code("UC-ORDER")
                        .projectId(1L).biStepCode("STEP_B").build()
        ));
        when(cjRepository.findCjAlertsFlat()).thenReturn(List.of(
                row(1L, "CJ_UID", "Оплата", 10L, "BI_UID", "Оформить", "STEP_A", "Шаг A"),
                row(1L, "CJ_UID", "Оплата", 10L, "BI_UID", "Оформить", "STEP_B", "Шаг B")
        ));

        List<CjE2eDto> result = service.getCjLinkedToE2e();

        assertThat(result).hasSize(1);
        BiStepE2eDto step = result.get(0).getBi().get(0).getBiSteps().get(0);
        assertThat(step.getUid()).isEqualTo("STEP_B");
        assertThat(step.getE2eCodes()).isEmpty();
        assertThat(step.getUseCases()).hasSize(1);
        assertThat(step.getUseCases().get(0).getId()).isEqualTo(7L);
    }

    @Test
    void getCjLinkedToE2e_stepWithoutBothLinks_notInTree() {
        when(productClient.getE2eWithBiStep()).thenReturn(List.of(
                E2eCardDto.builder().code("E2E_1").biStepCode("STEP_A").build()
        ));
        when(projectClient.getUseCases()).thenReturn(List.of());
        when(cjRepository.findCjAlertsFlat()).thenReturn(List.of(
                row(1L, "CJ_UID", "Оплата", 10L, "BI_UID", "Оформить", "STEP_A", "Шаг A"),
                row(1L, "CJ_UID", "Оплата", 10L, "BI_UID", "Оформить", "STEP_B", "Шаг B")
        ));

        List<CjE2eDto> result = service.getCjLinkedToE2e();

        assertThat(result.get(0).getBi().get(0).getBiSteps()).hasSize(1);
        assertThat(result.get(0).getBi().get(0).getBiSteps().get(0).getUid()).isEqualTo("STEP_A");
    }

    @Test
    void getCjLinkedToE2e_sameUidOnTwoSteps_sameArrays() {
        when(productClient.getE2eWithBiStep()).thenReturn(List.of(
                E2eCardDto.builder().code("E2E_1").biStepCode("STEP_A").build()
        ));
        when(projectClient.getUseCases()).thenReturn(List.of(
                UseCaseCardDto.builder().id(7L).name("UC").code("UC-ORDER")
                        .projectId(1L).biStepCode("STEP_A").build()
        ));
        when(cjRepository.findCjAlertsFlat()).thenReturn(List.of(
                row(1L, "CJ_UID", "Оплата", 10L, "BI_UID", "Оформить", "STEP_A", "Шаг A1"),
                row(1L, "CJ_UID", "Оплата", 20L, "BI_UID_2", "Оплатить", "STEP_A", "Шаг A2")
        ));

        List<CjE2eDto> result = service.getCjLinkedToE2e();
        BiStepE2eDto first = result.get(0).getBi().get(0).getBiSteps().get(0);
        BiStepE2eDto second = result.get(0).getBi().get(1).getBiSteps().get(0);

        assertThat(first.getE2eCodes()).isEqualTo(second.getE2eCodes());
        assertThat(first.getUseCases()).isEqualTo(second.getUseCases());
    }

    @Test
    void getCjLinkedToE2e_bothMapsEmpty_doesNotReadLocalCj() {
        when(productClient.getE2eWithBiStep()).thenReturn(List.of());
        when(projectClient.getUseCases()).thenReturn(List.of(
                UseCaseCardDto.builder().id(null).biStepCode("STEP_A").projectId(1L).build(),
                UseCaseCardDto.builder().id(1L).biStepCode("  ").projectId(1L).build(),
                UseCaseCardDto.builder().id(2L).biStepCode("STEP_A").projectId(null).build()
        ));

        assertThat(service.getCjLinkedToE2e()).isEmpty();
        verify(cjRepository, never()).findCjAlertsFlat();
    }

    @Test
    void getCjLinkedToE2e_productError_doesNotReturnTree() {
        when(productClient.getE2eWithBiStep())
                .thenThrow(new ResponseStatusException(BAD_GATEWAY, "Product service error"));

        assertThatThrownBy(() -> service.getCjLinkedToE2e())
                .isInstanceOf(ResponseStatusException.class);
        verify(projectClient, never()).getUseCases();
        verify(cjRepository, never()).findCjAlertsFlat();
    }

    @Test
    void getCjLinkedToE2e_projectError_doesNotReturnTree() {
        when(productClient.getE2eWithBiStep()).thenReturn(List.of(
                E2eCardDto.builder().code("E2E_1").biStepCode("STEP_A").build()
        ));
        when(projectClient.getUseCases())
                .thenThrow(new ResponseStatusException(BAD_GATEWAY, "Project service error"));

        assertThatThrownBy(() -> service.getCjLinkedToE2e())
                .isInstanceOf(ResponseStatusException.class);
        verify(cjRepository, never()).findCjAlertsFlat();
    }

    @Test
    void getCjLinkedToE2e_whenLocalRowsEmpty_returnsEmpty() {
        when(productClient.getE2eWithBiStep()).thenReturn(List.of(
                E2eCardDto.builder().code("E2E_1").biStepCode("STEP_A").build()
        ));
        when(projectClient.getUseCases()).thenReturn(List.of());
        when(cjRepository.findCjAlertsFlat()).thenReturn(List.of());

        assertThat(service.getCjLinkedToE2e()).isEmpty();
    }

    @Test
    void getCjLinkedToE2e_deduplicatesSameBiStepUid() {
        when(productClient.getE2eWithBiStep()).thenReturn(List.of(
                E2eCardDto.builder().code("E2E_1").biStepCode("STEP_A").build()
        ));
        when(projectClient.getUseCases()).thenReturn(List.of());
        when(cjRepository.findCjAlertsFlat()).thenReturn(List.of(
                row(1L, "CJ_UID", "Оплата", 10L, "BI_UID", "Оформить", "STEP_A", "Шаг A"),
                row(1L, "CJ_UID", "Оплата", 10L, "BI_UID", "Оформить", "STEP_A", "Шаг A")
        ));

        List<CjE2eDto> result = service.getCjLinkedToE2e();

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getBi()).hasSize(1);
        assertThat(result.get(0).getBi().get(0).getBiSteps()).hasSize(1);
    }

    private static CjAlertsFlatRow row(
            Long cjId,
            String cjUid,
            String cjName,
            Long biId,
            String biUid,
            String biName,
            String bsUid,
            String bsName
    ) {
        return new StubRow(cjId, cjUid, cjName, biId, biUid, biName, bsUid, bsName);
    }

    private static final class StubRow implements CjAlertsFlatRow {
        private final Long cjId;
        private final String cjUid;
        private final String cjName;
        private final Long biId;
        private final String biUid;
        private final String biName;
        private final String bsUid;
        private final String bsName;

        private StubRow(
                Long cjId,
                String cjUid,
                String cjName,
                Long biId,
                String biUid,
                String biName,
                String bsUid,
                String bsName
        ) {
            this.cjId = cjId;
            this.cjUid = cjUid;
            this.cjName = cjName;
            this.biId = biId;
            this.biUid = biUid;
            this.biName = biName;
            this.bsUid = bsUid;
            this.bsName = bsName;
        }

        @Override
        public Long getCjId() {
            return cjId;
        }

        @Override
        public String getCjName() {
            return cjName;
        }

        @Override
        public String getCjUniqueIdent() {
            return cjUid;
        }

        @Override
        public String getCjDashboardLink() {
            return null;
        }

        @Override
        public Long getBiId() {
            return biId;
        }

        @Override
        public String getBiUniqueIdent() {
            return biUid;
        }

        @Override
        public String getBiName() {
            return biName;
        }

        @Override
        public String getBiDescr() {
            return null;
        }

        @Override
        public Integer getBsIdStepType() {
            return null;
        }

        @Override
        public String getBsUniqueIdent() {
            return bsUid;
        }

        @Override
        public String getBsName() {
            return bsName;
        }

        @Override
        public Float getBsLatency() {
            return null;
        }

        @Override
        public Float getBsRps() {
            return null;
        }

        @Override
        public Float getBsErrorRate() {
            return null;
        }

        @Override
        public Integer getBsId() {
            return null;
        }
    }
}
