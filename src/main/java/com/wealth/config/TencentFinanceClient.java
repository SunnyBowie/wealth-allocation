package com.wealth.config;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.wealth.entity.AssetPrice;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * 腾讯财经行情 API 客户端
 * <p>
 * 数据源：历史日K线（前复权）：
 * <pre>https://web.ifzq.gtimg.cn/appstock/app/fqkline/get?param={code},day,{start},{end},{count},qfq</pre>
 * <p>
 * 说明：腾讯财经网关（WAF）会基于 TLS 指纹拦截部分 HTTP 客户端的请求（如 Java 原生 HttpClient 返回 501），
 * 而系统 curl 可通过校验，因此本客户端通过 {@link ProcessBuilder} 调用系统 curl 拉取数据，
 * 保证数据源稳定可用。证券代码格式：市场前缀 + 代码，如 sh000300（沪）、sz000001（深）。
 */
@Slf4j
@Component
public class TencentFinanceClient {

    /** 历史日K线接口 */
    private static final String KLINE_URL = "https://web.ifzq.gtimg.cn/appstock/app/fqkline/get";

    private final ObjectMapper objectMapper;

    public TencentFinanceClient(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    /**
     * 拉取历史日K线（前复权），返回升序排列的行情列表。
     *
     * @param code        通用代码（如 000300）
     * @param tencentCode 腾讯财经代码（如 sh000300）
     * @param assetName   资产名称
     * @param assetType   资产类型（INDEX/STOCK/FUND/BOND）
     * @param startDate   开始日期
     * @param endDate     结束日期
     * @return 行情列表（按日期升序）
     */
    public List<AssetPrice> fetchDailyKline(String code, String tencentCode, String assetName, String assetType,
                                            LocalDate startDate, LocalDate endDate) {
        List<AssetPrice> result = new ArrayList<>();

        // 分页拉取：每次最多640根，按半年一个区间循环拉取，覆盖整个区间
        LocalDate segStart = startDate;
        while (segStart.isBefore(endDate)) {
            LocalDate segEnd = segStart.plusMonths(6);
            if (segEnd.isAfter(endDate)) {
                segEnd = endDate;
            }
            List<AssetPrice> seg = fetchSegment(tencentCode, code, assetName, assetType, segStart, segEnd);
            result.addAll(seg);
            if (seg.isEmpty()) {
                break;
            }
            segStart = segEnd.plusDays(1);
        }

        // 去重（按日期），确保升序
        result.sort((a, b) -> a.getTradeDate().compareTo(b.getTradeDate()));
        List<AssetPrice> deduped = new ArrayList<>();
        LocalDate lastDate = null;
        for (AssetPrice ap : result) {
            if (lastDate == null || !lastDate.equals(ap.getTradeDate())) {
                deduped.add(ap);
                lastDate = ap.getTradeDate();
            }
        }
        return deduped;
    }

    /**
     * 拉取单个区间的K线数据（通过系统 curl 访问）
     */
    private List<AssetPrice> fetchSegment(String tencentCode, String code, String assetName, String assetType,
                                          LocalDate startDate, LocalDate endDate) {
        List<AssetPrice> list = new ArrayList<>();
        try {
            String param = String.format("%s,day,%s,%s,640,qfq", tencentCode, startDate, endDate);
            String url = KLINE_URL + "?param=" + param;

            String body = execCurl(url);
            if (body == null || body.isEmpty()) {
                return list;
            }

            JsonNode root = objectMapper.readTree(body);
            if (root.path("code").asInt() != 0) {
                log.warn("腾讯财经接口返回错误: {}", root.path("msg").asText());
                return list;
            }

            JsonNode dataNode = root.path("data").path(tencentCode);
            // 前复权数据在 qfqday 字段，指数/不复权在 day 字段
            JsonNode klineNode = dataNode.has("qfqday") ? dataNode.get("qfqday")
                    : (dataNode.has("day") ? dataNode.get("day") : null);
            if (klineNode == null || !klineNode.isArray()) {
                return list;
            }

            for (JsonNode row : klineNode) {
                if (!row.isArray() || row.size() < 6) {
                    continue;
                }
                try {
                    String dateStr = row.get(0).asText();
                    LocalDate date = LocalDate.parse(dateStr);
                    // 腾讯格式：日期,开盘,收盘,最高,最低,成交量
                    BigDecimal open = new BigDecimal(row.get(1).asText());
                    BigDecimal close = new BigDecimal(row.get(2).asText());
                    BigDecimal high = new BigDecimal(row.get(3).asText());
                    BigDecimal low = new BigDecimal(row.get(4).asText());
                    BigDecimal volume = new BigDecimal(row.get(5).asText());

                    AssetPrice ap = new AssetPrice();
                    ap.setAssetCode(code);
                    ap.setAssetName(assetName);
                    ap.setAssetType(assetType);
                    ap.setTradeDate(date);
                    ap.setOpenPrice(open.setScale(4, RoundingMode.HALF_UP));
                    ap.setClosePrice(close.setScale(4, RoundingMode.HALF_UP));
                    ap.setHighPrice(high.setScale(4, RoundingMode.HALF_UP));
                    ap.setLowPrice(low.setScale(4, RoundingMode.HALF_UP));
                    ap.setVolume(volume.setScale(2, RoundingMode.HALF_UP));
                    list.add(ap);
                } catch (Exception e) {
                    log.debug("解析K线行失败: {}", row.toString());
                }
            }
        } catch (Exception e) {
            log.warn("拉取腾讯财经K线失败, 腾讯代码: {}, 通用代码: {}, 区间: {}~{}, 原因: {}",
                    tencentCode, code, startDate, endDate, e.getMessage());
        }
        return list;
    }

    /**
     * 通过系统 curl 访问 URL，返回响应体字符串
     */
    private String execCurl(String url) {
        ProcessBuilder pb = new ProcessBuilder(
                "curl", "-s", "--max-time", "20", "--noproxy", "*",
                "-H", "User-Agent: Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36",
                "-H", "Referer: https://gu.qq.com/",
                url);
        pb.redirectErrorStream(true);
        try {
            Process process = pb.start();
            StringBuilder sb = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    sb.append(line);
                }
            }
            int exitCode = process.waitFor();
            if (sb.length() == 0) {
                log.warn("curl 返回空响应, URL: {}, exitCode: {}", url, exitCode);
            }
            return sb.toString();
        } catch (Exception e) {
            log.warn("调用系统 curl 失败: {}, URL: {}", e.getMessage(), url);
            return null;
        }
    }

    /**
     * 拉取实时行情快照（可选功能）
     *
     * @param tencentCode 腾讯财经代码（如 sh600519）
     * @return 实时价字符串数组 [代码, 名称, 最新价, 涨跌幅]，失败返回 null
     */
    public String[] fetchRealtime(String tencentCode) {
        try {
            String url = "https://qt.gtimg.cn/q=" + tencentCode;
            String body = execCurl(url);
            if (body == null || body.isEmpty()) {
                return null;
            }
            // 格式: v_sh000300="1~沪深300~000300~4284.37~..."
            int eqIdx = body.indexOf('=');
            if (eqIdx < 0) {
                return null;
            }
            String content = body.substring(eqIdx + 1).trim().replace("\"", "");
            String[] fields = content.split("~");
            if (fields.length < 4) {
                return null;
            }
            return new String[]{tencentCode, fields[1], fields[3], fields.length > 32 ? fields[32] : ""};
        } catch (Exception e) {
            log.warn("拉取腾讯财经实时行情失败, 代码: {}, 原因: {}", tencentCode, e.getMessage());
            return null;
        }
    }
}
