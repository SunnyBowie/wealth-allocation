package com.wealth.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/**
 * 资产配置建议 VO
 */
@Data
public class AllocationVO {

    /** 风险等级 */
    private String riskLevel;

    /** 风险等级名称 */
    private String riskLevelName;

    /** 风险得分 */
    private Integer riskScore;

    /** 最优配置权重 */
    private List<WeightVO> weights;

    /** 组合预期年化收益 */
    private BigDecimal expectedReturn;

    /** 组合预期波动率（年化标准差） */
    private BigDecimal volatility;

    /** 夏普比率 */
    private BigDecimal sharpeRatio;

    /** 各资产年化收益与波动率 */
    private List<AssetStatVO> assetStats;

    /** 有效前沿散点 */
    private List<EfficientFrontierPointVO> efficientFrontier;

    @Data
    public static class WeightVO {
        private String assetCode;
        private String assetName;
        private String assetType;
        private BigDecimal weight;
        private BigDecimal expectedReturn;
        private BigDecimal volatility;
    }

    @Data
    public static class AssetStatVO {
        private String assetCode;
        private String assetName;
        private String assetType;
        private BigDecimal annualReturn;
        private BigDecimal annualVolatility;
    }

    @Data
    public static class EfficientFrontierPointVO {
        private BigDecimal expectedReturn;
        private BigDecimal volatility;
        private List<BigDecimal> weights;
    }
}
