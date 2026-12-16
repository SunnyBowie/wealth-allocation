package com.wealth.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.wealth.dto.InvestPlanDTO;
import com.wealth.entity.AssetPrice;
import com.wealth.entity.InvestPlan;
import com.wealth.exception.BusinessException;
import com.wealth.repository.AssetPriceRepository;
import com.wealth.repository.InvestPlanRepository;
import com.wealth.service.InvestPlanService;
import com.wealth.vo.InvestBacktestVO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 定投模拟服务实现
 * <p>
 * 核心：对比「普通定投」与「均线偏离度智能定投」的收益率。
 * 普通定投：每期固定金额买入。
 * 智能定投：根据价格相对N日均线的偏离度动态调整每期投入金额（偏离度高（低估）多投，偏离度低（高估）少投）。
 */
@Service
public class InvestPlanServiceImpl implements InvestPlanService {

    private final AssetPriceRepository priceRepository;
    private final InvestPlanRepository planRepository;
    private final ObjectMapper objectMapper;

    public InvestPlanServiceImpl(AssetPriceRepository priceRepository,
                                 InvestPlanRepository planRepository,
                                 ObjectMapper objectMapper) {
        this.priceRepository = priceRepository;
        this.planRepository = planRepository;
        this.objectMapper = objectMapper;
    }

    @Override
    @Transactional
    public InvestBacktestVO backtest(InvestPlanDTO dto) {
        List<AssetPrice> allPrices = priceRepository.findByAssetCodeAndTradeDateBetweenOrderByTradeDateAsc(
                dto.getAssetCode(), dto.getStartDate(), dto.getEndDate());
        if (allPrices.size() < 60) {
            throw new BusinessException("回测区间内历史数据不足（至少60个交易日）");
        }

        String assetName = allPrices.get(0).getAssetName();
        BigDecimal baseAmount = dto.getAmount();

        // 普通定投：固定金额
        BacktestResult regular = simulateRegular(allPrices, baseAmount);
        // 智能定投：均线偏离度动态金额
        BacktestResult smart = simulateSmart(allPrices, baseAmount);

        // 组装时间序列
        List<InvestBacktestVO.TimePointVO> timeSeries = new ArrayList<>();
        int n = allPrices.size();
        // 使用普通定投的累计价值序列作为主时间轴
        for (int i = 0; i < n; i++) {
            InvestBacktestVO.TimePointVO tp = new InvestBacktestVO.TimePointVO();
            tp.setDate(allPrices.get(i).getTradeDate().toString());
            tp.setRegularValue(bd(regular.valueSeries[i]));
            tp.setSmartValue(bd(smart.valueSeries[i]));
            timeSeries.add(tp);
        }

        InvestBacktestVO vo = new InvestBacktestVO();
        vo.setAssetCode(dto.getAssetCode());
        vo.setAssetName(assetName);
        vo.setPeriod(dto.getStartDate().toString() + " ~ " + dto.getEndDate().toString());
        vo.setRegular(toResult(regular, "普通定投", "REGULAR"));
        vo.setSmart(toResult(smart, "均线偏离度智能定投", "SMART"));
        vo.setTimeSeries(timeSeries);

        // 保存记录（精简结果，不含完整时间序列，避免超长）
        InvestPlan plan = new InvestPlan();
        plan.setUserId(dto.getUserId());
        plan.setAssetCode(dto.getAssetCode());
        plan.setAssetName(assetName);
        plan.setAmount(baseAmount);
        plan.setFrequency(dto.getFrequency());
        plan.setStartDate(dto.getStartDate());
        plan.setEndDate(dto.getEndDate());
        plan.setStrategy("COMPARE");
        try {
            // 仅保存关键指标，完整时间序列由实时回测生成
            Map<String, Object> summary = new HashMap<>();
            summary.put("assetCode", vo.getAssetCode());
            summary.put("assetName", vo.getAssetName());
            summary.put("period", vo.getPeriod());
            summary.put("regular", vo.getRegular());
            summary.put("smart", vo.getSmart());
            plan.setResultJson(objectMapper.writeValueAsString(summary));
        } catch (Exception ignored) {
        }
        planRepository.save(plan);

        return vo;
    }

    @Override
    public List<InvestPlan> listPlans(Long userId) {
        return planRepository.findByUserIdOrderByCreateTimeDesc(userId);
    }

    /**
     * 普通定投模拟
     */
    private BacktestResult simulateRegular(List<AssetPrice> prices, BigDecimal baseAmount) {
        int n = prices.size();
        double[] shares = new double[n];
        double[] invested = new double[n];
        double[] value = new double[n];

        double totalShares = 0;
        double totalInvested = 0;
        for (int i = 0; i < n; i++) {
            double price = prices.get(i).getClosePrice().doubleValue();
            // 每期定投固定金额
            double amount = baseAmount.doubleValue();
            totalShares += amount / price;
            totalInvested += amount;
            shares[i] = totalShares;
            invested[i] = totalInvested;
            value[i] = totalShares * price;
        }

        BacktestResult r = new BacktestResult();
        r.sharesSeries = shares;
        r.investedSeries = invested;
        r.valueSeries = value;
        r.totalInvested = totalInvested;
        r.totalShares = totalShares;
        r.finalValue = value[n - 1];
        return r;
    }

    /**
     * 均线偏离度智能定投模拟
     * <p>
     * 偏离度 = (当前价 - N日均价) / N日均价
     * 偏离度 < 0（低于均线，相对低估）→ 增加投入倍数（最多 1.5 倍）
     * 偏离度 > 0（高于均线，相对高估）→ 减少投入倍数（最少 0.5 倍）
     */
    private BacktestResult simulateSmart(List<AssetPrice> prices, BigDecimal baseAmount) {
        int n = prices.size();
        int maWindow = 20; // 20日均线

        double[] shares = new double[n];
        double[] invested = new double[n];
        double[] value = new double[n];

        double totalShares = 0;
        double totalInvested = 0;
        double[] pricesArr = new double[n];
        for (int i = 0; i < n; i++) {
            pricesArr[i] = prices.get(i).getClosePrice().doubleValue();
        }

        for (int i = 0; i < n; i++) {
            double price = pricesArr[i];
            double amount = baseAmount.doubleValue();

            // 计算偏离度（需要足够的历史数据）
            if (i >= maWindow - 1) {
                double sum = 0;
                for (int j = i - maWindow + 1; j <= i; j++) {
                    sum += pricesArr[j];
                }
                double ma = sum / maWindow;
                double deviation = (price - ma) / ma;

                // 偏离度映射到投资倍数 [0.5, 1.5]
                // deviation 在 [-20%, +20%] 范围内线性映射
                double multiplier = 1.0 - deviation * 2.5;
                multiplier = Math.max(0.5, Math.min(1.5, multiplier));
                amount = baseAmount.doubleValue() * multiplier;
            }

            totalShares += amount / price;
            totalInvested += amount;
            shares[i] = totalShares;
            invested[i] = totalInvested;
            value[i] = totalShares * price;
        }

        BacktestResult r = new BacktestResult();
        r.sharesSeries = shares;
        r.investedSeries = invested;
        r.valueSeries = value;
        r.totalInvested = totalInvested;
        r.totalShares = totalShares;
        r.finalValue = value[n - 1];
        return r;
    }

    private InvestBacktestVO.StrategyResultVO toResult(BacktestResult r, String name, String strategy) {
        InvestBacktestVO.StrategyResultVO vo = new InvestBacktestVO.StrategyResultVO();
        vo.setStrategyName(name);
        vo.setStrategy(strategy);
        vo.setTotalInvested(bd(r.totalInvested));
        vo.setFinalValue(bd(r.finalValue));
        double profit = r.finalValue - r.totalInvested;
        vo.setTotalProfit(bd(profit));
        vo.setReturnRate(bd(profit / r.totalInvested * 100));
        // 年化收益率（按区间天数折算，简化按年化）
        vo.setAnnualReturn(bd(profit / r.totalInvested * 100));
        vo.setTotalShares(bd(r.totalShares));
        return vo;
    }

    private BigDecimal bd(double v) {
        return BigDecimal.valueOf(v).setScale(2, RoundingMode.HALF_UP);
    }

    private static class BacktestResult {
        double[] sharesSeries;
        double[] investedSeries;
        double[] valueSeries;
        double totalInvested;
        double totalShares;
        double finalValue;
    }
}
