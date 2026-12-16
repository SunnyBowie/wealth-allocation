package com.wealth.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.wealth.dto.InvestPlanDTO;
import com.wealth.entity.AssetPrice;
import com.wealth.repository.AssetPriceRepository;
import com.wealth.repository.InvestPlanRepository;
import com.wealth.service.impl.InvestPlanServiceImpl;
import com.wealth.vo.InvestBacktestVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 智能定投回测单元测试
 * <p>
 * 验证「普通定投」与「均线偏离度智能定投」的回测逻辑。
 */
class InvestPlanServiceImplTest {

    private AssetPriceRepository priceRepository;
    private InvestPlanRepository planRepository;
    private InvestPlanServiceImpl investPlanService;

    @BeforeEach
    void setUp() {
        priceRepository = Mockito.mock(AssetPriceRepository.class);
        planRepository = Mockito.mock(InvestPlanRepository.class);
        investPlanService = new InvestPlanServiceImpl(priceRepository, planRepository, new ObjectMapper());
    }

    /**
     * 生成一段先跌后涨的行情（用于验证智能定投在低位多投、高位少投的优势）
     */
    private List<AssetPrice> generateTrendingPrices(int days) {
        List<AssetPrice> prices = new ArrayList<>();
        Random random = new Random(100);
        double price = 100.0;
        LocalDate date = LocalDate.of(2021, 1, 1);
        for (int i = 0; i < days; i++) {
            // 前一半下跌，后一半上涨（V型走势）
            double trend;
            if (i < days / 2) {
                trend = -0.002; // 下跌趋势
            } else {
                trend = 0.003;  // 上涨趋势
            }
            double noise = random.nextGaussian() * 0.005;
            price = price * (1 + trend + noise);
            AssetPrice ap = new AssetPrice();
            ap.setAssetCode("000300");
            ap.setAssetName("沪深300指数");
            ap.setAssetType("INDEX");
            ap.setTradeDate(date.plusDays(i));
            ap.setClosePrice(BigDecimal.valueOf(price).setScale(4, RoundingMode.HALF_UP));
            prices.add(ap);
        }
        return prices;
    }

    @Test
    @DisplayName("定投回测：正确计算两种策略的收益指标")
    void testBacktestComputesMetrics() {
        List<AssetPrice> prices = generateTrendingPrices(500);
        Mockito.when(priceRepository.findByAssetCodeAndTradeDateBetweenOrderByTradeDateAsc(
                Mockito.eq("000300"), Mockito.any(), Mockito.any()))
                .thenReturn(prices);
        Mockito.when(planRepository.save(Mockito.any())).thenAnswer(inv -> inv.getArgument(0));

        InvestPlanDTO dto = new InvestPlanDTO();
        dto.setUserId(1L);
        dto.setAssetCode("000300");
        dto.setAmount(new BigDecimal("1000"));
        dto.setFrequency("MONTHLY");
        dto.setStartDate(LocalDate.of(2021, 1, 1));
        dto.setEndDate(LocalDate.of(2023, 1, 1));

        InvestBacktestVO vo = investPlanService.backtest(dto);

        // 断言基本结构
        assertNotNull(vo);
        assertNotNull(vo.getRegular());
        assertNotNull(vo.getSmart());
        assertNotNull(vo.getTimeSeries());
        assertTrue(vo.getTimeSeries().size() > 0, "时间序列不应为空");

        // 断言两种策略均有投入和市值
        assertTrue(vo.getRegular().getTotalInvested().doubleValue() > 0);
        assertTrue(vo.getSmart().getTotalInvested().doubleValue() > 0);
        assertTrue(vo.getRegular().getFinalValue().doubleValue() > 0);
        assertTrue(vo.getSmart().getFinalValue().doubleValue() > 0);

        // 断言收益率已计算
        assertNotNull(vo.getRegular().getReturnRate());
        assertNotNull(vo.getSmart().getReturnRate());
    }

    @Test
    @DisplayName("定投回测：历史数据不足时抛出业务异常")
    void testBacktestInsufficientData() {
        List<AssetPrice> prices = generateTrendingPrices(30); // 少于60条
        Mockito.when(priceRepository.findByAssetCodeAndTradeDateBetweenOrderByTradeDateAsc(
                Mockito.eq("000300"), Mockito.any(), Mockito.any()))
                .thenReturn(prices);

        InvestPlanDTO dto = new InvestPlanDTO();
        dto.setUserId(1L);
        dto.setAssetCode("000300");
        dto.setAmount(new BigDecimal("1000"));
        dto.setStartDate(LocalDate.of(2021, 1, 1));
        dto.setEndDate(LocalDate.of(2021, 3, 1));

        assertThrows(com.wealth.exception.BusinessException.class,
                () -> investPlanService.backtest(dto),
                "回测数据不足60个交易日时应抛出业务异常");
    }

    @Test
    @DisplayName("定投回测：智能定投总投入应在普通定投的0.5~1.5倍之间")
    void testSmartInvestmentAmountBound() {
        List<AssetPrice> prices = generateTrendingPrices(500);
        Mockito.when(priceRepository.findByAssetCodeAndTradeDateBetweenOrderByTradeDateAsc(
                Mockito.eq("000300"), Mockito.any(), Mockito.any()))
                .thenReturn(prices);
        Mockito.when(planRepository.save(Mockito.any())).thenAnswer(inv -> inv.getArgument(0));

        InvestPlanDTO dto = new InvestPlanDTO();
        dto.setUserId(1L);
        dto.setAssetCode("000300");
        dto.setAmount(new BigDecimal("1000"));
        dto.setStartDate(LocalDate.of(2021, 1, 1));
        dto.setEndDate(LocalDate.of(2023, 1, 1));

        InvestBacktestVO vo = investPlanService.backtest(dto);

        double regularInvested = vo.getRegular().getTotalInvested().doubleValue();
        double smartInvested = vo.getSmart().getTotalInvested().doubleValue();
        double ratio = smartInvested / regularInvested;

        assertTrue(ratio >= 0.5 && ratio <= 1.5,
                "智能定投总投入应在普通定投的0.5~1.5倍之间，实际倍数: " + ratio);
    }
}
