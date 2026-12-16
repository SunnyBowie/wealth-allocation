-- 智能个人资产配置与基金定投推荐系统 数据库初始化脚本
-- 数据库: wealth_db

-- 用户表
CREATE TABLE IF NOT EXISTS `t_user` (
    `id`          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    `username`    VARCHAR(50)  NOT NULL COMMENT '用户名',
    `password`    VARCHAR(100) NOT NULL COMMENT '密码(加密)',
    `nickname`    VARCHAR(50)  DEFAULT NULL COMMENT '昵称',
    `create_time` DATETIME     DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_username` (`username`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户表';

-- 用户画像表（风险测评结果）
CREATE TABLE IF NOT EXISTS `t_user_profile` (
    `id`             BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键',
    `user_id`        BIGINT        NOT NULL COMMENT '用户ID',
    `risk_score`     INT           NOT NULL COMMENT '风险测评得分(0-100)',
    `risk_level`     VARCHAR(20)   NOT NULL COMMENT '风险等级: CONSERVATIVE/BALANCED/GROWTH/AGGRESSIVE',
    `investment_horizon` VARCHAR(20) DEFAULT NULL COMMENT '投资期限',
    `annual_income`  VARCHAR(20)   DEFAULT NULL COMMENT '年收入区间',
    `experience`     VARCHAR(20)   DEFAULT NULL COMMENT '投资经验',
    `answer_detail`  TEXT          DEFAULT NULL COMMENT '问卷作答明细JSON',
    `create_time`    DATETIME      DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time`    DATETIME      DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    KEY `idx_user` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户画像表';

-- 资产账户表（多账户资产管理）
CREATE TABLE IF NOT EXISTS `t_asset_account` (
    `id`          BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键',
    `user_id`     BIGINT        NOT NULL COMMENT '用户ID',
    `account_name` VARCHAR(50)  NOT NULL COMMENT '账户名称',
    `account_type` VARCHAR(20)  NOT NULL COMMENT '账户类型: CASH/STOCK/FUND/FIXED_INCOME',
    `balance`     DECIMAL(18,2) NOT NULL DEFAULT 0 COMMENT '账户余额/市值',
    `asset_code`  VARCHAR(20)   DEFAULT NULL COMMENT '资产代码(股票/基金代码)',
    `asset_name`  VARCHAR(50)   DEFAULT NULL COMMENT '资产名称',
    `remark`      VARCHAR(200)  DEFAULT NULL COMMENT '备注',
    `create_time` DATETIME      DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time` DATETIME      DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    KEY `idx_user` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='资产账户表';

-- 资产历史行情表（用于波动率计算与定投模拟）
CREATE TABLE IF NOT EXISTS `t_asset_price` (
    `id`          BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键',
    `asset_code`  VARCHAR(20)   NOT NULL COMMENT '资产代码',
    `asset_name`  VARCHAR(50)   NOT NULL COMMENT '资产名称',
    `asset_type`  VARCHAR(20)   NOT NULL COMMENT '资产类型: STOCK/FUND/BOND/INDEX',
    `trade_date`  DATE          NOT NULL COMMENT '交易日',
    `open_price`  DECIMAL(18,4) DEFAULT NULL COMMENT '开盘价',
    `close_price` DECIMAL(18,4) NOT NULL COMMENT '收盘价',
    `high_price`  DECIMAL(18,4) DEFAULT NULL COMMENT '最高价',
    `low_price`   DECIMAL(18,4) DEFAULT NULL COMMENT '最低价',
    `volume`      DECIMAL(18,2) DEFAULT NULL COMMENT '成交量',
    `create_time` DATETIME      DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (`id`),
    KEY `idx_code_date` (`asset_code`, `trade_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='资产历史行情表';

-- 定投模拟记录表
CREATE TABLE IF NOT EXISTS `t_invest_plan` (
    `id`          BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键',
    `user_id`     BIGINT        NOT NULL COMMENT '用户ID',
    `asset_code`  VARCHAR(20)   NOT NULL COMMENT '定投标的代码',
    `asset_name`  VARCHAR(50)   NOT NULL COMMENT '定投标的名称',
    `amount`      DECIMAL(18,2) NOT NULL COMMENT '每期定投金额',
    `frequency`   VARCHAR(20)   DEFAULT 'MONTHLY' COMMENT '定投频率',
    `start_date`  DATE          NOT NULL COMMENT '开始日期',
    `end_date`    DATE          NOT NULL COMMENT '结束日期',
    `strategy`    VARCHAR(20)   NOT NULL COMMENT '策略: REGULAR(普通定投)/SMART(均线偏离度智能定投)',
    `result_json` TEXT          DEFAULT NULL COMMENT '回测结果JSON',
    `create_time` DATETIME      DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (`id`),
    KEY `idx_user` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='定投模拟记录表';
