package com.wealth.controller;

import com.wealth.common.Result;
import com.wealth.config.AssetCatalog;
import com.wealth.config.MarketDataSyncService;
import com.wealth.entity.AssetPrice;
import com.wealth.repository.AssetPriceRepository;
import com.wealth.vo.KlineVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * 行情数据控制器
 * <p>
 * 提供 K 线查询、资产列表、手动同步等接口，供前端展示最新行情。
 */
@Tag(name = "行情数据", description = "K线查询、资产列表与行情同步")
@RestController
@RequestMapping("/api/market")
public class MarketController {

    private final AssetPriceRepository priceRepository;
    private final MarketDataSyncService syncService;

    public MarketController(AssetPriceRepository priceRepository, MarketDataSyncService syncService) {
        this.priceRepository = priceRepository;
        this.syncService = syncService;
    }

    @Operation(summary = "查询资产列表（可配置资产池）")
    @GetMapping("/assets")
    public Result<List<AssetCatalog.AssetDef>> listAssets() {
        return Result.success(List.of(AssetCatalog.ASSETS));
    }

    @Operation(summary = "查询K线数据")
    @GetMapping("/kline")
    public Result<KlineVO> getKline(@RequestParam String assetCode,
                                    @RequestParam(required = false, defaultValue = "120") int limit) {
        AssetCatalog.AssetDef asset = AssetCatalog.findByCode(assetCode);
        if (asset == null) {
            return Result.error(400, "未知资产代码: " + assetCode);
        }

        // 查询该资产的全部数据，取最近 limit 条
        List<AssetPrice> all = priceRepository.findByAssetCodeOrderByTradeDateAsc(assetCode);
        int fromIndex = Math.max(0, all.size() - limit);
        List<AssetPrice> recent = all.subList(fromIndex, all.size());

        KlineVO vo = new KlineVO();
        vo.setAssetCode(assetCode);
        vo.setAssetName(asset.name);
        vo.setAssetType(asset.type);

        List<KlineVO.KlinePointVO> points = new ArrayList<>();
        for (AssetPrice p : recent) {
            KlineVO.KlinePointVO pt = new KlineVO.KlinePointVO();
            pt.setDate(p.getTradeDate().toString());
            pt.setOpen(p.getOpenPrice());
            pt.setClose(p.getClosePrice());
            pt.setHigh(p.getHighPrice());
            pt.setLow(p.getLowPrice());
            pt.setVolume(p.getVolume());
            points.add(pt);
        }
        vo.setKlines(points);
        vo.setCount(points.size());
        return Result.success(vo);
    }

    @Operation(summary = "手动触发行情同步")
    @PostMapping("/sync")
    public Result<String> sync() {
        return Result.success(syncService.syncNow());
    }
}
