package com.wealth.service;

import com.wealth.vo.AllocationVO;

import java.util.List;

/**
 * 马科维茨资产配置服务
 */
public interface MarkowitzService {

    /**
     * 计算资产配置建议
     *
     * @param assetCodes 资产代码列表
     * @param riskScore  风险得分（0-100），用于确定目标收益/风险偏好
     * @return 配置建议
     */
    AllocationVO allocate(List<String> assetCodes, Integer riskScore);
}
