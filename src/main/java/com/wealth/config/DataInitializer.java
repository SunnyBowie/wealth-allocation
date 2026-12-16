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
 * 系统首次启动时，优先从<b>腾讯财经 API</b>拉取近5年的真实历史行情数据；
 * 若网络不可用或拉取失败，则降级为几何布朗运动生成的模拟数据兜底，
 * 保证系统在任何环境下都能启动演示。
 * <p>
 * 覆盖多类资产：股票指数（沪深300、中证500）、个股（贵州茅台）、
 * ETF（沪深300ETF、黄金ETF、国债ETF、货币基金ETF）。
 */
@Slf4j
@Component
@Order(1)
public class DataInitializer implements CommandLineRunner {

    private final AssetPriceRepository priceRepository;
    private final TencentFinanceClient tencentFinanceClient;

    public DataInitializer(AssetPriceRepository priceRepository, TencentFinanceClient tencentFinanceClient) {
        this.priceRepository = priceRepository;
        this.tencentFinanceClient = tencentFinanceClient;
    }

    /** 历史数据时间跨度（年） */
    private static final int HISTORY_YEARS = 5;

    @Override
    public void run(String... args) {
        if (priceRepository.count() > 0) {
            log.info("历史行情数据已存在，跳过初始化。当前数据条数: {}", priceRepository.count());
            return;
        }
        log.info("开始初始化历史行情数据（优先使用腾讯财经真实数据）...");

        LocalDate start = LocalDate.now().minusYears(HISTORY_YEARS);
        LocalDate end = LocalDate.now();

        // 资产定义：通用代码、名称、类型、腾讯财经代码
        // 覆盖多类资产：宽基指数、行业指数、成长指数、个股、ETF、债券、货币、商品、海外QDII
        AssetDef[] assets = {
                // 宽基指数
                new AssetDef("000300", "沪深300指数", "INDEX", "sh000300"),
                new AssetDef("000905", "中证500指数", "INDEX", "sh000905"),
                new AssetDef("000016", "上证50指数", "INDEX", "sh000016"),
                new AssetDef("399006", "创业板指", "INDEX", "sz399006"),
                // 个股
                new AssetDef("600519", "贵州茅台", "STOCK", "sh600519"),
                // 宽基ETF
                new AssetDef("510300", "沪深300ETF", "FUND", "sh510300"),
                new AssetDef("510500", "中证500ETF", "FUND", "sh510500"),
                // 行业ETF
                new AssetDef("512880", "证券ETF", "FUND", "sh512880"),
                new AssetDef("512800", "银行ETF", "FUND", "sh512800"),
                // 商品ETF
                new AssetDef("518880", "黄金ETF", "FUND", "sh518880"),
                // 海外QDII
                new AssetDef("513100", "纳指ETF", "FUND", "sh513100"),
                // 债券 / 货币
                new AssetDef("511010", "国债ETF", "BOND", "sh511010"),
                new AssetDef("511990", "华宝添益(货币ETF)", "FUND", "sh511990"),
        };

        int totalReal = 0;
        int totalSimulated = 0;
        boolean allFromReal = true;

        for (int i = 0; i < assets.length; i++) {
            AssetDef asset = assets[i];
            List<AssetPrice> realData = null;
            try {
                realData = tencentFinanceClient.fetchDailyKline(
                        asset.code, asset.tencentCode, asset.name, asset.type, start, end);
            } catch (Exception e) {
                log.warn("拉取 {} 真实数据异常: {}", asset.name, e.getMessage());
            }

            if (realData != null && !realData.isEmpty()) {
                priceRepository.saveAll(realData);
                totalReal += realData.size();
                log.info("已从腾讯财经拉取 {} 真实历史数据 {} 条 ({} ~ {})",
                        asset.name, realData.size(),
                        realData.get(0).getTradeDate(),
                        realData.get(realData.size() - 1).getTradeDate());
            } else {
                allFromReal = false;
                // 降级：模拟数据兜底
                int cnt = generateSimulated(asset, start, end);
                totalSimulated += cnt;
                log.warn("{} 真实数据拉取失败，已生成模拟数据 {} 条", asset.name, cnt);
            }

            // 请求限速：避免频繁请求触发腾讯财经 WAF 频率封禁
            if (i < assets.length - 1) {
                try {
                    Thread.sleep(1500);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
        }

        if (allFromReal) {
            log.info("历史行情数据初始化完成，全部来自腾讯财经真实数据，共 {} 条。", totalReal);
        } else {
            log.info("历史行情数据初始化完成：真实数据 {} 条 + 模拟数据 {} 条。", totalReal, totalSimulated);
        }
    }

    /**
     * 模拟数据兜底：几何布朗运动
     */
    private int generateSimulated(AssetDef asset, LocalDate start, LocalDate end) {
        Random random = new Random(asset.code.hashCode());
        double price = simulatedStartPrice(asset);
        double annualReturn = simulatedReturn(asset);
        double annualVol = simulatedVol(asset);
        int cnt = 0;

        LocalDate date = start;
        while (!date.isAfter(end)) {
            if (date.getDayOfWeek() != DayOfWeek.SATURDAY && date.getDayOfWeek() != DayOfWeek.SUNDAY) {
                double dailyVol = annualVol / Math.sqrt(252);
                double dailyRet = annualReturn / 252;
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
                cnt++;
            }
            date = date.plusDays(1);
        }
        return cnt;
    }

    private double simulatedStartPrice(AssetDef asset) {
        switch (asset.code) {
            case "000300": return 3500.0;
            case "000905": return 5500.0;
            case "000016": return 2800.0;
            case "399006": return 2200.0;
            case "600519": return 1200.0;
            case "510300": return 3.50;
            case "510500": return 5.50;
            case "512880": return 0.90;
            case "512800": return 1.10;
            case "518880": return 3.80;
            case "513100": return 1.20;
            case "511010": return 100.0;
            case "511990": return 100.0;
            default: return 100.0;
        }
    }

    private double simulatedReturn(AssetDef asset) {
        switch (asset.code) {
            case "000300": return 0.08;
            case "000905": return 0.10;
            case "000016": return 0.07;
            case "399006": return 0.12;
            case "600519": return 0.15;
            case "510300": return 0.08;
            case "510500": return 0.10;
            case "512880": return 0.09;
            case "512800": return 0.07;
            case "518880": return 0.06;
            case "513100": return 0.14;
            case "511010": return 0.035;
            case "511990": return 0.02;
            default: return 0.05;
        }
    }

    private double simulatedVol(AssetDef asset) {
        switch (asset.code) {
            case "000300": return 0.20;
            case "000905": return 0.28;
            case "000016": return 0.18;
            case "399006": return 0.30;
            case "600519": return 0.30;
            case "510300": return 0.20;
            case "510500": return 0.28;
            case "512880": return 0.30;
            case "512800": return 0.20;
            case "518880": return 0.15;
            case "513100": return 0.22;
            case "511010": return 0.04;
            case "511990": return 0.005;
            default: return 0.15;
        }
    }

    private static class AssetDef {
        String code;
        String name;
        String type;
        String tencentCode;

        AssetDef(String code, String name, String type, String tencentCode) {
            this.code = code;
            this.name = name;
            this.type = type;
            this.tencentCode = tencentCode;
        }
    }
}
