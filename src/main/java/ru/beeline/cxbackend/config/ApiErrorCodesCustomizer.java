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
import org.springframework.core.Ordered;
import org.springframework.core.annotation.AnnotationUtils;
import org.springframework.core.annotation.Order;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import ru.beeline.cxbackend.annotation.ApiErrorCodes;
import ru.beeline.cxbackend.dto.owners.ErrorMessageDto;

import java.lang.reflect.Method;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
public class ApiErrorCodesCustomizer implements OperationCustomizer {

    private static final String APPLICATION_JSON = "application/json";

    @Override
    public Operation customize(Operation operation, HandlerMethod handlerMethod) {
        boolean emptyBody = isEmptyBody(handlerMethod.getMethod());
        if (emptyBody) {
            stripSuccessBody(operation);
        }

        ApiErrorCodes annotation = AnnotationUtils.findAnnotation(handlerMethod.getMethod(), ApiErrorCodes.class);
        if (annotation == null) {
            annotation = AnnotationUtils.findAnnotation(handlerMethod.getBeanType(), ApiErrorCodes.class);
        }

        ApiResponses responses = operation.getResponses();
        if (responses == null) {
            responses = new ApiResponses();
            operation.setResponses(responses);
        }

        if (annotation != null) {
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
                if (isSuccessOrDefault(code)) {
                    continue;
                }
                if (!allowedErrors.contains(code)) {
                    it.remove();
                }
            }

            for (String code : allowedErrors) {
                if (responses.get(code) == null) {
                    responses.addApiResponse(code, new ApiResponse().description(getMessage(Integer.parseInt(code))));
                }
            }
        }

        normalizeErrorBodies(responses);

        if (emptyBody) {
            stripSuccessBody(operation);
        }

        return operation;
    }

    private void normalizeErrorBodies(ApiResponses responses) {
        Content jsonContent = errorContent();
        for (Map.Entry<String, ApiResponse> entry : responses.entrySet()) {
            String code = entry.getKey();
            if (isSuccessOrDefault(code) || !code.matches("\\d{3}")) {
                continue;
            }
            int status = Integer.parseInt(code);
            if (status < 400) {
                continue;
            }
            ApiResponse response = entry.getValue();
            String description = response.getDescription() != null
                    ? response.getDescription()
                    : getMessage(status);
            response.setDescription(description);
            response.setContent(jsonContent);
        }
    }

    private static boolean isSuccessOrDefault(String code) {
        return "200".equals(code) || "201".equals(code) || "202".equals(code)
                || "204".equals(code) || "default".equals(code);
    }

    private static void stripSuccessBody(Operation operation) {
        if (operation == null || operation.getResponses() == null) {
            return;
        }
        for (String code : new String[]{"200", "201", "202", "204"}) {
            ApiResponse response = operation.getResponses().get(code);
            if (response != null) {
                response.setContent(null);
            }
        }
    }

    private static boolean isEmptyBody(Method method) {
        Class<?> raw = method.getReturnType();
        if (void.class.equals(raw) || Void.class.equals(raw)) {
            return true;
        }
        if (!ResponseEntity.class.isAssignableFrom(raw)) {
            return false;
        }
        String sig = method.toGenericString();
        if (sig.contains("ResponseEntity<java.lang.Void>") || sig.contains("ResponseEntity<Void>")) {
            return true;
        }
        Type generic = method.getGenericReturnType();
        if (generic instanceof ParameterizedType pt && pt.getActualTypeArguments().length == 1) {
            Type arg = pt.getActualTypeArguments()[0];
            return arg == Void.class || Void.TYPE.equals(arg);
        }
        return false;
    }

    private Content errorContent() {
        Schema<?> jsonErrorSchema = new Schema<>()
                .type("object")
                .name(ErrorMessageDto.class.getSimpleName())
                .addProperty("errorMessage", new StringSchema()
                        .description("Сообщение об ошибке")
                        .example("string"));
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
