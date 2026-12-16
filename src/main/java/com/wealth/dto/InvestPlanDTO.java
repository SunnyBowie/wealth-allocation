package com.wealth.dto;

import lombok.Data;

import javax.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 定投模拟请求 DTO
 */
@Data
public class InvestPlanDTO {

    @NotNull(message = "用户ID不能为空")
    private Long userId;

    @NotNull(message = "定投标的代码不能为空")
    private String assetCode;

    @NotNull(message = "每期定投金额不能为空")
    private BigDecimal amount;

    /** 定投频率，默认每月 */
    private String frequency = "MONTHLY";

    @NotNull(message = "开始日期不能为空")
    private LocalDate startDate;

    @NotNull(message = "结束日期不能为空")
    private LocalDate endDate;
}
