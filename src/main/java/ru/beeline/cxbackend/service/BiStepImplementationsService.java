/*
 * Copyright (c) 2024 PJSC VimpelCom
 */

package ru.beeline.cxbackend.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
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

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
@Slf4j
@RequiredArgsConstructor
public class BiStepImplementationsService {

    private final ProductClient productClient;
    private final ProjectClient projectClient;

    public void enrich(CJFullDtoV3 cj) {
        if (cj == null) {
            return;
        }
        List<String> codes = collectUniqueBiStepCodes(cj);
        if (codes.isEmpty()) {
            log.info("enrich biSteps: нет uniqueIdent, внешние вызовы не выполняются, cjId={}", cj.getId());
            applyEmptyImplementations(cj);
            return;
        }

        log.info("enrich biSteps: вызов product/project, cjId={}, codesCount={}", cj.getId(), codes.size());
        List<BiStepE2eGroupDto> e2eGroups = productClient.getE2eByBiStepCodes(codes);
        List<BiStepUseCaseGroupDto> useCaseGroups = projectClient.getUseCasesByBiStepCodes(codes);
        applyImplementations(cj, e2eGroups, useCaseGroups);
    }

    List<String> collectUniqueBiStepCodes(CJFullDtoV3 cj) {
        Map<String, String> firstByLower = new LinkedHashMap<>();
        for (BiStepDtoV3 step : flattenBiSteps(cj)) {
            if (!StringUtils.hasText(step.getUniqueIdent())) {
                continue;
            }
            String trimmed = step.getUniqueIdent().trim();
            firstByLower.putIfAbsent(trimmed.toLowerCase(Locale.ROOT), trimmed);
        }
        return new ArrayList<>(firstByLower.values());
    }

    private void applyEmptyImplementations(CJFullDtoV3 cj) {
        for (BiStepDtoV3 step : flattenBiSteps(cj)) {
            step.setE2e(new ArrayList<>());
            step.setUseCases(new ArrayList<>());
        }
    }

    private void applyImplementations(
            CJFullDtoV3 cj,
            List<BiStepE2eGroupDto> e2eGroups,
            List<BiStepUseCaseGroupDto> useCaseGroups
    ) {
        Map<String, List<BiStepE2eItemDto>> e2eByCode = indexE2e(e2eGroups);
        Map<String, List<BiStepUseCaseItemDto>> useCasesByCode = indexUseCases(useCaseGroups);

        for (BiStepDtoV3 step : flattenBiSteps(cj)) {
            if (!StringUtils.hasText(step.getUniqueIdent())) {
                step.setE2e(new ArrayList<>());
                step.setUseCases(new ArrayList<>());
                continue;
            }
            String key = step.getUniqueIdent().trim().toLowerCase(Locale.ROOT);
            step.setE2e(e2eByCode.getOrDefault(key, Collections.emptyList()));
            step.setUseCases(useCasesByCode.getOrDefault(key, Collections.emptyList()));
        }
    }

    private Map<String, List<BiStepE2eItemDto>> indexE2e(List<BiStepE2eGroupDto> groups) {
        Map<String, List<BiStepE2eItemDto>> result = new LinkedHashMap<>();
        if (groups == null) {
            return result;
        }
        for (BiStepE2eGroupDto group : groups) {
            if (group == null || !StringUtils.hasText(group.getBiStepCode())) {
                continue;
            }
            String key = group.getBiStepCode().trim().toLowerCase(Locale.ROOT);
            List<BiStepE2eItemDto> items = group.getE2e() != null ? group.getE2e() : Collections.emptyList();
            result.putIfAbsent(key, items);
        }
        return result;
    }

    private Map<String, List<BiStepUseCaseItemDto>> indexUseCases(List<BiStepUseCaseGroupDto> groups) {
        Map<String, List<BiStepUseCaseItemDto>> result = new LinkedHashMap<>();
        if (groups == null) {
            return result;
        }
        for (BiStepUseCaseGroupDto group : groups) {
            if (group == null || !StringUtils.hasText(group.getBiStepCode())) {
                continue;
            }
            String key = group.getBiStepCode().trim().toLowerCase(Locale.ROOT);
            List<BiStepUseCaseItemDto> items = group.getUseCases() != null ? group.getUseCases() : Collections.emptyList();
            result.putIfAbsent(key, items);
        }
        return result;
    }

    private List<BiStepDtoV3> flattenBiSteps(CJFullDtoV3 cj) {
        List<BiStepDtoV3> result = new ArrayList<>();
        if (cj.getSteps() == null) {
            return result;
        }
        for (StepDtoV3 step : cj.getSteps()) {
            if (step == null || step.getBi() == null) {
                continue;
            }
            for (BIDtoV3 bi : step.getBi()) {
                if (bi == null || bi.getBiSteps() == null) {
                    continue;
                }
                for (BiStepDtoV3 biStep : bi.getBiSteps()) {
                    if (biStep != null) {
                        result.add(biStep);
                    }
                }
            }
        }
        return result;
    }
}
