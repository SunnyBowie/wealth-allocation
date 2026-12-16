package com.wealth.config;

/**
 * 资产清单（静态目录）
 * <p>
 * 集中管理可配置的资产池，覆盖宽基指数、成长指数、个股、ETF、债券、货币、海外QDII等多类资产。
 * 供行情同步、马科维茨配置建议、定投模拟等模块复用。
 */
public final class AssetCatalog {

    private AssetCatalog() {
    }

    /**
     * 按代码查找资产
     */
    public static AssetDef findByCode(String code) {
        for (AssetDef a : ASSETS) {
            if (a.code.equals(code)) {
                return a;
            }
        }
        return null;
    }

    /** 资产清单 */
    public static final AssetDef[] ASSETS = {
            // 宽基指数
            new AssetDef("000300", "沪深300指数", "INDEX", "sh000300", 3500.0, 0.08, 0.20),
            new AssetDef("000905", "中证500指数", "INDEX", "sh000905", 5500.0, 0.10, 0.28),
            new AssetDef("000016", "上证50指数", "INDEX", "sh000016", 2800.0, 0.07, 0.18),
            new AssetDef("399006", "创业板指", "INDEX", "sz399006", 2200.0, 0.12, 0.30),
            // 个股
            new AssetDef("600519", "贵州茅台", "STOCK", "sh600519", 1200.0, 0.15, 0.30),
            // 宽基ETF
            new AssetDef("510300", "沪深300ETF", "FUND", "sh510300", 3.50, 0.08, 0.20),
            new AssetDef("510500", "中证500ETF", "FUND", "sh510500", 5.50, 0.10, 0.28),
            // 行业ETF
            new AssetDef("512880", "证券ETF", "FUND", "sh512880", 0.90, 0.09, 0.30),
            new AssetDef("512800", "银行ETF", "FUND", "sh512800", 1.10, 0.07, 0.20),
            // 商品ETF
            new AssetDef("518880", "黄金ETF", "FUND", "sh518880", 3.80, 0.06, 0.15),
            // 海外QDII
            new AssetDef("513100", "纳指ETF", "FUND", "sh513100", 1.20, 0.14, 0.22),
            // 债券 / 货币
            new AssetDef("511010", "国债ETF", "BOND", "sh511010", 100.0, 0.035, 0.04),
            new AssetDef("511990", "华宝添益(货币ETF)", "FUND", "sh511990", 100.0, 0.02, 0.005),
    };

    /**
     * 资产定义
     */
    public static class AssetDef {
        /** 通用代码（无市场前缀） */
        public final String code;
        /** 资产名称 */
        public final String name;
        /** 资产类型：INDEX/STOCK/FUND/BOND */
        public final String type;
        /** 腾讯财经代码（含市场前缀） */
        public final String tencentCode;
        /** 模拟起始价（兜底用） */
        public final double simulatedStartPrice;
        /** 模拟年化收益（兜底用） */
        public final double simulatedReturn;
        /** 模拟年化波动率（兜底用） */
        public final double simulatedVol;

        public AssetDef(String code, String name, String type, String tencentCode,
                        double simulatedStartPrice, double simulatedReturn, double simulatedVol) {
            this.code = code;
            this.name = name;
            this.type = type;
            this.tencentCode = tencentCode;
            this.simulatedStartPrice = simulatedStartPrice;
            this.simulatedReturn = simulatedReturn;
            this.simulatedVol = simulatedVol;
        }
    }
}
