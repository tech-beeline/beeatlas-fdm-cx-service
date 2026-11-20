/*
 * Copyright (c) 2024 PJSC VimpelCom
 */

package ru.beeline.cxbackend.client;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;
import ru.beeline.cxbackend.dto.DocIdDTO;
import ru.beeline.cxbackend.dto.DocumentationTypeDTO;
import ru.beeline.cxbackend.exception.BadGatewayException;
import ru.beeline.cxbackend.exception.BadRequestException;
import ru.beeline.cxbackend.exception.NotFoundException;

import java.util.List;

import static ru.beeline.cxbackend.utils.Constant.USER_ID_HEADER;

@Slf4j
@Service
public class DocumentClient {

    private final RestTemplate restTemplate;

    private final String documentServiceUrl;

    public DocumentClient(@Value("${integration.document-server-url}") String documentServiceUrl,
                          RestTemplate restTemplate) {
        this.documentServiceUrl = documentServiceUrl;
        this.restTemplate = restTemplate;
    }

    public ResponseEntity<byte[]> getDocument(Long docId, Integer documentationTypeId, Long userId) {
        try {
            HttpHeaders headers = new HttpHeaders();
            if (userId != null) {
                headers.set(USER_ID_HEADER, userId.toString());
            }
            HttpEntity<String> entity = new HttpEntity<>(headers);
            log.info("get document: /api/v1/documents/" + documentationTypeId + "/" + docId);
            return restTemplate.exchange(documentServiceUrl + "/api/v1/documents/" + documentationTypeId + "/" + docId,
                    HttpMethod.GET,
                    entity,
                    new ParameterizedTypeReference<byte[]>() {
                    });
        } catch (HttpClientErrorException.NotFound e) {
            log.error("Запись с данным id не найдена: ", e);
            throw new NotFoundException("Документ не найден");
        } catch (Exception e) {
            log.error("Exception occurred: ", e);
            throw e;
        }
    }

    public ResponseEntity<byte[]> getDocumentByFileId(Long fileId, Long userId) {
        try {
            HttpHeaders headers = new HttpHeaders();
            if (userId != null) {
                headers.set(USER_ID_HEADER, userId.toString());
            }
            HttpEntity<String> entity = new HttpEntity<>(headers);
            log.info("get document by file id: /api/v1/documents/{}", fileId);
            return restTemplate.exchange(documentServiceUrl + "/api/v1/documents/" + fileId,
                    HttpMethod.GET,
                    entity,
                    new ParameterizedTypeReference<byte[]>() {
                    });
        } catch (HttpClientErrorException.NotFound e) {
            log.error("Документ с file id {} не найден: ", fileId, e);
            throw new NotFoundException("Документ не найден");
        } catch (Exception e) {
            log.error("Exception occurred: ", e);
            throw e;
        }
    }

    public List<DocumentationTypeDTO> getDocumentationType(String entityType) {
        try {
            HttpHeaders headers = new HttpHeaders();
            HttpEntity<String> entity = new HttpEntity<>(headers);
            log.info("get Documentation Type: /api/v1/documentations/" + entityType);
            return restTemplate.exchange(documentServiceUrl + "/api/v1/documentations/" + entityType,
                    HttpMethod.GET,
                    entity,
                    new ParameterizedTypeReference<List<DocumentationTypeDTO>>() {
                    }).getBody();
        } catch (HttpClientErrorException.NotFound e) {
            log.error("Запись с  не entityType: {} найдена: ", entityType, e);
            throw new NotFoundException(e.getMessage());
        } catch (Exception e) {
            log.error("Exception occurred: ", e);
            throw e;
        }
    }

    public DocIdDTO uploadCjBpmn(byte[] content, String fileName, Long targetId, Long userId) {
        if (content == null || content.length == 0) {
            throw new BadRequestException("Файл BPMN пуст");
        }
        if (targetId == null) {
            throw new BadRequestException("Не передан targetId для загрузки BPMN");
        }
        String safeName = (fileName == null || fileName.isBlank()) ? "upload.bpmn" : fileName;
        String url = UriComponentsBuilder
                .fromHttpUrl(documentServiceUrl + "/api/v1/documents/CJ_BPMN/bpmn")
                .queryParam("targetId", targetId)
                .toUriString();
        try {
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.MULTIPART_FORM_DATA);
            if (userId != null) {
                headers.set(USER_ID_HEADER, userId.toString());
            }
            headers.set(HttpHeaders.CONTENT_DISPOSITION, safeName);

            ByteArrayResource fileResource = new ByteArrayResource(content) {
                @Override
                public String getFilename() {
                    return safeName;
                }
            };
            MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
            body.add("file", fileResource);

            HttpEntity<MultiValueMap<String, Object>> entity = new HttpEntity<>(body, headers);
            log.info("upload CJ BPMN: {}, size={}", url, content.length);
            ResponseEntity<DocIdDTO> response = restTemplate.exchange(url, HttpMethod.POST, entity, DocIdDTO.class);
            DocIdDTO dto = response.getBody();
            if (dto == null || dto.getDocId() == null) {
                throw new BadGatewayException("Сервис документов вернул пустой docId");
            }
            return dto;
        } catch (HttpClientErrorException.BadRequest e) {
            throw new BadRequestException(e.getResponseBodyAsString() == null || e.getResponseBodyAsString().isBlank()
                    ? "Ошибка загрузки BPMN в document-service"
                    : e.getResponseBodyAsString());
        } catch (HttpClientErrorException.NotFound e) {
            throw new NotFoundException("Тип документации CJ_BPMN не найден");
        } catch (BadRequestException | NotFoundException | BadGatewayException e) {
            throw e;
        } catch (HttpServerErrorException e) {
            log.error("document-service 5xx при загрузке BPMN: {}", e.getMessage(), e);
            throw new BadGatewayException("Сервис документов недоступен", e);
        } catch (Exception e) {
            log.error("Ошибка загрузки BPMN в document-service: {}", e.getMessage(), e);
            throw new BadGatewayException("Сервис документов недоступен", e);
        }
    }
}
