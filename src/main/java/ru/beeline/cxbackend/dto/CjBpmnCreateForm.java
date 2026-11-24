/*
 * Copyright (c) 2024 PJSC VimpelCom
 */

package ru.beeline.cxbackend.dto;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;
import org.springframework.format.annotation.DateTimeFormat;
import ru.beeline.cxbackend.exception.BadRequestException;

import java.time.LocalDate;
import java.util.List;

@Getter
@Setter
public class CjBpmnCreateForm {

    private static final ObjectMapper LINK_MAPPER = new ObjectMapper();

    private String name;
    private String userPortrait;
    private Long idProduct;
    private Long businessOwner;
    private List<Long> techOwners;
    private List<String> tags;
    private Long cjType;
    private Long cjStatus;
    @DateTimeFormat(pattern = "yyyy-MM-dd")
    private LocalDate dateStartPlan;
    @DateTimeFormat(pattern = "yyyy-MM-dd")
    private LocalDate dateEndPlan;
    private String userStory;
    private List<Long> categories;

    @Setter(AccessLevel.NONE)
    private List<LinkDTO> link;

    public void setUser_portrait(String userPortrait) {
        this.userPortrait = userPortrait;
    }

    public void setId_product(Long idProduct) {
        this.idProduct = idProduct;
    }

    public void setLink(List<LinkDTO> link) {
        this.link = link;
    }

    public void setLink(String linkJson) {
        if (linkJson == null || linkJson.isBlank()) {
            this.link = null;
            return;
        }
        try {
            this.link = LINK_MAPPER.readValue(linkJson, new TypeReference<List<LinkDTO>>() {});
        } catch (Exception e) {
            throw new BadRequestException("Некорректный формат поля link");
        }
    }
}
