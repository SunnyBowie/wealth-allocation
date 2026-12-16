package com.wealth.config;

import com.wealth.entity.AssetPrice;
import com.wealth.repository.AssetPriceRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;
import java.util.Random;

/**
 * 历史行情数据初始化器
 * <p>
 * 系统首次启动时，若无历史数据，则生成近5年的模拟行情数据，
 * 覆盖多类资产：股票指数、债券、基金、货币基金等，
 * 供马科维茨模型与定投回测使用。
 */
@Slf4j
@Component
@Order(1)
public class DataInitializer implements CommandLineRunner {

    private final AssetPriceRepository priceRepository;

    public DataInitializer(AssetPriceRepository priceRepository) {
        this.priceRepository = priceRepository;
    }

    @Override
    public void run(String... args) {
        if (priceRepository.count() > 0) {
            log.info("历史行情数据已存在，跳过初始化。当前数据条数: {}", priceRepository.count());
            return;
        }
        log.info("开始初始化历史行情数据...");

        // 资产定义：代码、名称、类型、起始价、年化收益、年化波动率
        AssetDef[] assets = {
                new AssetDef("000300", "沪深300指数", "INDEX", 3500.0, 0.08, 0.20),
                new AssetDef("000905", "中证500指数", "INDEX", 5500.0, 0.10, 0.28),
                new AssetDef("518880", "黄金ETF", "FUND", 3.80, 0.06, 0.15),
                new AssetDef("511010", "国债ETF", "BOND", 100.0, 0.035, 0.04),
                new AssetDef("511990", "货币基金ETF", "FUND", 100.0, 0.02, 0.005),
                new AssetDef("600519", "贵州茅台", "STOCK", 1200.0, 0.15, 0.30),
                new AssetDef("510300", "沪深300ETF", "FUND", 3.50, 0.08, 0.20),
        };

        LocalDate start = LocalDate.now().minusYears(5);
        LocalDate end = LocalDate.now();

        Random random = new Random(42); // 固定种子，结果可复现
        int total = 0;

        for (AssetDef asset : assets) {
            double price = asset.startPrice;
            LocalDate date = start;
            while (!date.isAfter(end)) {
                // 跳过周末
                if (date.getDayOfWeek() != DayOfWeek.SATURDAY && date.getDayOfWeek() != DayOfWeek.SUNDAY) {
                    // 几何布朗运动模拟日收益率
                    double dailyVol = asset.annualVol / Math.sqrt(252);
                    double dailyRet = asset.annualReturn / 252;
                    double shock = random.nextGaussian() * dailyVol + dailyRet;
                    price = price * (1 + shock);
                    if (price <= 0) {
                        price = 1.0;
                    }

                    AssetPrice ap = new AssetPrice();
                    ap.setAssetCode(asset.code);
                    ap.setAssetName(asset.name);
                    ap.setAssetType(asset.type);
                    ap.setTradeDate(date);
                    ap.setClosePrice(BigDecimal.valueOf(price).setScale(4, RoundingMode.HALF_UP));
                    priceRepository.save(ap);
                    total++;
                }
                date = date.plusDays(1);
            }
        }

        log.info("历史行情数据初始化完成，共生成 {} 条记录。", total);
    }

    private static class AssetDef {
        String code;
        String name;
        String type;
        double startPrice;
        double annualReturn;
        double annualVol;

        AssetDef(String code, String name, String type, double startPrice, double annualReturn, double annualVol) {
            this.code = code;
            this.name = name;
            this.type = type;
            this.startPrice = startPrice;
            this.annualReturn = annualReturn;
            this.annualVol = annualVol;
        }
    }
}
