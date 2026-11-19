/*
 * Copyright (c) 2024 PJSC VimpelCom
 */

package ru.beeline.cxbackend.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import ru.beeline.cxbackend.client.DocumentClient;
import ru.beeline.cxbackend.domain.cj.CJ;
import ru.beeline.cxbackend.dto.CjBpmnCreateForm;
import ru.beeline.cxbackend.dto.CjIdResponseDto;
import ru.beeline.cxbackend.exception.BadGatewayException;
import ru.beeline.cxbackend.exception.BadRequestException;
import ru.beeline.cxbackend.exception.ForbiddenException;

import java.io.IOException;
import java.util.Arrays;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class CjBpmnCreateService {

    static final long MAX_BPMN_BYTES = 200L * 1024L;
    private static final String EDIT_ARTIFACT = "EDIT_ARTIFACT";

    private final CJimportFromBpmnService bpmnImportService;
    private final CJService cjService;
    private final DocumentClient documentClient;

    public CjIdResponseDto createFromBpmnFile(MultipartFile file, CjBpmnCreateForm form, Long userId, String userPermission) {
        requireEditArtifact(userPermission);
        byte[] content = readAndValidateFileMeta(file);
        bpmnImportService.validateFromBytes(content);

        CJ cj = cjService.createBpmnDraft(form, userId);
        Long cjId = cj.getId();
        log.info("BPMN create: CJ draft создан, cjId={}", cjId);

        try {
            documentClient.uploadCjBpmn(content, resolveFileName(file), cjId, userId);
        } catch (BadRequestException e) {
            cjService.softDeleteDraft(cjId);
            throw e;
        } catch (RuntimeException e) {
            log.error("BPMN create: сбой doc-service после создания CJ id={}", cjId, e);
            cjService.softDeleteDraft(cjId);
            if (e instanceof BadGatewayException) {
                throw e;
            }
            throw new BadGatewayException("Сервис документов недоступен", e);
        }

        try {
            bpmnImportService.importFromBpmnCreate(cjId, userId);
        } catch (RuntimeException e) {
            log.error("BPMN create: сбой применения структуры, cjId={}", cjId, e);
            throw new IllegalStateException(
                    "Ошибка применения BPMN для CJ id=" + cjId
                            + ". Повторите через PATCH /api/cx/v1/bpmn/cj/" + cjId
                            + (e.getMessage() == null ? "" : (": " + e.getMessage())),
                    e);
        }

        return new CjIdResponseDto(cjId);
    }

    private byte[] readAndValidateFileMeta(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("Файл BPMN обязателен");
        }
        String name = resolveFileName(file);
        if (!name.toLowerCase(Locale.ROOT).endsWith(".bpmn")) {
            throw new BadRequestException("Расширение файла не .bpmn");
        }
        if (file.getSize() > MAX_BPMN_BYTES) {
            throw new BadRequestException("Размер файла BPMN не должен превышать 200 КБ");
        }
        try {
            byte[] content = file.getBytes();
            if (content.length == 0) {
                throw new BadRequestException("Файл BPMN пуст");
            }
            if (content.length > MAX_BPMN_BYTES) {
                throw new BadRequestException("Размер файла BPMN не должен превышать 200 КБ");
            }
            return content;
        } catch (IOException e) {
            throw new BadRequestException("Не удалось прочитать файл BPMN");
        }
    }

    private static String resolveFileName(MultipartFile file) {
        String original = file.getOriginalFilename();
        if (original == null || original.isBlank()) {
            return "upload.bpmn";
        }
        int slash = Math.max(original.lastIndexOf('/'), original.lastIndexOf('\\'));
        return slash >= 0 ? original.substring(slash + 1) : original;
    }

    private void requireEditArtifact(String userPermission) {
        Set<String> permissions = parseHeaderList(userPermission);
        if (!permissions.contains(EDIT_ARTIFACT)) {
            throw new ForbiddenException("Требуется право EDIT_ARTIFACT");
        }
    }

    private static Set<String> parseHeaderList(String raw) {
        if (raw == null || raw.isBlank()) {
            return Set.of();
        }
        return Arrays.stream(raw.split(","))
                .map(String::trim)
                .map(token -> token.replace("[", "").replace("]", "").replace("\"", ""))
                .filter(token -> !token.isEmpty())
                .collect(Collectors.toSet());
    }
}
