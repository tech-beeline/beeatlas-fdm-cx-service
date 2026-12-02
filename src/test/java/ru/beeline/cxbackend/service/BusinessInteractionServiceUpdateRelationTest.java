/*
 * Copyright (c) 2024 PJSC VimpelCom
 */

package ru.beeline.cxbackend.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ru.beeline.cxbackend.domain.bi.BiStep;
import ru.beeline.cxbackend.domain.bi.BiStepRelation;
import ru.beeline.cxbackend.domain.bi.BiStepTypeEnum;
import ru.beeline.cxbackend.dto.PatchRelationStepDto;
import ru.beeline.cxbackend.exception.BadRequestException;
import ru.beeline.cxbackend.repository.BiStepRelationRepository;
import ru.beeline.cxbackend.repository.BiStepRepository;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anySet;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BusinessInteractionServiceUpdateRelationTest {

    private static final String ERR =
            "Для шага клиента запрещено задание вызовов (тех. реализации)";

    @Mock
    private BiStepRepository biStepRepository;
    @Mock
    private BiStepRelationRepository biStepRelationRepository;

    @InjectMocks
    private BusinessInteractionService service;

    @Test
    void clientStep_createRelation_returns400() {
        when(biStepRepository.findById(10)).thenReturn(Optional.of(step(10, "UserTask")));

        PatchRelationStepDto create = PatchRelationStepDto.builder()
                .productId(7)
                .tcId(1)
                .build();

        assertThatThrownBy(() -> service.updateRelationBiStep(10, List.of(create), "1", true))
                .isInstanceOf(BadRequestException.class)
                .hasMessage(ERR);
        verify(biStepRelationRepository, never()).save(any());
        verify(biStepRelationRepository, never()).deleteByBiStepIdAndIdIn(anyInt(), anySet());
    }

    @Test
    void clientStep_changeExistingRelation_returns400() {
        when(biStepRepository.findById(10)).thenReturn(Optional.of(step(10, "UserTask")));
        BiStepRelation existing = relation(100, 1, 2);
        when(biStepRelationRepository.findAllById(List.of(100))).thenReturn(List.of(existing));

        PatchRelationStepDto change = PatchRelationStepDto.builder()
                .id(100)
                .productId(99)
                .build();

        assertThatThrownBy(() -> service.updateRelationBiStep(10, List.of(change), "1", true))
                .isInstanceOf(BadRequestException.class)
                .hasMessage(ERR);
        verify(biStepRelationRepository, never()).save(any());
    }

    @Test
    void clientStep_deleteLegacyRelations_allowed() {
        when(biStepRepository.findById(10)).thenReturn(Optional.of(step(10, "UserTask")));
        when(biStepRelationRepository.findByBiStepId(10)).thenReturn(List.of(
                relation(100, 1, 2),
                relation(101, 3, 4)
        ));

        service.updateRelationBiStep(10, List.of(), "1", true);

        verify(biStepRelationRepository).deleteByBiStepIdAndIdIn(10, Set.of(100, 101));
        verify(biStepRelationRepository, never()).save(any());
    }

    @Test
    void clientStep_keepUnchangedRelation_andDeleteOther_allowed() {
        when(biStepRepository.findById(10)).thenReturn(Optional.of(step(10, "UserTask")));
        BiStepRelation keep = relation(100, 1, 2);
        BiStepRelation remove = relation(101, 3, 4);
        when(biStepRelationRepository.findAllById(List.of(100))).thenReturn(List.of(keep));
        when(biStepRelationRepository.findByBiStepId(10)).thenReturn(List.of(keep, remove));

        PatchRelationStepDto same = PatchRelationStepDto.builder()
                .id(100)
                .productId(1)
                .tcId(2)
                .build();

        service.updateRelationBiStep(10, List.of(same), "1", true);

        verify(biStepRelationRepository).deleteByBiStepIdAndIdIn(10, Set.of(101));
        verify(biStepRelationRepository).save(keep);
    }

    @Test
    void serviceTask_createRelation_allowed() {
        when(biStepRepository.findById(11)).thenReturn(Optional.of(step(11, "ServiceTask")));
        when(biStepRelationRepository.findByBiStepId(11)).thenReturn(List.of());
        when(biStepRelationRepository.save(any(BiStepRelation.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        PatchRelationStepDto create = PatchRelationStepDto.builder()
                .productId(7)
                .tcId(1)
                .build();

        service.updateRelationBiStep(11, List.of(create), "1", true);

        verify(biStepRelationRepository).save(any(BiStepRelation.class));
    }

    @Test
    void clientStep_transferForeignRelation_returns400() {
        when(biStepRepository.findById(120)).thenReturn(Optional.of(step(120, "UserTask")));
        BiStepRelation foreign = relationOnStep(108955, 9908, 1, 2);
        when(biStepRelationRepository.findAllById(List.of(108955))).thenReturn(List.of(foreign));

        PatchRelationStepDto transfer = PatchRelationStepDto.builder()
                .id(108955)
                .productId(1)
                .tcId(2)
                .build();

        assertThatThrownBy(() -> service.updateRelationBiStep(120, List.of(transfer), "1", true))
                .isInstanceOf(BadRequestException.class)
                .hasMessage(ERR);
        verify(biStepRelationRepository, never()).save(any());
        verify(biStepRelationRepository, never()).deleteByBiStepIdAndIdIn(anyInt(), anySet());
    }

    @Test
    void serviceTask_transferForeignRelation_returns400() {
        when(biStepRepository.findById(11)).thenReturn(Optional.of(step(11, "ServiceTask")));
        BiStepRelation foreign = relationOnStep(108956, 9908, 1, 2);
        when(biStepRelationRepository.findAllById(List.of(108956))).thenReturn(List.of(foreign));

        PatchRelationStepDto transfer = PatchRelationStepDto.builder()
                .id(108956)
                .productId(1)
                .tcId(2)
                .build();

        assertThatThrownBy(() -> service.updateRelationBiStep(11, List.of(transfer), "1", false))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Связь с id = 108956 принадлежит другому шагу");
        verify(biStepRelationRepository, never()).save(any());
    }

    private static BiStep step(Integer id, String typeName) {
        return BiStep.builder()
                .id(id)
                .stepType(BiStepTypeEnum.builder().id(2).name(typeName).build())
                .build();
    }

    private static BiStepRelation relation(Integer id, Integer productId, Integer tcId) {
        return relationOnStep(id, 10, productId, tcId);
    }

    private static BiStepRelation relationOnStep(Integer id, Integer biStepId, Integer productId, Integer tcId) {
        return BiStepRelation.builder()
                .id(id)
                .biStepId(biStepId)
                .productId(productId)
                .tcId(tcId)
                .build();
    }
}
