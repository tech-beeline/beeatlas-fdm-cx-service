/*
 * Copyright (c) 2024 PJSC VimpelCom
 */
package ru.beeline.cxbackend.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.beeline.cxbackend.domain.bi.BiStep;
import ru.beeline.cxbackend.client.ProductClient;
import ru.beeline.cxbackend.client.ProjectClient;
import ru.beeline.cxbackend.dto.bistep.BiStepReferenceProcessDto;
import ru.beeline.cxbackend.dto.project.UseCaseCardDto;
import ru.beeline.cxbackend.exception.BadRequestException;
import ru.beeline.cxbackend.exception.NotFoundException;
import ru.beeline.cxbackend.repository.BiStepRepository;

import java.util.Comparator;
import java.util.Locale;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class BiStepReferenceProcessService {

    private final BiStepRepository biStepRepository;
    private final ProductClient productClient;
    private final ProjectClient projectClient;
    private final ObjectMapper objectMapper;

    @Transactional(readOnly = true)
    public BiStepReferenceProcessDto getByCode(String stepCode) {
        BiStep step = findStep(normalizeStepCode(stepCode));
        return new BiStepReferenceProcessDto(step.getReferenceProcessType(), step.getReferenceProcessCode());
    }

    @Transactional
    public BiStepReferenceProcessDto updateByCode(String stepCode, String body) {
        String normalizedStepCode = normalizeStepCode(stepCode);
        findStep(normalizedStepCode);
        JsonNode request = parseBody(body);
        if (!request.has("type") || !request.has("code")) {
            throw new BadRequestException("Поля type и code обязательны");
        }
        String type = readText(request.get("type"));
        String code = readText(request.get("code"));
        if ((type == null) != (code == null)) {
            throw new BadRequestException("Эталон задаётся парой type и code");
        }
        if (type != null) {
            type = type.toLowerCase(Locale.ROOT);
            code = switch (type) {
                case "e2e" -> productClient.getReferenceE2eByCode(code)
                        .filter(card -> matchesStep(card.getBiStepCode(), normalizedStepCode))
                        .map(card -> card.getCode())
                        .filter(savedCode -> !savedCode.isBlank())
                        .orElseThrow(BiStepReferenceProcessService::unrelatedProcess);
                case "use-case" -> projectClient.getReferenceUseCasesByCode(code).stream()
                        .filter(Objects::nonNull)
                        .filter(card -> matchesStep(card.getBiStepCode(), normalizedStepCode))
                        .filter(card -> card.getCode() != null && !card.getCode().isBlank())
                        .min(Comparator.comparing(UseCaseCardDto::getId, Comparator.nullsLast(Long::compareTo)))
                        .map(UseCaseCardDto::getCode)
                        .orElseThrow(BiStepReferenceProcessService::unrelatedProcess);
                default -> throw new BadRequestException("Тип эталона должен быть e2e или use-case");
            };
        }
        if (biStepRepository.updateReferenceProcessByCode(normalizedStepCode, type, code) == 0) {
            throw new NotFoundException("Шаг BI не найден");
        }
        return new BiStepReferenceProcessDto(type, code);
    }

    private JsonNode parseBody(String body) {
        if (body != null && !body.isBlank()) {
            try {
                JsonNode node = objectMapper.reader().with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS).readTree(body);
                if (node != null && node.isObject()) {
                    return node;
                }
            } catch (JsonProcessingException ignored) {
                // Некорректный JSON и отсутствующее тело имеют одинаковый ответ.
            }
        }
        throw new BadRequestException("Отсутствует тело запроса");
    }

    private static String readText(JsonNode node) {
        if (node.isNull()) {
            return null;
        }
        if (!node.isTextual()) {
            throw new BadRequestException("Поля type и code должны быть строкой или null");
        }
        String value = node.textValue().trim();
        return value.isEmpty() ? null : value;
    }

    private static boolean matchesStep(String biStepCode, String stepCode) {
        return biStepCode != null && biStepCode.trim().equalsIgnoreCase(stepCode);
    }

    private static BadRequestException unrelatedProcess() {
        return new BadRequestException("Эталон не ссылается на шаг");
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
