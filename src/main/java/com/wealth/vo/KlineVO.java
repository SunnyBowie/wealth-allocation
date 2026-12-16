package com.wealth.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/**
 * K线数据 VO
 */
@Data
public class KlineVO {

    private String assetCode;

    private String assetName;

    private String assetType;

    private Integer count;

    private List<KlinePointVO> klines;

    @Data
    public static class KlinePointVO {
        private String date;
        private BigDecimal open;
        private BigDecimal close;
        private BigDecimal high;
        private BigDecimal low;
        private BigDecimal volume;
    }
}
