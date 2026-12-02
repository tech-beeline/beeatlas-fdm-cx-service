/*
 * Copyright (c) 2024 PJSC VimpelCom
 */

package ru.beeline.cxbackend.client;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.util.UriComponentsBuilder;
import ru.beeline.cxbackend.dto.bistep.BiStepUseCaseGroupDto;
import ru.beeline.cxbackend.dto.project.UseCaseCardDto;
import ru.beeline.cxbackend.exception.BadGatewayException;

import java.util.Collections;
import java.util.List;

@Slf4j
@Service
public class ProjectClient {

    private final RestTemplate restTemplate;
    private final String projectServerUrl;

    public ProjectClient(@Value("${integration.project-server-url}") String projectServerUrl,
                         RestTemplate restTemplate) {
        this.projectServerUrl = projectServerUrl;
        this.restTemplate = restTemplate;
    }

    public List<UseCaseCardDto> getReferenceUseCasesByCode(String code) {
        try {
            var uri = UriComponentsBuilder.fromUriString(projectServerUrl)
                    .path("/api/v1/use-case/by-code/{code}").encode().buildAndExpand(code).toUri();
            ResponseEntity<List<UseCaseCardDto>> response = restTemplate.exchange(uri, HttpMethod.GET, null,
                    new ParameterizedTypeReference<>() {});
            if (response.getStatusCode() != HttpStatus.OK || response.getBody() == null) {
                throw new BadGatewayException("Не удалось проверить эталон");
            }
            return response.getBody();
        } catch (HttpClientErrorException.NotFound e) {
            return List.of();
        } catch (org.springframework.web.client.RestClientException e) {
            throw new BadGatewayException("Не удалось проверить эталон", e);
        }
    }

    public List<UseCaseCardDto> getUseCases() {
        try {
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            String url = projectServerUrl + "/api/v1/use-case";
            log.info("Запрос каталога use-case в Project: {}", url);
            ResponseEntity<List<UseCaseCardDto>> response = restTemplate.exchange(
                    url,
                    HttpMethod.GET,
                    new HttpEntity<>(headers),
                    new ParameterizedTypeReference<>() {
                    });
            List<UseCaseCardDto> body = response.getBody();
            return body != null ? body : Collections.emptyList();
        } catch (HttpClientErrorException e) {
            log.error("Ошибка ответа Project при запросе use-case: {}", e.getMessage());
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Project service error", e);
        } catch (Exception e) {
            log.error("Не удалось вызвать Project для use-case: {}", e.getMessage());
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Project service unavailable", e);
        }
    }

    public List<BiStepUseCaseGroupDto> getUseCasesByBiStepCodes(List<String> biStepCodes) {
        try {
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            String url = projectServerUrl + "/api/v1/project/use-cases/by-bi-step-codes";
            log.info("Запрос use-cases by-bi-step-codes в Project: {}, codesCount={}", url, biStepCodes.size());
            ResponseEntity<List<BiStepUseCaseGroupDto>> response = restTemplate.exchange(
                    url,
                    HttpMethod.POST,
                    new HttpEntity<>(biStepCodes, headers),
                    new ParameterizedTypeReference<>() {
                    });
            List<BiStepUseCaseGroupDto> body = response.getBody();
            if (body == null) {
                throw new BadGatewayException("Сервис project недоступен");
            }
            return body;
        } catch (BadGatewayException e) {
            throw e;
        } catch (Exception e) {
            log.error("Ошибка Project при запросе use-cases by-bi-step-codes: {}", e.getMessage());
            throw new BadGatewayException("Сервис project недоступен", e);
        }
    }
}
