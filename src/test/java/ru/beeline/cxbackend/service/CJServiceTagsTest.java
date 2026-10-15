/*
 * Copyright (c) 2024 PJSC VimpelCom
 */

package ru.beeline.cxbackend.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ru.beeline.cxbackend.repository.CJTagRepository;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CJServiceTagsTest {

    @Mock
    private CJTagRepository cjTagRepository;

    @InjectMocks
    private CJService service;

    @Test
    void getAllTagNames_returnsDeduplicatedNamesFromRepository() {
        when(cjTagRepository.findAllDistinctNames())
                .thenReturn(List.of("billing", "checkout", "support"));

        List<String> result = service.getAllTagNames();

        assertThat(result).containsExactly("billing", "checkout", "support");
        verify(cjTagRepository).findAllDistinctNames();
    }

    @Test
    void getAllTagNames_noTags_returnsEmptyList() {
        when(cjTagRepository.findAllDistinctNames()).thenReturn(List.of());

        List<String> result = service.getAllTagNames();

        assertThat(result).isNotNull();
        assertThat(result).isEmpty();
        verify(cjTagRepository).findAllDistinctNames();
        verifyNoMoreInteractions(cjTagRepository);
    }
}
