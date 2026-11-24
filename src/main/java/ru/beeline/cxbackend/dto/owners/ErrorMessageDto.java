package ru.beeline.cxbackend.dto.owners;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Schema(name = "ErrorMessageDto", description = "Сообщение об ошибке")
public class ErrorMessageDto {

    @Schema(description = "Текст ошибки", example = "Категория не найдена")
    private String errorMessage;
}

