package com.example.simpleoa.dto;

import com.example.simpleoa.model.PersonnelStatus;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

import java.util.Date;

/**
 * 人员状态更新请求DTO
 * 用于PATCH /api/users/{id}/personnel-status端点
 */
@Data
public class PersonnelStatusUpdateDTO {
    
    /**
     * 新的人员状态
     */
    @JsonProperty("personnelStatus")
    private PersonnelStatus status;
    
    /**
     * 变更原因（必填）
     */
    @JsonProperty("changeReason")
    private String reason;
    
    /**
     * 离职原因（离职时必填）
     */
    private String resignationReason;
    
    /**
     * 离职日期（离职时必填）
     */
    private Date resignationDate;
}