/*
 * Copyright (c) 2024 PJSC VimpelCom
 */

package ru.beeline.cxbackend.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.beeline.cxbackend.domain.cj.CJStatus;
import ru.beeline.cxbackend.dto.CjStatusCreateRequestDto;
import ru.beeline.cxbackend.dto.CjStatusDto;
import ru.beeline.cxbackend.exception.BadRequestException;
import ru.beeline.cxbackend.exception.NotFoundException;
import ru.beeline.cxbackend.repository.CJRepository;
import ru.beeline.cxbackend.repository.CJStatusRepository;

import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class CJStatusService {

    private static final int MAX_CODE_LENGTH = 50;
    private static final int MAX_NAME_LENGTH = 100;

    private final CJStatusRepository statusRepository;
    private final CJRepository cjRepository;

    @Transactional(readOnly = true)
    public List<CjStatusDto> list() {
        List<CjStatusDto> statuses = statusRepository.findAllByOrderByIdAsc().stream()
                .map(status -> new CjStatusDto(status.getId(), status.getCode(), status.getName()))
                .collect(Collectors.toList());
        log.info("Список статусов CJ: всего={}", statuses.size());
        return statuses;
    }

    @Transactional
    public Long create(CjStatusCreateRequestDto body) {
        String name = requireName(body);
        String code = requireCode(body);
        log.info("Создание статуса CJ: code={}, name={}", code, name);
        if (statusRepository.existsByCodeIgnoreCase(code)) {
            throw new BadRequestException("Значение с кодом '" + code + "' уже существует в справочнике");
        }
        if (statusRepository.existsByNameIgnoreCase(name)) {
            throw new BadRequestException("Значение с названием '" + name + "' уже существует в справочнике");
        }

        CJStatus status = new CJStatus();
        status.setCode(code);
        status.setName(name);
        Long id = statusRepository.save(status).getId();
        log.info("Статус CJ создан: id={}, code={}, name={}", id, code, name);
        return id;
    }

    @Transactional
    public void delete(Long id) {
        if (!statusRepository.existsById(id)) {
            throw new NotFoundException("Статус CJ с id = " + id + " не найден");
        }
        log.info("Удаление статуса CJ: id={}", id);
        List<Long> cjIds = cjRepository.findIdsByCjStatusId(id);
        if (cjIds != null && !cjIds.isEmpty()) {
            String ids = cjIds.stream().map(String::valueOf).collect(Collectors.joining(", "));
            throw new BadRequestException("Значение используется: есть CJ с данным типом/статусом: (" + ids + ")");
        }
        statusRepository.deleteById(id);
        log.info("Статус CJ удалён: id={}", id);
    }

    private String requireName(CjStatusCreateRequestDto body) {
        if (body == null || isBlank(body.getName())) {
            throw new BadRequestException("Название значения не передано");
        }
        String name = body.getName().trim();
        if (name.length() > MAX_NAME_LENGTH) {
            throw new BadRequestException("Название значения длиннее 100 символов");
        }
        return name;
    }

    private String requireCode(CjStatusCreateRequestDto body) {
        if (body == null || isBlank(body.getCode())) {
            throw new BadRequestException("Код значения не передан");
        }
        String code = body.getCode().trim();
        if (code.length() > MAX_CODE_LENGTH) {
            throw new BadRequestException("Код значения длиннее 50 символов");
        }
        return code;
    }

    private boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }
}
