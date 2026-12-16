package com.wealth.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * 用户总资产概览 VO
 */
@Data
public class AssetOverviewVO {

    /** 总资产 */
    private BigDecimal totalAsset;

    /** 分类汇总 */
    private List<CategoryVO> categories;

    /** 账户明细 */
    private List<AccountItemVO> accounts;

    @Data
    public static class CategoryVO {
        private String type;
        private String typeName;
        private BigDecimal amount;
        private BigDecimal percent;
    }

    @Data
    public static class AccountItemVO {
        private Long id;
        private String accountName;
        private String accountType;
        private String assetCode;
        private String assetName;
        private BigDecimal balance;
    }
}
