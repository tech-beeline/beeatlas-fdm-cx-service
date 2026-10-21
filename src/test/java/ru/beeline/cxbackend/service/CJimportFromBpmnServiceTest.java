/*
 * Copyright (c) 2024 PJSC VimpelCom
 */

package ru.beeline.cxbackend.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.modelmapper.ModelMapper;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import ru.beeline.cxbackend.client.DocumentClient;
import ru.beeline.cxbackend.domain.bi.BI;
import ru.beeline.cxbackend.domain.bi.BIInCJStep;
import ru.beeline.cxbackend.domain.bi.BiStep;
import ru.beeline.cxbackend.domain.bi.BiStepTypeEnum;
import ru.beeline.cxbackend.domain.bi.ref.BIStatus;
import ru.beeline.cxbackend.domain.cj.CJ;
import ru.beeline.cxbackend.domain.cj.CJStep;
import ru.beeline.cxbackend.dto.DocumentationTypeDTO;
import ru.beeline.cxbackend.repository.BIInCJStepRepository;
import ru.beeline.cxbackend.repository.BIStatusRepository;
import ru.beeline.cxbackend.repository.BiStepRelationRepository;
import ru.beeline.cxbackend.repository.BiStepRepository;
import ru.beeline.cxbackend.repository.BiStepTypeEnumRepository;
import ru.beeline.cxbackend.repository.BusinessInteractionRepository;
import ru.beeline.cxbackend.repository.CJRepository;
import ru.beeline.cxbackend.repository.CJStepRepository;

import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CJimportFromBpmnServiceTest {

    private static final long CJ_ID = 100L;
    private static final long USER_ID = 7L;
    private static final String BPMN_BI_ID = "BI_Shared_Id";
    private static final String BPMN_STAGE_ID = "Stage_1";
    private static final String BPMN_TASK_ID = "Task_1";

    @Mock
    private CJRepository cjRepository;
    @Mock
    private BIStatusRepository bIStatusRepository;
    @Mock
    private DocumentClient documentClient;
    @Mock
    private BusinessInteractionRepository biRepository;
    @Mock
    private CJStepRepository cjStepRepository;
    @Mock
    private BIInCJStepRepository biInCJStepRepository;
    @Mock
    private ModelMapper modelMapper;
    @Mock
    private BiStepRelationRepository biStepRelationRepository;
    @Mock
    private BiStepTypeEnumRepository biStepTypeEnumRepository;
    @Mock
    private BiStepRepository biStepRepository;

    @InjectMocks
    private CJimportFromBpmnService service;

    private final AtomicLong biIdSeq = new AtomicLong(500);
    private final AtomicLong stepIdSeq = new AtomicLong(800);
    private final AtomicLong cjStepIdSeq = new AtomicLong(300);

    @BeforeEach
    void setUpDocumentAndEnums() {
        when(cjRepository.findByIdAndDeletedDateIsNull(CJ_ID)).thenReturn(Optional.of(
                CJ.builder().id(CJ_ID).idProductExt(10L).build()
        ));
        when(documentClient.getDocumentationType("CJ")).thenReturn(List.of(
                DocumentationTypeDTO.builder().id(1).build()
        ));
        HttpHeaders headers = new HttpHeaders();
        headers.add(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"map.bpmn\"");
        when(documentClient.getDocument(eq(CJ_ID), eq(1), eq(USER_ID))).thenReturn(
                ResponseEntity.ok().headers(headers).body(minimalBpmn().getBytes(StandardCharsets.UTF_8))
        );
        when(biStepTypeEnumRepository.findAll()).thenReturn(List.of(
                BiStepTypeEnum.builder().id(1).name("userTask").build()
        ));
        when(cjRepository.save(any(CJ.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void importCreate_whenBiIdBpmnNotLinkedToThisCj_createsOwnBi() {
        when(biRepository.findFirstByIdBpmnAndCjIdAndDeletedDateIsNull(BPMN_BI_ID, CJ_ID)).thenReturn(null);
        when(bIStatusRepository.findById(2L)).thenReturn(Optional.of(BIStatus.builder().id(2L).name("Не передан").build()));
        stubCreateCjStep();
        stubCreateBi();
        stubCreateBiInCjStep();
        stubCreateBiStep();

        service.importFromBpmnCreate(CJ_ID, USER_ID);

        verify(biRepository).findFirstByIdBpmnAndCjIdAndDeletedDateIsNull(BPMN_BI_ID, CJ_ID);
        ArgumentCaptor<BI> biCaptor = ArgumentCaptor.forClass(BI.class);
        verify(biRepository, times(2)).save(biCaptor.capture());
        assertThat(biCaptor.getAllValues().get(0).getIdBpmn()).isEqualTo(BPMN_BI_ID);
        assertThat(biCaptor.getAllValues().get(0).getName()).isEqualTo("BI Оплата");
    }

    @Test
    void importUpdate_whenBiIdBpmnLinkedToThisCj_updatesExistingBiWithoutCreating() {
        BI existingBi = BI.builder()
                .id(42L)
                .idBpmn(BPMN_BI_ID)
                .name("BI Старое имя")
                .uniqueIdent("BI.00.00.00.42")
                .build();
        CJStep existingStage = CJStep.builder()
                .id(10L)
                .cjId(CJ_ID)
                .idBpmn(BPMN_STAGE_ID)
                .name("Этап 1")
                .order(1)
                .build();
        BIInCJStep link = BIInCJStep.builder()
                .id(1L)
                .cjStepId(10L)
                .biId(42L)
                .buisnessIteraction(existingBi)
                .order(1L)
                .build();

        when(biRepository.findFirstByIdBpmnAndCjIdAndDeletedDateIsNull(BPMN_BI_ID, CJ_ID)).thenReturn(existingBi);
        when(cjStepRepository.findFirstByCjIdAndIdBpmn(CJ_ID, BPMN_STAGE_ID)).thenReturn(existingStage);
        when(cjStepRepository.save(any(CJStep.class))).thenAnswer(inv -> inv.getArgument(0));
        when(biInCJStepRepository.findAllByCjStepId(10L)).thenReturn(List.of(link));
        when(biInCJStepRepository.save(any(BIInCJStep.class))).thenAnswer(inv -> inv.getArgument(0));
        when(biRepository.save(any(BI.class))).thenAnswer(inv -> inv.getArgument(0));
        when(biStepRepository.findByBi(existingBi)).thenReturn(Collections.emptyList());
        stubCreateBiStep();

        service.importFromBpmnUpdate(CJ_ID, USER_ID);

        verify(biRepository).findFirstByIdBpmnAndCjIdAndDeletedDateIsNull(BPMN_BI_ID, CJ_ID);
        ArgumentCaptor<BI> updated = ArgumentCaptor.forClass(BI.class);
        verify(biRepository).save(updated.capture());
        assertThat(updated.getValue().getId()).isEqualTo(42L);
        assertThat(updated.getValue().getName()).isEqualTo("BI Оплата");
        assertThat(updated.getAllValues()).noneMatch(bi -> bi.getId() == null);
    }

    @Test
    void importUpdate_whenSameIdBpmnExistsOnlyOnOtherCj_createsOwnBi() {
        when(biRepository.findFirstByIdBpmnAndCjIdAndDeletedDateIsNull(BPMN_BI_ID, CJ_ID)).thenReturn(null);
        when(bIStatusRepository.findById(2L)).thenReturn(Optional.of(BIStatus.builder().id(2L).name("Не передан").build()));
        stubCreateCjStep();
        stubCreateBi();
        when(biInCJStepRepository.findAllByCjStepId(anyLong())).thenReturn(Collections.emptyList());
        when(biInCJStepRepository.save(any(BIInCJStep.class))).thenAnswer(inv -> inv.getArgument(0));
        when(biStepRepository.findByBi(any(BI.class))).thenReturn(Collections.emptyList());
        stubCreateBiStep();

        service.importFromBpmnUpdate(CJ_ID, USER_ID);

        verify(biRepository).findFirstByIdBpmnAndCjIdAndDeletedDateIsNull(BPMN_BI_ID, CJ_ID);
        ArgumentCaptor<BI> biCaptor = ArgumentCaptor.forClass(BI.class);
        verify(biRepository, times(2)).save(biCaptor.capture());
        assertThat(biCaptor.getAllValues().get(0).getIdBpmn()).isEqualTo(BPMN_BI_ID);
        assertThat(biCaptor.getAllValues().get(0).getId()).isNotNull();
    }

    private void stubCreateCjStep() {
        when(cjStepRepository.findFirstByCjIdAndIdBpmn(CJ_ID, BPMN_STAGE_ID)).thenReturn(null);
        when(cjStepRepository.save(any(CJStep.class))).thenAnswer(inv -> {
            CJStep step = inv.getArgument(0);
            if (step.getId() == null) {
                step.setId(cjStepIdSeq.incrementAndGet());
            }
            return step;
        });
    }

    private void stubCreateBi() {
        when(biRepository.save(any(BI.class))).thenAnswer(inv -> {
            BI bi = inv.getArgument(0);
            if (bi.getId() == null) {
                bi.setId(biIdSeq.incrementAndGet());
            }
            return bi;
        });
    }

    private void stubCreateBiInCjStep() {
        when(biInCJStepRepository.findByCjStepIdAndBiId(anyLong(), anyLong())).thenReturn(null);
        when(biInCJStepRepository.save(any(BIInCJStep.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    private void stubCreateBiStep() {
        when(biStepRepository.findByBiAndBpmnIdAndStepType(any(BI.class), eq(BPMN_TASK_ID), any()))
                .thenReturn(Optional.empty());
        when(biStepRepository.saveAndFlush(any(BiStep.class))).thenAnswer(inv -> {
            BiStep step = inv.getArgument(0);
            if (step.getId() == null) {
                step.setId((int) stepIdSeq.incrementAndGet());
            }
            return step;
        });
    }

    private static String minimalBpmn() {
        return """
                <?xml version="1.0" encoding="UTF-8"?>
                <bpmn:definitions xmlns:bpmn="http://www.omg.org/spec/BPMN/20100524/MODEL" id="Defs">
                  <bpmn:process id="Proc" isExecutable="true">
                    <bpmn:startEvent id="Start"/>
                    <bpmn:subProcess id="Stage_1" name="Этап 1">
                      <bpmn:startEvent id="StartStage"/>
                      <bpmn:subProcess id="BI_Shared_Id" name="BI Оплата">
                        <bpmn:startEvent id="StartBI"/>
                        <bpmn:userTask id="Task_1" name="Шаг 1"/>
                        <bpmn:endEvent id="EndBI"/>
                        <bpmn:sequenceFlow id="f1" sourceRef="StartBI" targetRef="Task_1"/>
                        <bpmn:sequenceFlow id="f2" sourceRef="Task_1" targetRef="EndBI"/>
                      </bpmn:subProcess>
                      <bpmn:endEvent id="EndStage"/>
                      <bpmn:sequenceFlow id="fs1" sourceRef="StartStage" targetRef="BI_Shared_Id"/>
                      <bpmn:sequenceFlow id="fs2" sourceRef="BI_Shared_Id" targetRef="EndStage"/>
                    </bpmn:subProcess>
                    <bpmn:endEvent id="End"/>
                    <bpmn:sequenceFlow id="fp1" sourceRef="Start" targetRef="Stage_1"/>
                    <bpmn:sequenceFlow id="fp2" sourceRef="Stage_1" targetRef="End"/>
                  </bpmn:process>
                </bpmn:definitions>
                """;
    }
}
