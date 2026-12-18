package com.example.simpleoa.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 项目下拉选项 DTO：只携带 id 和名称，用于筛选下拉框等轻量场景。
 * 不能返回 Project 实体，否则序列化时会加载 members/tasks 等关联集合。
 */
@Getter
@AllArgsConstructor
public class ProjectOptionDTO {

    private Long id;
    private String name;
}
