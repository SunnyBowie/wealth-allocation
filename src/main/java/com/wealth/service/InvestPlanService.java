package com.wealth.service;

import com.wealth.dto.InvestPlanDTO;
import com.wealth.vo.InvestBacktestVO;

/**
 * 定投模拟服务
 */
public interface InvestPlanService {

    /**
     * 执行定投回测：对比普通定投 vs 均线偏离度智能定投
     */
    InvestBacktestVO backtest(InvestPlanDTO dto);

    /**
     * 获取用户历史定投记录
     */
    java.util.List<com.wealth.entity.InvestPlan> listPlans(Long userId);
}
