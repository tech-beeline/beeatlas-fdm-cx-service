package ru.beeline.cxbackend.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ru.beeline.cxbackend.domain.cj.CJCriteria;
import ru.beeline.cxbackend.dto.CjCriteriaDto;
import ru.beeline.cxbackend.exception.BadRequestException;
import ru.beeline.cxbackend.exception.NotFoundException;
import ru.beeline.cxbackend.repository.CJCriteriaRepository;
import ru.beeline.cxbackend.repository.CJCriteriaValueRepository;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CJCriteriaServiceTest {

    @Mock
    private CJCriteriaRepository criteriaRepository;

    @Mock
    private CJCriteriaValueRepository criteriaValueRepository;

    @InjectMocks
    private CJCriteriaService service;

    @Test
    void list_returnsAllOrderedById() {
        when(criteriaRepository.findAllByOrderByIdAsc()).thenReturn(List.of(
                criteria(1, "criticality", "Критичность", "evaluative", 4, null, false, "Стандартный", "Критичный")
        ));

        List<CjCriteriaDto> result = service.list();

        assertThat(result).hasSize(1);
        CjCriteriaDto dto = result.get(0);
        assertThat(dto.getId()).isEqualTo(1);
        assertThat(dto.getName()).isEqualTo("criticality");
        assertThat(dto.getDescription()).isEqualTo("Критичность");
        assertThat(dto.getType()).isEqualTo("evaluative");
        assertThat(dto.getInterval()).isEqualTo(4);
        assertThat(dto.getThreshold()).isNull();
        assertThat(dto.getRevers()).isFalse();
        assertThat(dto.getMinDesc()).isEqualTo("Стандартный");
        assertThat(dto.getMaxDesc()).isEqualTo("Критичный");
    }

    @Test
    void list_empty() {
        when(criteriaRepository.findAllByOrderByIdAsc()).thenReturn(List.of());

        assertThat(service.list()).isEmpty();
    }

    @Test
    void upsert_createsWhenNotFound() {
        when(criteriaRepository.findByNameIgnoreCase("criticality")).thenReturn(Optional.empty());
        when(criteriaRepository.save(any())).thenAnswer(invocation -> {
            CJCriteria entity = invocation.getArgument(0);
            entity.setId(1);
            return entity;
        });

        CjCriteriaDto result = service.upsert(request("criticality", "Критичность", "evaluative", 4, null, false));

        assertThat(result.getId()).isEqualTo(1);
        assertThat(result.getName()).isEqualTo("criticality");
        assertThat(result.getType()).isEqualTo("evaluative");
        ArgumentCaptor<CJCriteria> captor = ArgumentCaptor.forClass(CJCriteria.class);
        verify(criteriaRepository).save(captor.capture());
        assertThat(captor.getValue().getName()).isEqualTo("criticality");
        assertThat(captor.getValue().getThreshold()).isNull();
    }

    @Test
    void upsert_updatesExistingWithoutChangingCode() {
        CJCriteria existing = criteria(1, "criticality", "Старое", "continuous", 2, 1, true, "min", "max");
        when(criteriaRepository.findByNameIgnoreCase("CRITICALITY")).thenReturn(Optional.of(existing));
        when(criteriaRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        CjCriteriaDto result = service.upsert(request("CRITICALITY", "Критичность", "evaluative", 4, null, false));

        assertThat(result.getId()).isEqualTo(1);
        assertThat(result.getName()).isEqualTo("criticality");
        assertThat(existing.getName()).isEqualTo("criticality");
        assertThat(existing.getDescription()).isEqualTo("Критичность");
        assertThat(existing.getType()).isEqualTo("evaluative");
        assertThat(existing.getInterval()).isEqualTo(4);
        assertThat(existing.getThreshold()).isNull();
        assertThat(existing.getRevers()).isFalse();
        assertThat(existing.getMinDesc()).isEqualTo("Стандартный");
        assertThat(existing.getMaxDesc()).isEqualTo("Критичный");
        verify(criteriaRepository).save(existing);
    }

    @Test
    void upsert_blankRequired_returns400() {
        assertThatThrownBy(() -> service.upsert(request("  ", "Критичность", "evaluative", 4, null, false)))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Тело запроса невалидно: обязательные поля отсутствуют или пустые");
        verify(criteriaRepository, never()).save(any());
    }

    @Test
    void upsert_invalidType_returns400() {
        assertThatThrownBy(() -> service.upsert(request("criticality", "Критичность", "unknown", 4, null, false)))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Тип метрики должен быть continuous, evaluative или discrete");
        verify(criteriaRepository, never()).save(any());
    }

    @Test
    void upsert_intervalLessThanOne_returns400() {
        assertThatThrownBy(() -> service.upsert(request("criticality", "Критичность", "evaluative", 0, null, false)))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("interval должен быть не меньше 1");
        verify(criteriaRepository, never()).save(any());
    }

    @Test
    void upsert_nullBody_returns400() {
        assertThatThrownBy(() -> service.upsert(null))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Тело запроса невалидно: обязательные поля отсутствуют или пустые");
        verify(criteriaRepository, never()).save(any());
    }

    @Test
    void delete_unusedCriteria() {
        when(criteriaRepository.existsById(1)).thenReturn(true);
        when(criteriaValueRepository.findCjIdsByCriteriaId(1)).thenReturn(List.of());

        service.delete(1);

        verify(criteriaRepository).deleteById(1);
    }

    @Test
    void delete_missingCriteria_returns404() {
        when(criteriaRepository.existsById(9)).thenReturn(false);

        assertThatThrownBy(() -> service.delete(9))
                .isInstanceOf(NotFoundException.class)
                .hasMessage("Критерий с id = 9 не найден");
        verify(criteriaRepository, never()).deleteById(anyInt());
        verify(criteriaValueRepository, never()).findCjIdsByCriteriaId(anyInt());
    }

    @Test
    void delete_usedByCj_returns400() {
        when(criteriaRepository.existsById(1)).thenReturn(true);
        when(criteriaValueRepository.findCjIdsByCriteriaId(1)).thenReturn(List.of(10L, 12L));

        assertThatThrownBy(() -> service.delete(1))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Значение используется: критерий оценён в CJ: (10, 12)");
        verify(criteriaRepository, never()).deleteById(anyInt());
    }

    private static CjCriteriaDto request(String name,
                                         String description,
                                         String type,
                                         Integer interval,
                                         Integer threshold,
                                         Boolean revers) {
        return new CjCriteriaDto(null, name, description, type, interval, threshold, revers, "Стандартный", "Критичный");
    }

    private static CJCriteria criteria(Integer id,
                                       String name,
                                       String description,
                                       String type,
                                       Integer interval,
                                       Integer threshold,
                                       Boolean revers,
                                       String minDesc,
                                       String maxDesc) {
        return CJCriteria.builder()
                .id(id)
                .name(name)
                .description(description)
                .type(type)
                .interval(interval)
                .threshold(threshold)
                .revers(revers)
                .minDesc(minDesc)
                .maxDesc(maxDesc)
                .build();
    }
}
