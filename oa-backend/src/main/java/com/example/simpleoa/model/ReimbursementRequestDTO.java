package com.example.simpleoa.model;

import com.example.simpleoa.dto.ReimbursementItemDTO;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ReimbursementRequestDTO {
    private Long id; // Good to have for updates
    private String title;
    private Long projectId; // New field for project association
    private String destination; // 出差地点（差旅报销时填写）
    private LocalDate tripStart; // 出差开始日期
    private LocalDate tripEnd; // 出差结束日期
    private List<ReimbursementItemDTO> items;
    private List<Attachment> attachments;
    private Boolean historicalCorrection;
    private String correctionReason;

    // Fields that might be part of a DTO but are often set/derived server-side
    // private BigDecimal totalAmount; // Usually calculated on the server
    // private String status; // Usually managed by the server workflow
    // private String comment; // Usually for approval process
    // private Long applicantId; // Usually taken from @AuthenticationPrincipal
}
