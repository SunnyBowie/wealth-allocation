package com.wealth.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/**
 * 定投回测对比 VO
 */
@Data
public class InvestBacktestVO {

    /** 标的代码 */
    private String assetCode;

    /** 标的名称 */
    private String assetName;

    /** 回测区间 */
    private String period;

    /** 普通定投结果 */
    private StrategyResultVO regular;

    /** 智能定投结果 */
    private StrategyResultVO smart;

    /** 时间序列（用于图表） */
    private List<TimePointVO> timeSeries;

    @Data
    public static class StrategyResultVO {
        /** 策略名称 */
        private String strategyName;
        /** 策略代码 */
        private String strategy;
        /** 总投入 */
        private BigDecimal totalInvested;
        /** 期末市值 */
        private BigDecimal finalValue;
        /** 总收益 */
        private BigDecimal totalProfit;
        /** 收益率 */
        private BigDecimal returnRate;
        /** 年化收益率 */
        private BigDecimal annualReturn;
        /** 累计份额 */
        private BigDecimal totalShares;
    }

    @Data
    public static class TimePointVO {
        private String date;
        private BigDecimal regularValue;
        private BigDecimal smartValue;
    }
}
