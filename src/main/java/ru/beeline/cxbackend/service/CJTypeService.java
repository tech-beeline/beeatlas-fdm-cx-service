/*
 * Copyright (c) 2024 PJSC VimpelCom
 */

package ru.beeline.cxbackend.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.beeline.cxbackend.domain.cj.CJType;
import ru.beeline.cxbackend.dto.CjTypeCreateRequestDto;
import ru.beeline.cxbackend.dto.CjTypeDto;
import ru.beeline.cxbackend.exception.BadRequestException;
import ru.beeline.cxbackend.exception.NotFoundException;
import ru.beeline.cxbackend.repository.CJRepository;
import ru.beeline.cxbackend.repository.CJTypeRepository;

import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class CJTypeService {

    private static final int MAX_CODE_LENGTH = 50;
    private static final int MAX_NAME_LENGTH = 100;

    private final CJTypeRepository typeRepository;
    private final CJRepository cjRepository;

    @Transactional(readOnly = true)
    public List<CjTypeDto> list() {
        List<CjTypeDto> types = typeRepository.findAllByOrderByIdAsc().stream()
                .map(type -> new CjTypeDto(type.getId(), type.getCode(), type.getName()))
                .collect(Collectors.toList());
        log.info("Список типов CJ: всего={}", types.size());
        return types;
    }

    @Transactional
    public Long create(CjTypeCreateRequestDto body) {
        String name = requireName(body);
        String code = requireCode(body);
        log.info("Создание типа CJ: code={}, name={}", code, name);
        if (typeRepository.existsByCodeIgnoreCase(code)) {
            throw new BadRequestException("Значение с кодом '" + code + "' уже существует в справочнике");
        }
        if (typeRepository.existsByNameIgnoreCase(name)) {
            throw new BadRequestException("Значение с названием '" + name + "' уже существует в справочнике");
        }

        CJType type = new CJType();
        type.setCode(code);
        type.setName(name);
        Long id = typeRepository.save(type).getId();
        log.info("Тип CJ создан: id={}, code={}, name={}", id, code, name);
        return id;
    }

    @Transactional
    public void delete(Long id) {
        if (!typeRepository.existsById(id)) {
            throw new NotFoundException("Тип CJ с id = " + id + " не найден");
        }
        log.info("Удаление типа CJ: id={}", id);
        List<Long> cjIds = cjRepository.findIdsByCjTypeId(id);
        if (cjIds != null && !cjIds.isEmpty()) {
            String ids = cjIds.stream().map(String::valueOf).collect(Collectors.joining(", "));
            throw new BadRequestException("Значение используется: есть CJ с данным типом: (" + ids + ")");
        }
        typeRepository.deleteById(id);
        log.info("Тип CJ удалён: id={}", id);
    }

    private String requireName(CjTypeCreateRequestDto body) {
        if (body == null || isBlank(body.getName())) {
            throw new BadRequestException("Название значения не передано");
        }
        String name = body.getName().trim();
        if (name.length() > MAX_NAME_LENGTH) {
            throw new BadRequestException("Название значения длиннее 100 символов");
        }
        return name;
    }

    private String requireCode(CjTypeCreateRequestDto body) {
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
