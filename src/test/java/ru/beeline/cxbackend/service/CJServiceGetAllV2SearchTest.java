/*
 * Copyright (c) 2024 PJSC VimpelCom
 */

package ru.beeline.cxbackend.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.modelmapper.ModelMapper;
import ru.beeline.cxbackend.domain.cj.CJ;
import ru.beeline.cxbackend.dto.CjResponseDtoV2;
import ru.beeline.cxbackend.repository.CJRepository;

import java.util.Date;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CJServiceGetAllV2SearchTest {

    @Mock
    private CJRepository cjRepository;

    @Mock
    private ModelMapper modelMapper;

    @InjectMocks
    private CJService service;

    @BeforeEach
    void mapDto() {
        lenient().when(modelMapper.map(any(CJ.class), eq(CjResponseDtoV2.class))).thenAnswer(invocation -> {
            CJ cj = invocation.getArgument(0);
            CjResponseDtoV2 dto = new CjResponseDtoV2();
            dto.setId(cj.getId());
            dto.setName(cj.getName());
            dto.setUniqueIdent(cj.getUniqueIdent());
            dto.setIdProductExt(cj.getIdProductExt());
            return dto;
        });
    }

    @Test
    void emptySearch_usesNameContains_andReturnsAllNonDeleted() {
        when(cjRepository.findAllByNameContainsIgnoreCase("")).thenReturn(List.of(
                cj(1L, "Alpha", "CJ.00000001", false, null),
                deleted(cj(2L, "Beta", "CJ.00000002", false, null))
        ));

        List<CjResponseDtoV2> result = service.getAllv2(null, "ALL", "   ");

        assertThat(result).extracting(CjResponseDtoV2::getId).containsExactly(1L);
        verify(cjRepository).findAllByNameContainsIgnoreCase("");
        verify(cjRepository, never()).findAllBySearchPattern(any());
    }

    @Test
    void search_trimsAndBuildsEscapedPattern_forNameUniqueIdentAndId() {
        when(cjRepository.findAllBySearchPattern("%CJ.00000123%")).thenReturn(List.of(
                cj(123L, "Journey", "CJ.00000123", false, null)
        ));

        List<CjResponseDtoV2> result = service.getAllv2(null, "ALL", "  CJ.00000123  ");

        assertThat(result).extracting(CjResponseDtoV2::getId).containsExactly(123L);
        verify(cjRepository).findAllBySearchPattern("%CJ.00000123%");
        verify(cjRepository, never()).findAllByNameContainsIgnoreCase(any());
    }

    @Test
    void search_escapesLikeSpecialChars() {
        when(cjRepository.findAllBySearchPattern("%100\\%\\_x\\\\y%")).thenReturn(List.of());

        service.getAllv2(null, "ALL", "100%_x\\y");

        verify(cjRepository).findAllBySearchPattern("%100\\%\\_x\\\\y%");
    }

    @Test
    void search_combinedWithProductIdAndSample_excludesDeleted() {
        when(cjRepository.findAllBySearchPattern("%sale%")).thenReturn(List.of(
                cj(1L, "Sale public", "CJ.1", false, 10L),
                cj(2L, "Sale draft", "CJ.2", true, 10L),
                cj(3L, "Sale other product", "CJ.3", false, 99L),
                deleted(cj(4L, "Sale deleted", "CJ.4", false, 10L))
        ));

        List<CjResponseDtoV2> result = service.getAllv2(10L, "PUBLIC", "sale");

        assertThat(result).extracting(CjResponseDtoV2::getId).containsExactly(1L);
    }

    @Test
    void v1_getAll_stillUsesOnlyNameSearch() {
        when(cjRepository.findAllByNameContainsIgnoreCase("123")).thenReturn(List.of(
                cj(1L, "has 123 in name", "CJ.9", false, null)
        ));

        List<?> result = service.getAll(null, "ALL", "123", 1L);

        assertThat(result).hasSize(1);
        verify(cjRepository).findAllByNameContainsIgnoreCase("123");
        verify(cjRepository, never()).findAllBySearchPattern(any());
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
