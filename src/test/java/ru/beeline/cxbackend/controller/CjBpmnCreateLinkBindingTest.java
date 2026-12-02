/*
 * Copyright (c) 2024 PJSC VimpelCom
 */

package ru.beeline.cxbackend.controller;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import ru.beeline.cxbackend.dto.CjBpmnCreateForm;
import ru.beeline.cxbackend.dto.CjIdResponseDto;
import ru.beeline.cxbackend.service.CJService;
import ru.beeline.cxbackend.service.CJimportFromBpmnService;
import ru.beeline.cxbackend.service.CjAlertsService;
import ru.beeline.cxbackend.service.CjBpmnCreateService;
import ru.beeline.cxbackend.service.CjE2eService;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class CjBpmnCreateLinkBindingTest {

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
    void multipart_linkAsJsonString_bindsAndReachesService() throws Exception {
        when(cjBpmnCreateService.createFromBpmnFile(any(), any(), eq(7L)))
                .thenReturn(new CjIdResponseDto(42L));

        MockMultipartFile file = new MockMultipartFile(
                "file", "ok.bpmn", "application/octet-stream", "<bpmn/>".getBytes());

        mockMvc.perform(multipart("/api/cx/v1/bpmn/cj")
                        .file(file)
                        .param("name", "Смена тарифа")
                        .param("link", "[{\"url\":\"https://example.com/bfd\",\"descr\":\"БФТ процесса\"}]")
                        .header("user-id", "7")
                        .contentType(MediaType.MULTIPART_FORM_DATA))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(42));

        ArgumentCaptor<CjBpmnCreateForm> formCaptor = ArgumentCaptor.forClass(CjBpmnCreateForm.class);
        verify(cjBpmnCreateService).createFromBpmnFile(any(), formCaptor.capture(), eq(7L));
        assertThat(formCaptor.getValue().getLink())
                .isEqualTo("[{\"url\":\"https://example.com/bfd\",\"descr\":\"БФТ процесса\"}]");
    }

    @Test
    void multipart_withoutLink_ok() throws Exception {
        when(cjBpmnCreateService.createFromBpmnFile(any(), any(), eq(7L)))
                .thenReturn(new CjIdResponseDto(1L));

        MockMultipartFile file = new MockMultipartFile(
                "file", "ok.bpmn", "application/octet-stream", "<bpmn/>".getBytes());

        mockMvc.perform(multipart("/api/cx/v1/bpmn/cj")
                        .file(file)
                        .param("name", "Без ссылок")
                        .header("user-id", "7")
                        .contentType(MediaType.MULTIPART_FORM_DATA))
                .andExpect(status().isCreated());

        ArgumentCaptor<CjBpmnCreateForm> formCaptor = ArgumentCaptor.forClass(CjBpmnCreateForm.class);
        verify(cjBpmnCreateService).createFromBpmnFile(any(), formCaptor.capture(), eq(7L));
        assertThat(formCaptor.getValue().getLink()).isNull();
    }
}
