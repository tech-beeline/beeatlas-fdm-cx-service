/*
 * Copyright (c) 2024 PJSC VimpelCom
 */

package ru.beeline.cxbackend.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import ru.beeline.cxbackend.domain.bi.BIChannelEnum;
import ru.beeline.cxbackend.domain.bi.BILink;

import java.sql.Date;
import java.util.List;

import static ru.beeline.cxbackend.utils.Constant.DATE_FORMAT;
import static ru.beeline.cxbackend.utils.Constant.DATE_TIMEZONE;

@Builder
@Setter
@Getter
@NoArgsConstructor
@AllArgsConstructor
public class BIDto {
    private Long id;
    private String uniqueIdent;
    private String name;
    private String descr;
    @Builder.Default
    private boolean isCommunal = false;
    @Builder.Default
    private boolean isTarget = false;
    @Builder.Default
    private boolean isDraft = false;
    private String touchPoints;
    private BIFeelingDto feelings;
    private String eaGuid;
    private Long productId;
    private String ownerRole;
    private String metrics;
    private Long authorId;
    @JsonFormat(pattern = DATE_FORMAT, timezone = DATE_TIMEZONE)
    private Date createdDate;
    @JsonFormat(pattern = DATE_FORMAT, timezone = DATE_TIMEZONE)
    private Date lastModifiedDate;
    private BIStatusDto status;
    private String clientScenario;
    private String ucsReaction;
    private List<BIParticipantsDto> participants;
    private List<BIChannelEnum> channel;
    private List<BILink> flowLink;
    private List<BILink> document;
    private List<BILink> mockupLink;
    private List<BiStepDto> biSteps;
}
