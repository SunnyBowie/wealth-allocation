package com.wealth.dto;

import lombok.Data;

import javax.validation.constraints.NotNull;
import java.util.List;

/**
 * 风险测评问卷提交 DTO
 */
@Data
public class RiskAssessmentDTO {

    @NotNull(message = "用户ID不能为空")
    private Long userId;

    /**
     * 问卷作答，每个问题一个选项
     */
    @NotNull(message = "问卷作答不能为空")
    private List<Integer> answers;

    /** 投资期限 */
    private String investmentHorizon;

    /** 年收入区间 */
    private String annualIncome;

    /** 投资经验 */
    private String experience;
}
