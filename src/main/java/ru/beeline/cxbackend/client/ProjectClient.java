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
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import ru.beeline.cxbackend.dto.bistep.BiStepUseCaseGroupDto;
import ru.beeline.cxbackend.exception.BadGatewayException;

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
