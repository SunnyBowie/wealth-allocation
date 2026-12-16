package com.wealth.controller;

import com.wealth.common.Result;
import com.wealth.dto.AllocationRequestDTO;
import com.wealth.service.MarkowitzService;
import com.wealth.service.RiskAssessmentService;
import com.wealth.vo.AllocationVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;

/**
 * 资产配置建议控制器（马科维茨模型）
 */
@Tag(name = "资产配置建议", description = "基于马科维茨均值-方差模型的资产配置与有效前沿")
@RestController
@RequestMapping("/api/allocation")
public class AllocationController {

    private final MarkowitzService markowitzService;

    public AllocationController(MarkowitzService markowitzService) {
        this.markowitzService = markowitzService;
    }

    @Operation(summary = "计算资产配置建议与有效前沿")
    @PostMapping("/advice")
    public Result<AllocationVO> advice(@Valid @RequestBody AllocationRequestDTO dto) {
        return Result.success(markowitzService.allocate(dto.getAssetCodes(), null));
    }

    @Operation(summary = "根据用户风险偏好计算资产配置建议")
    @PostMapping("/advice/risk")
    public Result<AllocationVO> adviceWithRisk(@Valid @RequestBody AllocationRequestDTO dto,
                                               @RequestParam Integer riskScore) {
        return Result.success(markowitzService.allocate(dto.getAssetCodes(), riskScore));
    }
}
