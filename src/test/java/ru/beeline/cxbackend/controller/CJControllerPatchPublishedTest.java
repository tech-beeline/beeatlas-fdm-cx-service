/*
 * Copyright (c) 2024 PJSC VimpelCom
 */

package ru.beeline.cxbackend.controller;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import ru.beeline.cxbackend.domain.cj.CJ;
import ru.beeline.cxbackend.service.CJService;
import ru.beeline.cxbackend.service.CJimportFromBpmnService;
import ru.beeline.cxbackend.service.CjAlertsService;
import ru.beeline.cxbackend.service.CjBpmnCreateService;
import ru.beeline.cxbackend.service.CjE2eService;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class CJControllerPatchPublishedTest {

    @Mock
    private CJService cjService;
    @Mock
    private CJimportFromBpmnService cJimportFromBpmnService;
    @Mock
    private CjBpmnCreateService cjBpmnCreateService;
    @Mock
    private CjAlertsService cjAlertsService;
    @Mock
    private CjE2eService cjE2eService;

    @InjectMocks
    private CJController controller;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new CustomExceptionHandler())
                .build();
    }

    @Test
    void patchPublished_withoutDraft_returns409() throws Exception {
        when(cjService.getById(10L)).thenReturn(CJ.builder().id(10L).bDraft(false).build());

        mockMvc.perform(patch("/api/cx/v1/product/cj/10")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"categories\":[]}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorMessage")
                        .value("CJ с id = 10 находится в статусе Опубликован. Редактирование невозможно."));

        verify(cjService, never()).patchCJ(any(), any());
    }

    @Test
    void patchPublished_withDraftFalse_returns409() throws Exception {
        when(cjService.getById(10L)).thenReturn(CJ.builder().id(10L).bDraft(false).build());

        mockMvc.perform(patch("/api/cx/v1/product/cj/10")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"draft\":false}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorMessage")
                        .value("CJ с id = 10 находится в статусе Опубликован. Редактирование невозможно."));

        verify(cjService, never()).patchCJ(any(), any());
    }
}
