package com.wealth.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.wealth.dto.RiskAssessmentDTO;
import com.wealth.entity.UserProfile;
import com.wealth.repository.UserProfileRepository;
import com.wealth.service.impl.RiskAssessmentServiceImpl;
import com.wealth.vo.RiskQuestionnaireVO;
import com.wealth.vo.RiskResultVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 风险测评服务单元测试
 */
class RiskAssessmentServiceImplTest {

    private UserProfileRepository profileRepository;
    private RiskAssessmentServiceImpl riskAssessmentService;

    @BeforeEach
    void setUp() {
        profileRepository = Mockito.mock(UserProfileRepository.class);
        riskAssessmentService = new RiskAssessmentServiceImpl(profileRepository, new ObjectMapper());
    }

    @Test
    @DisplayName("风险测评：问卷应包含10道题")
    void testQuestionnaireHasTenQuestions() {
        RiskQuestionnaireVO vo = riskAssessmentService.getQuestionnaire();
        assertNotNull(vo);
        assertNotNull(vo.getQuestions());
        assertEquals(10, vo.getQuestions().size(), "问卷应包含10道题");
        // 每道题应有4个选项
        for (RiskQuestionnaireVO.QuestionVO q : vo.getQuestions()) {
            assertEquals(4, q.getOptions().size(), "每道题应有4个选项");
        }
    }

    @Test
    @DisplayName("风险测评：全保守作答应为稳健型")
    void testConservativeAnswers() {
        // 全部选第一个选项（分值最低）
        List<Integer> answers = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            answers.add(0);
        }

        Mockito.when(profileRepository.save(Mockito.any(UserProfile.class)))
                .thenAnswer(inv -> {
                    UserProfile p = inv.getArgument(0);
                    p.setId(1L);
                    return p;
                });

        RiskAssessmentDTO dto = new RiskAssessmentDTO();
        dto.setUserId(1L);
        dto.setAnswers(answers);

        RiskResultVO vo = riskAssessmentService.assess(dto);

        assertEquals("CONSERVATIVE", vo.getRiskLevel());
        assertEquals("稳健型", vo.getRiskLevelName());
        assertEquals(0, vo.getRiskScore());
    }

    @Test
    @DisplayName("风险测评：全进取作答应为进取型")
    void testAggressiveAnswers() {
        // 全部选最后一个选项（分值最高）
        List<Integer> answers = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            answers.add(3);
        }

        Mockito.when(profileRepository.save(Mockito.any(UserProfile.class)))
                .thenAnswer(inv -> {
                    UserProfile p = inv.getArgument(0);
                    p.setId(1L);
                    return p;
                });

        RiskAssessmentDTO dto = new RiskAssessmentDTO();
        dto.setUserId(1L);
        dto.setAnswers(answers);

        RiskResultVO vo = riskAssessmentService.assess(dto);

        assertEquals("AGGRESSIVE", vo.getRiskLevel());
        assertEquals("进取型", vo.getRiskLevelName());
        assertEquals(100, vo.getRiskScore());
    }

    @Test
    @DisplayName("风险测评：作答不完整时抛出业务异常")
    void testIncompleteAnswersThrowsException() {
        RiskAssessmentDTO dto = new RiskAssessmentDTO();
        dto.setUserId(1L);
        dto.setAnswers(List.of(0, 1, 2)); // 只有3个答案

        assertThrows(com.wealth.exception.BusinessException.class,
                () -> riskAssessmentService.assess(dto),
                "作答不完整时应抛出业务异常");
    }

    @Test
    @DisplayName("风险测评：建议配置权重之和应为100%")
    void testSuggestedAllocationSumToOne() {
        List<Integer> answers = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            answers.add(1); // 中间选项
        }

        Mockito.when(profileRepository.save(Mockito.any(UserProfile.class)))
                .thenAnswer(inv -> {
                    UserProfile p = inv.getArgument(0);
                    p.setId(1L);
                    return p;
                });

        RiskAssessmentDTO dto = new RiskAssessmentDTO();
        dto.setUserId(1L);
        dto.setAnswers(answers);

        RiskResultVO vo = riskAssessmentService.assess(dto);

        double totalWeight = vo.getSuggestedAllocation().stream()
                .mapToDouble(s -> s.getWeight().doubleValue())
                .sum();
        assertEquals(100.0, totalWeight, 0.01, "建议配置权重之和应为100%");
    }
}
