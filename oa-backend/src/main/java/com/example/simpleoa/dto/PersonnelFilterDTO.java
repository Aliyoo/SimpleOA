package com.example.simpleoa.dto;

import com.example.simpleoa.model.PersonnelStatus;
import lombok.Data;

import java.util.Date;
import java.util.List;

/**
 * 人员筛选条件DTO
 * 支持按状态、部门、角色、入职日期等条件筛选人员
 * 
 * Requirements: 5.1, 5.2, 5.3, 5.4, 5.5
 */
@Data
public class PersonnelFilterDTO {
    
    /**
     * 人员状态列表，支持多选
     * Requirements: 5.1
     */
    private List<PersonnelStatus> statuses;
    
    /**
     * 部门名称
     * Requirements: 5.2
     */
    private String department;
    
    /**
     * 角色名称
     * Requirements: 5.3
     */
    private String roleName;
    
    /**
     * 入职日期起始
     * Requirements: 5.4
     */
    private Date hireDateFrom;
    
    /**
     * 入职日期截止
     * Requirements: 5.4
     */
    private Date hireDateTo;
    
    /**
     * 搜索关键字（支持姓名、工号、部门）
     * Requirements: 5.5
     */
    private String keyword;
    
    /**
     * 是否包含离职人员，默认不包含
     * Requirements: 5.5
     */
    private Boolean includeResigned = false;
}
