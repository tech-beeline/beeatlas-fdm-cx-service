/*
 * Copyright (c) 2024 PJSC VimpelCom
 */

package ru.beeline.cxbackend.config;

import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.responses.ApiResponses;
import org.springdoc.core.customizers.OperationCustomizer;
import org.springframework.core.annotation.AnnotationUtils;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import ru.beeline.cxbackend.annotation.ApiErrorCodes;
import ru.beeline.cxbackend.dto.owners.ErrorMessageDto;

import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;

@Component
public class ApiErrorCodesCustomizer implements OperationCustomizer {

    private static final String APPLICATION_JSON = "application/json";

    @Override
    public Operation customize(Operation operation, HandlerMethod handlerMethod) {
        ApiErrorCodes annotation = AnnotationUtils.findAnnotation(handlerMethod.getMethod(), ApiErrorCodes.class);
        if (annotation == null) {
            annotation = AnnotationUtils.findAnnotation(handlerMethod.getBeanType(), ApiErrorCodes.class);
        }
        if (annotation == null) {
            return operation;
        }

        ApiResponses responses = operation.getResponses();
        if (responses == null) {
            responses = new ApiResponses();
            operation.setResponses(responses);
        }

        Set<String> allowedErrors = new HashSet<>();
        for (int code : annotation.value()) {
            if (code == 200 || code == 201) {
                continue;
            }
            allowedErrors.add(String.valueOf(code));
        }

        Iterator<Map.Entry<String, ApiResponse>> it = responses.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<String, ApiResponse> entry = it.next();
            String code = entry.getKey();
            if ("200".equals(code) || "201".equals(code) || "default".equals(code)) {
                continue;
            }
            if (!allowedErrors.contains(code)) {
                it.remove();
            }
        }

        Content jsonContent = errorContent();
        for (String code : allowedErrors) {
            ApiResponse existing = responses.get(code);
            String description = existing != null && existing.getDescription() != null
                    ? existing.getDescription()
                    : getMessage(Integer.parseInt(code));
            responses.addApiResponse(code, new ApiResponse()
                    .description(description)
                    .content(jsonContent));
        }

        return operation;
    }

    private Content errorContent() {
        Schema<?> jsonErrorSchema = new Schema<>()
                .type("object")
                .name(ErrorMessageDto.class.getSimpleName())
                .addProperty("errorMessage", new StringSchema().description("Сообщение об ошибке"));
        return new Content()
                .addMediaType(APPLICATION_JSON, new MediaType().schema(jsonErrorSchema));
    }

    private String getMessage(int code) {
        switch (code) {
            case 400: return "Неверные входные данные";
            case 401: return "Требуется аутентификация";
            case 403: return "Доступ запрещен / отсутствуют обязательные заголовки";
            case 404: return "Ресурс не найден";
            case 409: return "Конфликт данных";
            case 422: return "Ошибка валидации";
            case 500: return "Внутренняя ошибка сервера";
            case 502: return "Сервис product или project недоступен";
            case 503: return "Сервис недоступен";
            default:  return "Ошибка " + code;
        }
    }
}
