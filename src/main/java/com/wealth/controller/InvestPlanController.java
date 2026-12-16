package com.wealth.controller;

import com.wealth.common.Result;
import com.wealth.dto.InvestPlanDTO;
import com.wealth.entity.InvestPlan;
import com.wealth.service.InvestPlanService;
import com.wealth.vo.InvestBacktestVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;
import java.util.List;

/**
 * 定投模拟控制器
 */
@Tag(name = "智能定投", description = "普通定投 vs 均线偏离度智能定投回测对比")
@RestController
@RequestMapping("/api/invest")
public class InvestPlanController {

    private final InvestPlanService investPlanService;

    public InvestPlanController(InvestPlanService investPlanService) {
        this.investPlanService = investPlanService;
    }

    @Operation(summary = "执行定投回测对比")
    @PostMapping("/backtest")
    public Result<InvestBacktestVO> backtest(@Valid @RequestBody InvestPlanDTO dto) {
        return Result.success(investPlanService.backtest(dto));
    }

    @Operation(summary = "查询用户定投历史记录")
    @GetMapping("/list")
    public Result<List<InvestPlan>> list(@RequestParam Long userId) {
        return Result.success(investPlanService.listPlans(userId));
    }
}
