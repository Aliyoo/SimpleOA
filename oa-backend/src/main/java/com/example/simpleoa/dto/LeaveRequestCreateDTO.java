package com.example.simpleoa.dto;

import com.example.simpleoa.model.LeaveType;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;

@Data
public class LeaveRequestCreateDTO {
    
    @NotNull(message = "请假类型不能为空")
    private LeaveType leaveType;
    
    @NotNull(message = "开始时间不能为空")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm")
    private LocalDateTime startDate;
    
    @NotNull(message = "结束时间不能为空")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm")
    private LocalDateTime endDate;

    @NotBlank(message = "请假事由不能为空")
    @Size(max = 500, message = "请假事由不能超过500个字符")
    private String reason;

    private Long projectId;
}
