package ru.beeline.cxbackend.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ru.beeline.cxbackend.domain.cj.CJType;
import ru.beeline.cxbackend.dto.CjTypeCreateRequestDto;
import ru.beeline.cxbackend.dto.CjTypeDto;
import ru.beeline.cxbackend.exception.BadRequestException;
import ru.beeline.cxbackend.exception.NotFoundException;
import ru.beeline.cxbackend.repository.CJRepository;
import ru.beeline.cxbackend.repository.CJTypeRepository;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CJTypeServiceTest {

    @Mock
    private CJTypeRepository typeRepository;

    @Mock
    private CJRepository cjRepository;

    @InjectMocks
    private CJTypeService service;

    @Test
    void list_returnsAllOrderedById() {
        when(typeRepository.findAllByOrderByIdAsc()).thenReturn(List.of(
                type(1L, "informational", "Информационный"),
                type(2L, "transactional", "Транзакционный")
        ));

        List<CjTypeDto> types = service.list();

        assertThat(types).hasSize(2);
        assertThat(types.get(0).getId()).isEqualTo(1L);
        assertThat(types.get(0).getCode()).isEqualTo("informational");
        assertThat(types.get(0).getName()).isEqualTo("Информационный");
        assertThat(types.get(1).getCode()).isEqualTo("transactional");
    }

    @Test
    void list_empty() {
        when(typeRepository.findAllByOrderByIdAsc()).thenReturn(List.of());

        assertThat(service.list()).isEmpty();
    }

    @Test
    void create_type() {
        when(typeRepository.existsByCodeIgnoreCase("custom")).thenReturn(false);
        when(typeRepository.existsByNameIgnoreCase("Свой")).thenReturn(false);
        when(typeRepository.save(any())).thenAnswer(invocation -> {
            CJType type = invocation.getArgument(0);
            type.setId(5L);
            return type;
        });

        Long id = service.create(request("  Свой  ", "  custom  "));

        assertThat(id).isEqualTo(5L);
        ArgumentCaptor<CJType> captor = ArgumentCaptor.forClass(CJType.class);
        verify(typeRepository).save(captor.capture());
        assertThat(captor.getValue().getCode()).isEqualTo("custom");
        assertThat(captor.getValue().getName()).isEqualTo("Свой");
    }

    @Test
    void create_blankName_returns400() {
        assertThatThrownBy(() -> service.create(request("  ", "custom")))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Название значения не передано");
        verify(typeRepository, never()).save(any());
    }

    @Test
    void create_blankCode_returns400() {
        assertThatThrownBy(() -> service.create(request("Свой", "  ")))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Код значения не передан");
        verify(typeRepository, never()).save(any());
    }

    @Test
    void create_codeLongerThan50_returns400() {
        assertThatThrownBy(() -> service.create(request("len_check", "c".repeat(51))))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Код значения длиннее 50 символов");
        verify(typeRepository, never()).save(any());
    }

    @Test
    void create_nameLongerThan100_returns400() {
        assertThatThrownBy(() -> service.create(request("n".repeat(101), "len_check")))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Название значения длиннее 100 символов");
        verify(typeRepository, never()).save(any());
    }

    @Test
    void create_duplicateCode_returns400() {
        when(typeRepository.existsByCodeIgnoreCase("informational")).thenReturn(true);

        assertThatThrownBy(() -> service.create(request("Новое", "informational")))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Значение с кодом 'informational' уже существует в справочнике");
        verify(typeRepository, never()).save(any());
    }

    @Test
    void create_duplicateCodeIgnoreCase_returns400() {
        when(typeRepository.existsByCodeIgnoreCase("INFORMATIONAL")).thenReturn(true);

        assertThatThrownBy(() -> service.create(request("case_dup", "INFORMATIONAL")))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Значение с кодом 'INFORMATIONAL' уже существует в справочнике");
        verify(typeRepository, never()).save(any());
    }

    @Test
    void create_duplicateName_returns400() {
        when(typeRepository.existsByCodeIgnoreCase("custom")).thenReturn(false);
        when(typeRepository.existsByNameIgnoreCase("Информационный")).thenReturn(true);

        assertThatThrownBy(() -> service.create(request("Информационный", "custom")))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Значение с названием 'Информационный' уже существует в справочнике");
        verify(typeRepository, never()).save(any());
    }

    @Test
    void create_duplicateNameIgnoreCase_returns400() {
        when(typeRepository.existsByCodeIgnoreCase("custom")).thenReturn(false);
        when(typeRepository.existsByNameIgnoreCase("информационный")).thenReturn(true);

        assertThatThrownBy(() -> service.create(request("информационный", "custom")))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Значение с названием 'информационный' уже существует в справочнике");
        verify(typeRepository, never()).save(any());
    }

    @Test
    void delete_type() {
        when(typeRepository.existsById(5L)).thenReturn(true);
        when(cjRepository.findIdsByCjTypeId(5L)).thenReturn(List.of());

        service.delete(5L);

        verify(typeRepository).deleteById(5L);
    }

    @Test
    void delete_missingType_returns404() {
        when(typeRepository.existsById(9L)).thenReturn(false);

        assertThatThrownBy(() -> service.delete(9L))
                .isInstanceOf(NotFoundException.class)
                .hasMessage("Тип CJ с id = 9 не найден");
        verify(typeRepository, never()).deleteById(any());
    }

    @Test
    void delete_usedByCj_returns400() {
        when(typeRepository.existsById(5L)).thenReturn(true);
        when(cjRepository.findIdsByCjTypeId(5L)).thenReturn(List.of(10L, 12L));

        assertThatThrownBy(() -> service.delete(5L))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Значение используется: есть CJ с данным типом: (10, 12)");
        verify(typeRepository, never()).deleteById(any());
    }

    private static CjTypeCreateRequestDto request(String name, String code) {
        CjTypeCreateRequestDto body = new CjTypeCreateRequestDto();
        body.setName(name);
        body.setCode(code);
        return body;
    }

    private static CJType type(Long id, String code, String name) {
        CJType type = new CJType();
        type.setId(id);
        type.setCode(code);
        type.setName(name);
        return type;
    }
}
