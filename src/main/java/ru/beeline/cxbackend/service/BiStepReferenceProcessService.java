/*
 * Copyright (c) 2024 PJSC VimpelCom
 */
package ru.beeline.cxbackend.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.beeline.cxbackend.domain.bi.BiStep;
import ru.beeline.cxbackend.dto.bistep.BiStepReferenceProcessDto;
import ru.beeline.cxbackend.exception.BadRequestException;
import ru.beeline.cxbackend.exception.NotFoundException;
import ru.beeline.cxbackend.repository.BiStepRepository;

@Service
@RequiredArgsConstructor
public class BiStepReferenceProcessService {

    private final BiStepRepository biStepRepository;

    @Transactional(readOnly = true)
    public BiStepReferenceProcessDto getByCode(String stepCode) {
        BiStep step = findStep(normalizeStepCode(stepCode));
        return new BiStepReferenceProcessDto(step.getReferenceProcessType(), step.getReferenceProcessCode());
    }

    private BiStep findStep(String stepCode) {
        return biStepRepository.findByNormalizedUniqueIdent(stepCode)
                .orElseThrow(() -> new NotFoundException("Шаг BI не найден"));
    }

    private static String normalizeStepCode(String stepCode) {
        if (stepCode == null || stepCode.trim().isEmpty()) {
            throw new BadRequestException("Не передан код шага");
        }
        return stepCode.trim();
    }
}
