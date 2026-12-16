package com.wealth.entity;

import lombok.Data;

import javax.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 定投模拟记录实体
 */
@Data
@Entity
@Table(name = "t_invest_plan")
public class InvestPlan {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "asset_code", nullable = false)
    private String assetCode;

    @Column(name = "asset_name", nullable = false)
    private String assetName;

    /** 每期定投金额 */
    @Column(nullable = false)
    private BigDecimal amount;

    /** 定投频率 */
    private String frequency;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Column(name = "end_date", nullable = false)
    private LocalDate endDate;

    /** 策略: REGULAR 普通定投 / SMART 均线偏离度智能定投 */
    @Column(nullable = false)
    private String strategy;

    /** 回测结果 JSON */
    @Column(name = "result_json", columnDefinition = "TEXT")
    private String resultJson;

    @Column(name = "create_time")
    private LocalDateTime createTime;

    @PrePersist
    public void prePersist() {
        if (createTime == null) {
            createTime = LocalDateTime.now();
        }
    }
}
