package com.wealth.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.wealth.dto.AssetAccountDTO;
import com.wealth.dto.InvestPlanDTO;
import com.wealth.dto.RegisterDTO;
import com.wealth.entity.User;
import com.wealth.service.AssetAccountService;
import com.wealth.service.InvestPlanService;
import com.wealth.service.MarkowitzService;
import com.wealth.service.RiskAssessmentService;
import com.wealth.service.UserService;
import com.wealth.vo.AllocationVO;
import com.wealth.vo.AssetOverviewVO;
import com.wealth.vo.InvestBacktestVO;
import com.wealth.vo.RiskQuestionnaireVO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.ArrayList;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * 接口测试（REST 接口 + 统一响应体验证）
 * <p>
 * 使用 MockMvc 验证各接口的 REST 风格、统一响应体结构、参数校验。
 */
@WebMvcTest(controllers = {
        UserController.class,
        RiskAssessmentController.class,
        AssetAccountController.class,
        AllocationController.class,
        InvestPlanController.class
})
class ApiControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private UserService userService;

    @MockBean
    private RiskAssessmentService riskAssessmentService;

    @MockBean
    private AssetAccountService assetAccountService;

    @MockBean
    private MarkowitzService markowitzService;

    @MockBean
    private InvestPlanService investPlanService;

    // ============ 用户接口 ============

    @Test
    @DisplayName("用户注册：返回统一响应体结构")
    void testRegister() throws Exception {
        RegisterDTO dto = new RegisterDTO();
        dto.setUsername("testuser");
        dto.setPassword("123456");
        dto.setNickname("测试用户");

        User user = new User();
        user.setId(1L);
        user.setUsername("testuser");
        Mockito.when(userService.register(Mockito.any())).thenReturn(user);

        mockMvc.perform(post("/api/user/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.message").value("注册成功"))
                .andExpect(jsonPath("$.data.id").value(1))
                .andExpect(jsonPath("$.data.username").value("testuser"))
                .andExpect(jsonPath("$.timestamp").exists());
    }

    @Test
    @DisplayName("用户注册：参数校验缺失时返回400")
    void testRegisterValidation() throws Exception {
        RegisterDTO dto = new RegisterDTO();
        // 缺少 username 和 password

        mockMvc.perform(post("/api/user/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(400));
    }

    // ============ 风险测评接口 ============

    @Test
    @DisplayName("风险测评：获取问卷接口")
    void testGetQuestionnaire() throws Exception {
        RiskQuestionnaireVO vo = new RiskQuestionnaireVO();
        vo.setQuestions(new ArrayList<>());
        Mockito.when(riskAssessmentService.getQuestionnaire()).thenReturn(vo);

        mockMvc.perform(get("/api/risk/questionnaire"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.questions").isArray());
    }

    // ============ 资产账户接口 ============

    @Test
    @DisplayName("资产账户：查询概览接口")
    void testAssetOverview() throws Exception {
        AssetOverviewVO vo = new AssetOverviewVO();
        vo.setTotalAsset(new BigDecimal("100000"));
        vo.setCategories(new ArrayList<>());
        vo.setAccounts(new ArrayList<>());
        Mockito.when(assetAccountService.getOverview(Mockito.anyLong())).thenReturn(vo);

        mockMvc.perform(get("/api/asset/overview").param("userId", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.totalAsset").value(100000));
    }

    @Test
    @DisplayName("资产账户：新增账户参数校验")
    void testCreateAccountValidation() throws Exception {
        AssetAccountDTO dto = new AssetAccountDTO();
        // 缺少必填字段

        mockMvc.perform(post("/api/asset/create")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(400));
    }

    // ============ 配置建议接口 ============

    @Test
    @DisplayName("配置建议：按风险偏好计算接口")
    void testAllocationAdvice() throws Exception {
        AllocationVO vo = new AllocationVO();
        vo.setRiskLevel("BALANCED");
        vo.setRiskLevelName("平衡型");
        vo.setExpectedReturn(new BigDecimal("0.06"));
        vo.setVolatility(new BigDecimal("0.10"));
        vo.setSharpeRatio(new BigDecimal("0.4"));
        vo.setWeights(new ArrayList<>());
        vo.setEfficientFrontier(new ArrayList<>());
        vo.setAssetStats(new ArrayList<>());
        Mockito.when(markowitzService.allocate(Mockito.anyList(), Mockito.any())).thenReturn(vo);

        String body = "{\"userId\":1,\"assetCodes\":[\"000300\",\"511010\"]}";

        mockMvc.perform(post("/api/allocation/advice/risk")
                        .param("riskScore", "50")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.riskLevel").value("BALANCED"))
                .andExpect(jsonPath("$.data.riskLevelName").value("平衡型"));
    }

    // ============ 定投接口 ============

    @Test
    @DisplayName("定投：回测接口")
    void testBacktest() throws Exception {
        InvestBacktestVO vo = new InvestBacktestVO();
        vo.setAssetCode("000300");
        vo.setAssetName("沪深300指数");
        InvestBacktestVO.StrategyResultVO regular = new InvestBacktestVO.StrategyResultVO();
        regular.setStrategyName("普通定投");
        regular.setReturnRate(new BigDecimal("10.5"));
        InvestBacktestVO.StrategyResultVO smart = new InvestBacktestVO.StrategyResultVO();
        smart.setStrategyName("均线偏离度智能定投");
        smart.setReturnRate(new BigDecimal("15.2"));
        vo.setRegular(regular);
        vo.setSmart(smart);
        vo.setTimeSeries(new ArrayList<>());
        Mockito.when(investPlanService.backtest(Mockito.any())).thenReturn(vo);

        InvestPlanDTO dto = new InvestPlanDTO();
        dto.setUserId(1L);
        dto.setAssetCode("000300");
        dto.setAmount(new BigDecimal("1000"));
        dto.setStartDate(java.time.LocalDate.of(2022, 1, 1));
        dto.setEndDate(java.time.LocalDate.of(2026, 1, 1));

        mockMvc.perform(post("/api/invest/backtest")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.regular.returnRate").value(10.5))
                .andExpect(jsonPath("$.data.smart.returnRate").value(15.2));
    }
}
