package com.wealth.service;

import com.wealth.dto.RiskAssessmentDTO;
import com.wealth.entity.UserProfile;
import com.wealth.vo.RiskQuestionnaireVO;
import com.wealth.vo.RiskResultVO;

/**
 * 风险测评服务
 */
public interface RiskAssessmentService {

    /**
     * 获取风险测评问卷
     */
    RiskQuestionnaireVO getQuestionnaire();

    /**
     * 提交测评并计算风险等级
     */
    RiskResultVO assess(RiskAssessmentDTO dto);

    /**
     * 查询用户最近一次风险测评画像
     */
    UserProfile getLatestProfile(Long userId);
}
