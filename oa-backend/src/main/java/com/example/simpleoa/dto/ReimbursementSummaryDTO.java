package com.example.simpleoa.dto;

import com.example.simpleoa.model.ReimbursementStatus;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.AllArgsConstructor;
import lombok.Getter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 报销列表行 DTO：只携带列表页展示所需字段。
 * 列表接口必须使用该投影而不是实体 + 集合抓取，
 * 否则 Hibernate 会退化为内存分页（HHH000104），随数据量线性变慢。
 */
@Getter
@AllArgsConstructor
public class ReimbursementSummaryDTO {

    private Long id;
    private String title;
    private BigDecimal totalAmount;
    private ReimbursementStatus status;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    private String applicantName;
    private String projectName;
    private String destination; // 出差地点

    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate tripStart; // 出差开始日期

    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate tripEnd; // 出差结束日期
}
