package ru.beeline.cxbackend.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Schema(name = "LinkDTO", description = "Ссылка карточки CJ")
public class LinkDTO {

    @Schema(description = "Описание ссылки", example = "БФТ процесса")
    private String descr;

    @Schema(description = "URL ссылки", example = "https://example.com/bfd")
    private String url;
}
