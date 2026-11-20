package ru.beeline.cxbackend.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ru.beeline.cxbackend.domain.cj.CJStatus;
import ru.beeline.cxbackend.dto.CjStatusCreateRequestDto;
import ru.beeline.cxbackend.dto.CjStatusDto;
import ru.beeline.cxbackend.exception.BadRequestException;
import ru.beeline.cxbackend.exception.NotFoundException;
import ru.beeline.cxbackend.repository.CJRepository;
import ru.beeline.cxbackend.repository.CJStatusRepository;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CJStatusServiceTest {

    @Mock
    private CJStatusRepository statusRepository;

    @Mock
    private CJRepository cjRepository;

    @InjectMocks
    private CJStatusService service;

    @Test
    void list_returnsAllOrderedById() {
        when(statusRepository.findAllByOrderByIdAsc()).thenReturn(List.of(
                status(1L, "as_is", "Фактический (as is)"),
                status(2L, "dream", "Целевой (dream)")
        ));

        List<CjStatusDto> statuses = service.list();

        assertThat(statuses).hasSize(2);
        assertThat(statuses.get(0).getId()).isEqualTo(1L);
        assertThat(statuses.get(0).getCode()).isEqualTo("as_is");
        assertThat(statuses.get(0).getName()).isEqualTo("Фактический (as is)");
        assertThat(statuses.get(1).getCode()).isEqualTo("dream");
    }

    @Test
    void list_empty() {
        when(statusRepository.findAllByOrderByIdAsc()).thenReturn(List.of());

        assertThat(service.list()).isEmpty();
    }

    @Test
    void create_status() {
        when(statusRepository.existsByCodeIgnoreCase("custom")).thenReturn(false);
        when(statusRepository.existsByNameIgnoreCase("Свой")).thenReturn(false);
        when(statusRepository.save(any())).thenAnswer(invocation -> {
            CJStatus status = invocation.getArgument(0);
            status.setId(5L);
            return status;
        });

        Long id = service.create(request("  Свой  ", "  custom  "));

        assertThat(id).isEqualTo(5L);
        ArgumentCaptor<CJStatus> captor = ArgumentCaptor.forClass(CJStatus.class);
        verify(statusRepository).save(captor.capture());
        assertThat(captor.getValue().getCode()).isEqualTo("custom");
        assertThat(captor.getValue().getName()).isEqualTo("Свой");
    }

    @Test
    void create_blankName_returns400() {
        assertThatThrownBy(() -> service.create(request("  ", "custom")))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Название значения не передано");
        verify(statusRepository, never()).save(any());
    }

    @Test
    void create_blankCode_returns400() {
        assertThatThrownBy(() -> service.create(request("Свой", "  ")))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Код значения не передан");
        verify(statusRepository, never()).save(any());
    }

    @Test
    void create_codeLongerThan50_returns400() {
        assertThatThrownBy(() -> service.create(request("len_check", "c".repeat(51))))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Код значения длиннее 50 символов");
        verify(statusRepository, never()).save(any());
    }

    @Test
    void create_nameLongerThan100_returns400() {
        assertThatThrownBy(() -> service.create(request("n".repeat(101), "len_check")))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Название значения длиннее 100 символов");
        verify(statusRepository, never()).save(any());
    }

    @Test
    void create_duplicateCode_returns400() {
        when(statusRepository.existsByCodeIgnoreCase("as_is")).thenReturn(true);

        assertThatThrownBy(() -> service.create(request("Новое", "as_is")))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Значение с кодом 'as_is' уже существует в справочнике");
        verify(statusRepository, never()).save(any());
    }

    @Test
    void create_duplicateCodeIgnoreCase_returns400() {
        when(statusRepository.existsByCodeIgnoreCase("AS_IS")).thenReturn(true);

        assertThatThrownBy(() -> service.create(request("case_dup", "AS_IS")))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Значение с кодом 'AS_IS' уже существует в справочнике");
        verify(statusRepository, never()).save(any());
    }

    @Test
    void create_duplicateName_returns400() {
        when(statusRepository.existsByCodeIgnoreCase("custom")).thenReturn(false);
        when(statusRepository.existsByNameIgnoreCase("Фактический (as is)")).thenReturn(true);

        assertThatThrownBy(() -> service.create(request("Фактический (as is)", "custom")))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Значение с названием 'Фактический (as is)' уже существует в справочнике");
        verify(statusRepository, never()).save(any());
    }

    @Test
    void create_duplicateNameIgnoreCase_returns400() {
        when(statusRepository.existsByCodeIgnoreCase("custom")).thenReturn(false);
        when(statusRepository.existsByNameIgnoreCase("фактический (as is)")).thenReturn(true);

        assertThatThrownBy(() -> service.create(request("фактический (as is)", "custom")))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Значение с названием 'фактический (as is)' уже существует в справочнике");
        verify(statusRepository, never()).save(any());
    }

    @Test
    void delete_status() {
        when(statusRepository.existsById(5L)).thenReturn(true);
        when(cjRepository.findIdsByCjStatusId(5L)).thenReturn(List.of());

        service.delete(5L);

        verify(statusRepository).deleteById(5L);
    }

    @Test
    void delete_missingStatus_returns404() {
        when(statusRepository.existsById(9L)).thenReturn(false);

        assertThatThrownBy(() -> service.delete(9L))
                .isInstanceOf(NotFoundException.class)
                .hasMessage("Статус CJ с id = 9 не найден");
        verify(statusRepository, never()).deleteById(any());
    }

    @Test
    void delete_usedByCj_returns400() {
        when(statusRepository.existsById(5L)).thenReturn(true);
        when(cjRepository.findIdsByCjStatusId(5L)).thenReturn(List.of(10L, 12L));

        assertThatThrownBy(() -> service.delete(5L))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Значение используется: есть CJ с данным типом/статусом: (10, 12)");
        verify(statusRepository, never()).deleteById(any());
    }

    private static CjStatusCreateRequestDto request(String name, String code) {
        CjStatusCreateRequestDto body = new CjStatusCreateRequestDto();
        body.setName(name);
        body.setCode(code);
        return body;
    }

    private static CJStatus status(Long id, String code, String name) {
        CJStatus status = new CJStatus();
        status.setId(id);
        status.setCode(code);
        status.setName(name);
        return status;
    }
}
