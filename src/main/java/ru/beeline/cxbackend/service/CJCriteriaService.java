/*
 * Copyright (c) 2024 PJSC VimpelCom
 */

package ru.beeline.cxbackend.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.beeline.cxbackend.dto.CjCriteriaDto;
import ru.beeline.cxbackend.repository.CJCriteriaRepository;

import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class CJCriteriaService {

    private final CJCriteriaRepository criteriaRepository;

    @Transactional(readOnly = true)
    public List<CjCriteriaDto> list() {
        List<CjCriteriaDto> criteria = criteriaRepository.findAllByOrderByIdAsc().stream()
                .map(item -> new CjCriteriaDto(
                        item.getId(),
                        item.getName(),
                        item.getDescription(),
                        item.getType(),
                        item.getInterval(),
                        item.getThreshold(),
                        item.getRevers(),
                        item.getMinDesc(),
                        item.getMaxDesc()))
                .collect(Collectors.toList());
        log.info("Список критериев CJ: всего={}", criteria.size());
        return criteria;
    }
}
