package com.wealth.config;

import com.wealth.entity.AssetPrice;
import com.wealth.repository.AssetPriceRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * 行情定时同步服务
 * <p>
 * 在系统运行期间，定时（默认每日）从腾讯财经 API 增量同步最新行情，
 * 确保客户看到的是最新数据。交易日（周一至周五）同步，非交易日自动跳过。
 */
@Slf4j
@Service
@EnableScheduling
public class MarketDataSyncService {

    private final AssetPriceRepository priceRepository;
    private final TencentFinanceClient tencentFinanceClient;

    public MarketDataSyncService(AssetPriceRepository priceRepository, TencentFinanceClient tencentFinanceClient) {
        this.priceRepository = priceRepository;
        this.tencentFinanceClient = tencentFinanceClient;
    }

    /**
     * 定时增量同步：每个交易日 15:30（收盘后）自动拉取当日最新行情。
     * 也可通过 {@link #syncNow()} 手动触发。
     */
    @Scheduled(cron = "0 30 15 * * MON-FRI", zone = "Asia/Shanghai")
    public void scheduledSync() {
        log.info("触发定时行情同步...");
        syncNow();
    }

    /**
     * 手动触发增量同步（供 REST 接口调用），返回同步结果描述。
     */
    public String syncNow() {
        LocalDate today = LocalDate.now();
        StringBuilder result = new StringBuilder();
        int synced = 0;
        int skipped = 0;

        for (int i = 0; i < AssetCatalog.ASSETS.length; i++) {
            AssetCatalog.AssetDef asset = AssetCatalog.ASSETS[i];

            Optional<AssetPrice> latest = priceRepository.findFirstByAssetCodeOrderByTradeDateDesc(asset.code);
            LocalDate lastDate = latest.map(AssetPrice::getTradeDate).orElse(null);

            if (lastDate != null && !lastDate.isBefore(today)) {
                skipped++;
                continue;
            }

            LocalDate pullStart = (lastDate == null) ? today.minusYears(5) : lastDate.plusDays(1);
            try {
                List<AssetPrice> data = tencentFinanceClient.fetchDailyKline(
                        asset.code, asset.tencentCode, asset.name, asset.type, pullStart, today);
                if (data != null && !data.isEmpty()) {
                    priceRepository.saveAll(data);
                    synced += data.size();
                }
            } catch (Exception e) {
                log.warn("同步 {} 失败: {}", asset.name, e.getMessage());
            }

            // 限速
            if (i < AssetCatalog.ASSETS.length - 1) {
                try {
                    Thread.sleep(1000);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
        }

        result.append("同步完成：新增 ").append(synced).append(" 条行情，跳过 ").append(skipped).append(" 个已最新资产。");
        log.info(result.toString());
        return result.toString();
    }
}
