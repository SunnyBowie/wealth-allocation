package com.wealth.entity;

import lombok.Data;

import javax.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 资产账户实体（多账户：现金/股票/基金/固收）
 */
@Data
@Entity
@Table(name = "t_asset_account")
public class AssetAccount {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "account_name", nullable = false)
    private String accountName;

    /** 账户类型: CASH 现金 / STOCK 股票 / FUND 基金 / FIXED_INCOME 固收 */
    @Column(name = "account_type", nullable = false)
    private String accountType;

    /** 余额/市值 */
    @Column(nullable = false)
    private BigDecimal balance;

    /** 资产代码 */
    @Column(name = "asset_code")
    private String assetCode;

    /** 资产名称 */
    @Column(name = "asset_name")
    private String assetName;

    private String remark;

    @Column(name = "create_time")
    private LocalDateTime createTime;

    @Column(name = "update_time")
    private LocalDateTime updateTime;

    @PrePersist
    public void prePersist() {
        LocalDateTime now = LocalDateTime.now();
        if (createTime == null) {
            createTime = now;
        }
        updateTime = now;
    }

    @PreUpdate
    public void preUpdate() {
        updateTime = LocalDateTime.now();
    }
}
