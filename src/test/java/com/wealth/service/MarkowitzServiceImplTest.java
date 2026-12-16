package com.wealth.service;

import com.wealth.entity.AssetPrice;
import com.wealth.repository.AssetPriceRepository;
import com.wealth.service.impl.MarkowitzServiceImpl;
import com.wealth.vo.AllocationVO;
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
 * 马科维茨均值-方差模型单元测试
 * <p>
 * 验证核心算法：有效前沿计算、最优权重、约束条件（权重和=1、非负）、夏普比率。
 */
class MarkowitzServiceImplTest {

    private AssetPriceRepository priceRepository;
    private MarkowitzServiceImpl markowitzService;

    @BeforeEach
    void setUp() {
        priceRepository = Mockito.mock(AssetPriceRepository.class);
        markowitzService = new MarkowitzServiceImpl(priceRepository);
    }

    /**
     * 生成模拟历史价格数据
     */
    private List<AssetPrice> generatePrices(String code, String name, String type,
                                            double startPrice, double annualReturn, double annualVol, int days) {
        Random random = new Random(code.hashCode());
        List<AssetPrice> prices = new ArrayList<>();
        double price = startPrice;
        LocalDate date = LocalDate.of(2022, 1, 1);
        for (int i = 0; i < days; i++) {
            double dailyVol = annualVol / Math.sqrt(252);
            double dailyRet = annualReturn / 252;
            double shock = random.nextGaussian() * dailyVol + dailyRet;
            price = price * (1 + shock);
            AssetPrice ap = new AssetPrice();
            ap.setAssetCode(code);
            ap.setAssetName(name);
            ap.setAssetType(type);
            ap.setTradeDate(date.plusDays(i));
            ap.setClosePrice(BigDecimal.valueOf(price).setScale(4, RoundingMode.HALF_UP));
            prices.add(ap);
        }
        return prices;
    }

    @Test
    @DisplayName("马科维茨模型：能正确计算有效前沿与最优权重")
    void testAllocateGeneratesValidFrontier() {
        // 准备4类资产的历史数据
        String[] codes = {"000300", "511010", "518880", "511990"};
        String[] names = {"沪深300指数", "国债ETF", "黄金ETF", "货币基金ETF"};
        String[] types = {"INDEX", "BOND", "FUND", "FUND"};
        double[] rets = {0.08, 0.035, 0.06, 0.02};
        double[] vols = {0.20, 0.04, 0.15, 0.005};

        for (int i = 0; i < codes.length; i++) {
            Mockito.when(priceRepository.findByAssetCodeOrderByTradeDateAsc(codes[i]))
                    .thenReturn(generatePrices(codes[i], names[i], types[i], 100.0, rets[i], vols[i], 500));
        }

        // 执行配置计算（风险得分50，平衡型）
        AllocationVO vo = markowitzService.allocate(List.of(codes), 50);

        // 断言基本结构
        assertNotNull(vo);
        assertNotNull(vo.getWeights());
        assertEquals(4, vo.getWeights().size());

        // 断言有效前沿非空
        assertNotNull(vo.getEfficientFrontier());
        assertTrue(vo.getEfficientFrontier().size() > 0, "有效前沿应包含多个散点");

        // 断言权重和约为1
        double weightSum = vo.getWeights().stream()
                .mapToDouble(w -> w.getWeight().doubleValue())
                .sum();
        assertEquals(1.0, weightSum, 0.01, "权重之和应约等于1");

        // 断言权重非负
        for (AllocationVO.WeightVO w : vo.getWeights()) {
            assertTrue(w.getWeight().doubleValue() >= -1e-6, "权重不应为负数");
        }

        // 断言预期收益、波动率、夏普比率均已计算
        assertNotNull(vo.getExpectedReturn());
        assertNotNull(vo.getVolatility());
        assertNotNull(vo.getSharpeRatio());
    }

    @Test
    @DisplayName("马科维茨模型：不同风险偏好产生不同目标收益")
    void testRiskPreferenceAffectsTargetReturn() {
        String[] codes = {"000300", "511010", "518880", "511990"};
        String[] names = {"沪深300指数", "国债ETF", "黄金ETF", "货币基金ETF"};
        String[] types = {"INDEX", "BOND", "FUND", "FUND"};
        double[] rets = {0.08, 0.035, 0.06, 0.02};
        double[] vols = {0.20, 0.04, 0.15, 0.005};

        for (int i = 0; i < codes.length; i++) {
            Mockito.when(priceRepository.findByAssetCodeOrderByTradeDateAsc(codes[i]))
                    .thenReturn(generatePrices(codes[i], names[i], types[i], 100.0, rets[i], vols[i], 500));
        }

        // 保守型（低风险得分）vs 进取型（高风险得分）
        AllocationVO conservative = markowitzService.allocate(List.of(codes), 10);
        AllocationVO aggressive = markowitzService.allocate(List.of(codes), 90);

        // 进取型组合的预期收益应高于保守型
        assertTrue(
                aggressive.getExpectedReturn().doubleValue() >= conservative.getExpectedReturn().doubleValue(),
                "进取型组合预期收益应不低于保守型"
        );

        // 风险等级应正确映射
        assertEquals("CONSERVATIVE", conservative.getRiskLevel());
        assertEquals("AGGRESSIVE", aggressive.getRiskLevel());
    }

    @Test
    @DisplayName("马科维茨模型：历史数据不足时抛出业务异常")
    void testInsufficientDataThrowsException() {
        Mockito.when(priceRepository.findByAssetCodeOrderByTradeDateAsc("000300"))
                .thenReturn(generatePrices("000300", "沪深300指数", "INDEX", 100.0, 0.08, 0.2, 10));

        assertThrows(com.wealth.exception.BusinessException.class,
                () -> markowitzService.allocate(List.of("000300"), 50),
                "历史数据不足30条时应抛出业务异常");
    }
}
