package ru.beeline.cxbackend.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ru.beeline.cxbackend.domain.cj.CJCriteria;
import ru.beeline.cxbackend.dto.CjCriteriaDto;
import ru.beeline.cxbackend.repository.CJCriteriaRepository;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CJCriteriaServiceTest {

    @Mock
    private CJCriteriaRepository criteriaRepository;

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
