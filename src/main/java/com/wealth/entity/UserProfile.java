package com.wealth.entity;

import lombok.Data;

import javax.persistence.*;
import java.time.LocalDateTime;

/**
 * 用户画像实体（风险测评结果）
 */
@Data
@Entity
@Table(name = "t_user_profile")
public class UserProfile {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    /** 风险测评得分 0-100 */
    @Column(name = "risk_score", nullable = false)
    private Integer riskScore;

    /** 风险等级: CONSERVATIVE 稳健型 / BALANCED 平衡型 / GROWTH 成长型 / AGGRESSIVE 进取型 */
    @Column(name = "risk_level", nullable = false)
    private String riskLevel;

    /** 投资期限 */
    @Column(name = "investment_horizon")
    private String investmentHorizon;

    /** 年收入区间 */
    @Column(name = "annual_income")
    private String annualIncome;

    /** 投资经验 */
    private String experience;

    /** 问卷作答明细 JSON */
    @Column(name = "answer_detail", columnDefinition = "TEXT")
    private String answerDetail;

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
