package ru.beeline.cxbackend.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.modelmapper.ModelMapper;
import ru.beeline.cxbackend.domain.cj.CJ;
import ru.beeline.cxbackend.dto.CjPageDto;
import ru.beeline.cxbackend.dto.CjResponseDtoV2;
import ru.beeline.cxbackend.exception.BadRequestException;
import ru.beeline.cxbackend.repository.CJRepository;

import java.util.Date;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CJServiceGetAllV3Test {

    @Mock
    private CJRepository cjRepository;

    @Mock
    private ModelMapper modelMapper;

    @InjectMocks
    private CJService service;

    @BeforeEach
    void mapIdAndName() {
        lenient().when(modelMapper.map(any(CJ.class), eq(CjResponseDtoV2.class))).thenAnswer(invocation -> {
            CJ cj = invocation.getArgument(0);
            CjResponseDtoV2 dto = new CjResponseDtoV2();
            dto.setId(cj.getId());
            dto.setName(cj.getName());
            dto.setUniqueIdent(cj.getUniqueIdent());
            return dto;
        });
    }

    @Test
    void page_limitAndNextOffset_doNotRepeatIds() {
        when(cjRepository.findAllByNameContainsIgnoreCase("")).thenReturn(List.of(
                cj(1L, "a", null, false, null),
                cj(12L, "b", null, false, null),
                cj(7L, "c", null, false, null)
        ));

        CjPageDto first = service.getAllv3(null, "ALL", "", "2", "0");
        CjPageDto second = service.getAllv3(null, "ALL", "", "2", "2");

        assertThat(first.getTotal()).isEqualTo(3);
        assertThat(first.getItems()).extracting(CjResponseDtoV2::getId).containsExactly(12L, 7L);
        assertThat(second.getTotal()).isEqualTo(3);
        assertThat(second.getItems()).extracting(CjResponseDtoV2::getId).containsExactly(1L);
    }

    @Test
    void search_matchesNameOrUniqueIdent() {
        when(cjRepository.findAllByNameContainsIgnoreCase("sale")).thenReturn(List.of(
                cj(2L, "Sale", "other", false, null)
        ));
        when(cjRepository.findAllByUniqueIdentContainsIgnoreCase("sale")).thenReturn(List.of(
                cj(5L, "Другое", "pre-SALE", false, null)
        ));

        CjPageDto page = service.getAllv3(null, "ALL", "sale", null, null);

        assertThat(page.getTotal()).isEqualTo(2);
        assertThat(page.getItems()).extracting(CjResponseDtoV2::getId).containsExactly(5L, 2L);
    }

    @Test
    void filters_applyBeforeSlice() {
        when(cjRepository.findAllByNameContainsIgnoreCase("")).thenReturn(List.of(
                cj(3L, "a", null, false, 9L),
                deleted(cj(8L, "b", null, false, 9L)),
                cj(4L, "c", null, true, 9L),
                cj(6L, "d", null, false, 1L)
        ));

        CjPageDto page = service.getAllv3(9L, "PUBLIC", "", "10", "0");

        assertThat(page.getTotal()).isEqualTo(1);
        assertThat(page.getItems()).extracting(CjResponseDtoV2::getId).containsExactly(3L);
    }

    @Test
    void withoutLimitAndOffset_returnsWholeList() {
        when(cjRepository.findAllByNameContainsIgnoreCase("")).thenReturn(List.of(
                cj(2L, "a", null, false, null),
                cj(4L, "b", null, false, null)
        ));

        CjPageDto page = service.getAllv3(null, "ALL", "", null, null);

        assertThat(page.getTotal()).isEqualTo(2);
        assertThat(page.getItems()).extracting(CjResponseDtoV2::getId).containsExactly(4L, 2L);
    }

    @Test
    void offsetBeyondTotal_returnsEmptyItems() {
        when(cjRepository.findAllByNameContainsIgnoreCase("")).thenReturn(List.of(
                cj(2L, "a", null, false, null)
        ));

        CjPageDto page = service.getAllv3(null, "ALL", "", "10", "5");

        assertThat(page.getTotal()).isEqualTo(1);
        assertThat(page.getItems()).isEmpty();
    }

    @Test
    void invalidLimitAndOffset_return400() {
        assertThatThrownBy(() -> service.getAllv3(null, "ALL", "", "0", "0"))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("limit должен быть целым числом от 1");
        assertThatThrownBy(() -> service.getAllv3(null, "ALL", "", "1", "-1"))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("offset должен быть целым числом от 0");
        assertThatThrownBy(() -> service.getAllv3(null, "ALL", "", "1.5", "0"))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("limit должен быть целым числом от 1");
    }

    private static CJ cj(Long id, String name, String uniqueIdent, boolean draft, Long productId) {
        CJ cj = new CJ();
        cj.setId(id);
        cj.setName(name);
        cj.setUniqueIdent(uniqueIdent);
        cj.setBDraft(draft);
        cj.setIdProductExt(productId);
        return cj;
    }

    private static CJ deleted(CJ cj) {
        cj.setDeletedDate(new Date());
        return cj;
    }
}
