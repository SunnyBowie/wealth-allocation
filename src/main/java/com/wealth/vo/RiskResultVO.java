package com.wealth.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/**
 * 风险测评结果 VO
 */
@Data
public class RiskResultVO {

    private Long profileId;

    private Integer riskScore;

    private String riskLevel;

    private String riskLevelName;

    /** 建议配置 */
    private List<SuggestedAllocationVO> suggestedAllocation;

    @Data
    public static class SuggestedAllocationVO {
        private String assetType;
        private String assetTypeName;
        private BigDecimal weight;
    }
}
