package com.wealth.controller;

import com.wealth.common.Result;
import com.wealth.dto.RiskAssessmentDTO;
import com.wealth.entity.UserProfile;
import com.wealth.service.RiskAssessmentService;
import com.wealth.vo.RiskQuestionnaireVO;
import com.wealth.vo.RiskResultVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;

/**
 * 风险测评控制器
 */
@Tag(name = "风险测评", description = "风险测评问卷与用户画像")
@RestController
@RequestMapping("/api/risk")
public class RiskAssessmentController {

    private final RiskAssessmentService riskAssessmentService;

    public RiskAssessmentController(RiskAssessmentService riskAssessmentService) {
        this.riskAssessmentService = riskAssessmentService;
    }

    @Operation(summary = "获取风险测评问卷")
    @GetMapping("/questionnaire")
    public Result<RiskQuestionnaireVO> getQuestionnaire() {
        return Result.success(riskAssessmentService.getQuestionnaire());
    }

    @Operation(summary = "提交风险测评")
    @PostMapping("/assess")
    public Result<RiskResultVO> assess(@Valid @RequestBody RiskAssessmentDTO dto) {
        return Result.success("测评完成", riskAssessmentService.assess(dto));
    }

    @Operation(summary = "查询用户最近一次风险测评画像")
    @GetMapping("/latest")
    public Result<UserProfile> latest(@RequestParam Long userId) {
        return Result.success(riskAssessmentService.getLatestProfile(userId));
    }
}
