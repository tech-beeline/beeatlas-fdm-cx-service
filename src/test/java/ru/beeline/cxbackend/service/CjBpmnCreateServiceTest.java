/*
 * Copyright (c) 2024 PJSC VimpelCom
 */

package ru.beeline.cxbackend.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import ru.beeline.cxbackend.client.DocumentClient;
import ru.beeline.cxbackend.domain.cj.CJ;
import ru.beeline.cxbackend.dto.CjBpmnCreateForm;
import ru.beeline.cxbackend.dto.CjIdResponseDto;
import ru.beeline.cxbackend.dto.DocIdDTO;
import ru.beeline.cxbackend.exception.BadGatewayException;
import ru.beeline.cxbackend.exception.BadRequestException;
import ru.beeline.cxbackend.exception.ForbiddenException;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CjBpmnCreateServiceTest {

    @Mock
    private CJimportFromBpmnService bpmnImportService;
    @Mock
    private CJService cjService;
    @Mock
    private DocumentClient documentClient;

    @InjectMocks
    private CjBpmnCreateService service;

    @Test
    void happyPath_returns201BodyId() {
        MockMultipartFile file = bpmnFile("ok.bpmn", "<bpmn/>");
        CjBpmnCreateForm form = form("Смена тарифа");
        when(cjService.createBpmnDraft(form, 7L)).thenReturn(CJ.builder().id(42L).build());
        when(documentClient.uploadCjBpmn(any(), eq("ok.bpmn"), eq(42L), eq(7L)))
                .thenReturn(DocIdDTO.builder().docId(9).build());
        doNothing().when(bpmnImportService).validateFromBytes(any());
        doNothing().when(bpmnImportService).importFromBpmnCreate(42L, 7L);

        CjIdResponseDto result = service.createFromBpmnFile(file, form, 7L, "EDIT_ARTIFACT");

        assertThat(result.getId()).isEqualTo(42L);
        verify(bpmnImportService).validateFromBytes(any());
        verify(cjService).createBpmnDraft(form, 7L);
        verify(documentClient).uploadCjBpmn(any(), eq("ok.bpmn"), eq(42L), eq(7L));
        verify(bpmnImportService).importFromBpmnCreate(42L, 7L);
        verify(cjService, never()).softDeleteDraft(anyLong());
    }

    @Test
    void invalidBpmn_doesNotCreateCj() {
        MockMultipartFile file = bpmnFile("bad.bpmn", "<bad/>");
        doThrow(new BadRequestException("нет этапов")).when(bpmnImportService).validateFromBytes(any());

        assertThatThrownBy(() -> service.createFromBpmnFile(file, form("X"), 7L, "EDIT_ARTIFACT"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("нет этапов");

        verify(cjService, never()).createBpmnDraft(any(), anyLong());
        verify(documentClient, never()).uploadCjBpmn(any(), any(), anyLong(), anyLong());
    }

    @Test
    void missingPermission_forbidden() {
        MockMultipartFile file = bpmnFile("ok.bpmn", "<bpmn/>");

        assertThatThrownBy(() -> service.createFromBpmnFile(file, form("X"), 7L, "CREATE_ARTIFACT"))
                .isInstanceOf(ForbiddenException.class);

        verify(bpmnImportService, never()).validateFromBytes(any());
    }

    @Test
    void notBpmnExtension_400() {
        MockMultipartFile file = new MockMultipartFile("file", "x.xml", "application/xml", "<a/>".getBytes());

        assertThatThrownBy(() -> service.createFromBpmnFile(file, form("X"), 7L, "EDIT_ARTIFACT"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining(".bpmn");
    }

    @Test
    void tooLarge_400() {
        byte[] big = new byte[(int) CjBpmnCreateService.MAX_BPMN_BYTES + 1];
        MockMultipartFile file = new MockMultipartFile("file", "big.bpmn", "application/octet-stream", big);

        assertThatThrownBy(() -> service.createFromBpmnFile(file, form("X"), 7L, "EDIT_ARTIFACT"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("200 КБ");
    }

    @Test
    void docServiceFail_softDeletesDraft() {
        MockMultipartFile file = bpmnFile("ok.bpmn", "<bpmn/>");
        CjBpmnCreateForm form = form("Смена тарифа");
        when(cjService.createBpmnDraft(form, 7L)).thenReturn(CJ.builder().id(42L).build());
        doNothing().when(bpmnImportService).validateFromBytes(any());
        when(documentClient.uploadCjBpmn(any(), any(), eq(42L), eq(7L)))
                .thenThrow(new BadGatewayException("down"));

        assertThatThrownBy(() -> service.createFromBpmnFile(file, form, 7L, "EDIT_ARTIFACT"))
                .isInstanceOf(BadGatewayException.class);

        verify(cjService).softDeleteDraft(42L);
        verify(bpmnImportService, never()).importFromBpmnCreate(anyLong(), anyLong());
    }

    @Test
    void applyFail_keepsCjAndMentionsId() {
        MockMultipartFile file = bpmnFile("ok.bpmn", "<bpmn/>");
        CjBpmnCreateForm form = form("Смена тарифа");
        when(cjService.createBpmnDraft(form, 7L)).thenReturn(CJ.builder().id(42L).build());
        doNothing().when(bpmnImportService).validateFromBytes(any());
        when(documentClient.uploadCjBpmn(any(), any(), eq(42L), eq(7L)))
                .thenReturn(DocIdDTO.builder().docId(1).build());
        doThrow(new RuntimeException("parse fail")).when(bpmnImportService).importFromBpmnCreate(42L, 7L);

        assertThatThrownBy(() -> service.createFromBpmnFile(file, form, 7L, "EDIT_ARTIFACT"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("CJ id=42")
                .hasMessageContaining("PATCH");

        verify(cjService, never()).softDeleteDraft(anyLong());
    }

    private static MockMultipartFile bpmnFile(String name, String body) {
        return new MockMultipartFile("file", name, "application/octet-stream", body.getBytes(StandardCharsets.UTF_8));
    }

    private static CjBpmnCreateForm form(String name) {
        CjBpmnCreateForm form = new CjBpmnCreateForm();
        form.setName(name);
        return form;
    }
}
