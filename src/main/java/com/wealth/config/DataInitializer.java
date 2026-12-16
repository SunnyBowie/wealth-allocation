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
import java.util.Optional;
import java.util.Random;

/**
 * 历史行情数据初始化器（启动时增量同步）
 * <p>
 * 系统每次启动时，会检查各资产在数据库中的最新行情日期，并<b>增量同步</b>缺失的最新数据：
 * <ul>
 *   <li>资产无任何数据 → 全量拉取近5年历史；</li>
 *   <li>资产有数据但落后 → 从最新日期次日拉取到今天；</li>
 *   <li>资产已是最新 → 跳过。</li>
 * </ul>
 * 数据源为腾讯财经 API；拉取失败时降级为模拟数据兜底。运行期间由 {@link MarketDataSyncService} 定时增量同步。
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

    /** 历史数据时间跨度（年），用于首次全量拉取 */
    private static final int HISTORY_YEARS = 5;

    @Override
    public void run(String... args) {
        log.info("开始检查并增量同步历史行情数据（腾讯财经）...");

        LocalDate today = LocalDate.now();
        LocalDate fullStart = today.minusYears(HISTORY_YEARS);

        int totalReal = 0;
        int totalSimulated = 0;
        int totalSkipped = 0;

        for (int i = 0; i < AssetCatalog.ASSETS.length; i++) {
            AssetCatalog.AssetDef asset = AssetCatalog.ASSETS[i];

            // 查询该资产在数据库的最新日期
            Optional<AssetPrice> latest = priceRepository.findFirstByAssetCodeOrderByTradeDateDesc(asset.code);

            LocalDate pullStart;
            if (latest.isPresent() && latest.get().getTradeDate().isBefore(today)) {
                // 有数据但落后 → 增量拉取
                pullStart = latest.get().getTradeDate().plusDays(1);
                log.info("{} 最新数据至 {}，增量同步 {} 至今", asset.name, latest.get().getTradeDate(), pullStart);
            } else if (latest.isPresent()) {
                // 已是最新（含最近交易日）→ 跳过
                totalSkipped++;
                log.info("{} 数据已是最新（{}），跳过", asset.name, latest.get().getTradeDate());
                continue;
            } else {
                // 无数据 → 全量拉取
                pullStart = fullStart;
                log.info("{} 无历史数据，全量拉取近 {} 年", asset.name, HISTORY_YEARS);
            }

            List<AssetPrice> realData = null;
            try {
                realData = tencentFinanceClient.fetchDailyKline(
                        asset.code, asset.tencentCode, asset.name, asset.type, pullStart, today);
            } catch (Exception e) {
                log.warn("拉取 {} 真实数据异常: {}", asset.name, e.getMessage());
            }

            if (realData != null && !realData.isEmpty()) {
                priceRepository.saveAll(realData);
                totalReal += realData.size();
                log.info("已同步 {} 真实行情 {} 条 ({} ~ {})",
                        asset.name, realData.size(),
                        realData.get(0).getTradeDate(),
                        realData.get(realData.size() - 1).getTradeDate());
            } else if (latest.isEmpty()) {
                // 全量拉取失败且无任何数据 → 模拟数据兜底
                int cnt = generateSimulated(asset, fullStart, today);
                totalSimulated += cnt;
                log.warn("{} 真实数据拉取失败，已生成模拟数据 {} 条", asset.name, cnt);
            } else {
                // 增量拉取失败但已有历史数据 → 保留旧数据，仅提示
                log.warn("{} 增量同步失败，保留现有数据至 {}", asset.name, latest.get().getTradeDate());
            }

            // 请求限速：避免频繁请求触发数据源频率限制
            if (i < AssetCatalog.ASSETS.length - 1) {
                try {
                    Thread.sleep(1200);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
        }

        log.info("行情同步完成：新增真实数据 {} 条，模拟数据 {} 条，已最新跳过 {} 个资产。",
                totalReal, totalSimulated, totalSkipped);
    }

    /**
     * 模拟数据兜底：几何布朗运动
     */
    private int generateSimulated(AssetCatalog.AssetDef asset, LocalDate start, LocalDate end) {
        Random random = new Random(asset.code.hashCode());
        double price = asset.simulatedStartPrice;
        double annualReturn = asset.simulatedReturn;
        double annualVol = asset.simulatedVol;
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
                ap.setOpenPrice(BigDecimal.valueOf(price * 0.998).setScale(4, RoundingMode.HALF_UP));
                ap.setClosePrice(BigDecimal.valueOf(price).setScale(4, RoundingMode.HALF_UP));
                ap.setHighPrice(BigDecimal.valueOf(price * 1.01).setScale(4, RoundingMode.HALF_UP));
                ap.setLowPrice(BigDecimal.valueOf(price * 0.99).setScale(4, RoundingMode.HALF_UP));
                ap.setVolume(BigDecimal.valueOf(1000000 + random.nextInt(10000000)).setScale(2, RoundingMode.HALF_UP));
                priceRepository.save(ap);
                cnt++;
            }
            date = date.plusDays(1);
        }
        return cnt;
    }
}
