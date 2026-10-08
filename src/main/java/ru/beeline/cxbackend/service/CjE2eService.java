/*
 * Copyright (c) 2024 PJSC VimpelCom
 */

package ru.beeline.cxbackend.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import ru.beeline.cxbackend.client.ProductClient;
import ru.beeline.cxbackend.client.ProjectClient;
import ru.beeline.cxbackend.dto.bistep.BiStepUseCaseItemDto;
import ru.beeline.cxbackend.dto.e2e.BiStepE2eDto;
import ru.beeline.cxbackend.dto.e2e.CjE2eDto;
import ru.beeline.cxbackend.dto.e2e.acc.BiE2eAcc;
import ru.beeline.cxbackend.dto.e2e.acc.CjE2eAcc;
import ru.beeline.cxbackend.dto.product.E2eCardDto;
import ru.beeline.cxbackend.dto.project.UseCaseCardDto;
import ru.beeline.cxbackend.repository.CJRepository;
import ru.beeline.cxbackend.repository.projection.CjAlertsFlatRow;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@Slf4j
@RequiredArgsConstructor
public class CjE2eService {

    private final ProductClient productClient;
    private final ProjectClient projectClient;
    private final CJRepository cjRepository;

    @Transactional(readOnly = true)
    public List<CjE2eDto> getCjLinkedToE2e() {
        log.info("getCjLinkedToE2e: начало");
        List<E2eCardDto> e2eList = productClient.getE2eWithBiStep();
        List<UseCaseCardDto> useCaseList = projectClient.getUseCases();

        Map<String, List<String>> e2eCodesByBiStepUid = buildBiStepToE2eCodesMap(
                e2eList != null ? e2eList : Collections.emptyList());
        Map<String, List<BiStepUseCaseItemDto>> useCasesByBiStepUid = buildBiStepToUseCasesMap(
                useCaseList != null ? useCaseList : Collections.emptyList());

        if (e2eCodesByBiStepUid.isEmpty() && useCasesByBiStepUid.isEmpty()) {
            log.info("CJ e2e: обе карты пустые, локальные CJ не читаются");
            return List.of();
        }

        List<CjAlertsFlatRow> rows = cjRepository.findCjAlertsFlat();
        if (rows.isEmpty()) {
            log.info("CJ e2e: локальные CJ отсутствуют");
            return List.of();
        }

        List<CjE2eDto> result = buildTree(rows, e2eCodesByBiStepUid, useCasesByBiStepUid);
        log.info("CJ e2e: завершён, cjCount={}, e2eKeys={}, useCaseKeys={}",
                result.size(), e2eCodesByBiStepUid.size(), useCasesByBiStepUid.size());
        return result;
    }

    private Map<String, List<String>> buildBiStepToE2eCodesMap(List<E2eCardDto> e2eList) {
        Map<String, Set<String>> codesByBiStep = new LinkedHashMap<>();
        for (E2eCardDto e2e : e2eList) {
            if (e2e == null || !StringUtils.hasText(e2e.getBiStepCode()) || !StringUtils.hasText(e2e.getCode())) {
                continue;
            }
            codesByBiStep
                    .computeIfAbsent(e2e.getBiStepCode().trim(), k -> new LinkedHashSet<>())
                    .add(e2e.getCode());
        }
        Map<String, List<String>> result = new LinkedHashMap<>();
        for (Map.Entry<String, Set<String>> entry : codesByBiStep.entrySet()) {
            List<String> sortedCodes = new ArrayList<>(entry.getValue());
            sortedCodes.sort(String.CASE_INSENSITIVE_ORDER);
            result.put(entry.getKey(), sortedCodes);
        }
        return result;
    }

    private Map<String, List<BiStepUseCaseItemDto>> buildBiStepToUseCasesMap(List<UseCaseCardDto> useCaseList) {
        Map<String, Map<Long, BiStepUseCaseItemDto>> byBiStepAndId = new LinkedHashMap<>();
        for (UseCaseCardDto card : useCaseList) {
            if (card == null
                    || card.getId() == null
                    || card.getProjectId() == null
                    || !StringUtils.hasText(card.getBiStepCode())) {
                continue;
            }
            String key = card.getBiStepCode().trim();
            BiStepUseCaseItemDto item = BiStepUseCaseItemDto.builder()
                    .id(card.getId())
                    .name(card.getName())
                    .code(card.getCode())
                    .projectId(card.getProjectId())
                    .build();
            byBiStepAndId
                    .computeIfAbsent(key, k -> new LinkedHashMap<>())
                    .putIfAbsent(card.getId(), item);
        }
        Map<String, List<BiStepUseCaseItemDto>> result = new LinkedHashMap<>();
        for (Map.Entry<String, Map<Long, BiStepUseCaseItemDto>> entry : byBiStepAndId.entrySet()) {
            List<BiStepUseCaseItemDto> items = new ArrayList<>(entry.getValue().values());
            items.sort(Comparator.comparing(BiStepUseCaseItemDto::getId));
            result.put(entry.getKey(), items);
        }
        return result;
    }

    private List<CjE2eDto> buildTree(
            List<CjAlertsFlatRow> rows,
            Map<String, List<String>> e2eCodesByBiStepUid,
            Map<String, List<BiStepUseCaseItemDto>> useCasesByBiStepUid
    ) {
        Set<String> treeKeys = new HashSet<>();
        treeKeys.addAll(e2eCodesByBiStepUid.keySet());
        treeKeys.addAll(useCasesByBiStepUid.keySet());

        Map<Long, CjE2eAcc> cjAcc = new LinkedHashMap<>();
        for (CjAlertsFlatRow row : rows) {
            Long cjId = row.getCjId();
            Long biId = row.getBiId();
            String biStepUid = row.getBsUniqueIdent();
            if (cjId == null || biId == null || !StringUtils.hasText(biStepUid)) {
                continue;
            }
            if (!treeKeys.contains(biStepUid)) {
                continue;
            }
            List<String> e2eCodes = e2eCodesByBiStepUid.getOrDefault(biStepUid, Collections.emptyList());
            List<BiStepUseCaseItemDto> useCases = useCasesByBiStepUid.getOrDefault(biStepUid, Collections.emptyList());

            CjE2eAcc cj = cjAcc.computeIfAbsent(cjId, id -> new CjE2eAcc(id, row.getCjUniqueIdent(), row.getCjName()));
            BiE2eAcc bi = cj.bi.computeIfAbsent(biId, id -> new BiE2eAcc(id, row.getBiUniqueIdent(), row.getBiName()));
            if (!bi.stepUids.contains(biStepUid)) {
                bi.stepUids.add(biStepUid);
                bi.steps.add(BiStepE2eDto.builder()
                        .uid(biStepUid)
                        .name(row.getBsName())
                        .e2eCodes(new ArrayList<>(e2eCodes))
                        .useCases(new ArrayList<>(useCases))
                        .build());
            }
        }
        return cjAcc.values().stream().map(CjE2eAcc::toDto).collect(Collectors.toList());
    }
}
