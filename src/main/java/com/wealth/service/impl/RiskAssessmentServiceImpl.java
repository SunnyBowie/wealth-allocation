package com.wealth.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.wealth.dto.RiskAssessmentDTO;
import com.wealth.entity.UserProfile;
import com.wealth.repository.UserProfileRepository;
import com.wealth.service.RiskAssessmentService;
import com.wealth.vo.RiskQuestionnaireVO;
import com.wealth.vo.RiskResultVO;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * 风险测评服务实现
 */
@Service
public class RiskAssessmentServiceImpl implements RiskAssessmentService {

    private final UserProfileRepository profileRepository;
    private final ObjectMapper objectMapper;

    public RiskAssessmentServiceImpl(UserProfileRepository profileRepository, ObjectMapper objectMapper) {
        this.profileRepository = profileRepository;
        this.objectMapper = objectMapper;
    }

    /**
     * 问卷题目（10题），每题选项对应分值
     */
    private static final List<Question> QUESTIONS = new ArrayList<>();

    static {
        // Q1 投资目标
        addQuestion("您的投资目标是？",
                new Option("保本为先，追求稳定", 0),
                new Option("稳健增值", 25),
                new Option("兼顾收益与成长", 50),
                new Option("追求高收益", 100));

        // Q2 投资期限
        addQuestion("您计划投资多长时间？",
                new Option("1年以内", 0),
                new Option("1-3年", 30),
                new Option("3-5年", 70),
                new Option("5年以上", 100));

        // Q3 能承受的最大亏损
        addQuestion("您能承受的最大投资亏损比例是？",
                new Option("不能承受亏损", 0),
                new Option("10%以内", 30),
                new Option("10%-30%", 70),
                new Option("30%以上", 100));

        // Q4 投资经验
        addQuestion("您的投资经验如何？",
                new Option("完全没有经验", 0),
                new Option("有少量经验（存款、货基）", 30),
                new Option("有一定经验（股票、基金）", 70),
                new Option("经验丰富（多类资产）", 100));

        // Q5 收入稳定性
        addQuestion("您的主要收入来源稳定性如何？",
                new Option("非常不稳定", 0),
                new Option("不太稳定", 30),
                new Option("比较稳定", 70),
                new Option("非常稳定", 100));

        // Q6 面对市场下跌的反应
        addQuestion("当投资亏损20%时，您会？",
                new Option("立即全部卖出", 0),
                new Option("卖出大部分", 30),
                new Option("持有观望", 70),
                new Option("逢低加仓", 100));

        // Q7 家庭财务负担
        addQuestion("您目前的家庭财务负担如何？",
                new Option("负担很重", 0),
                new Option("负担较重", 30),
                new Option("负担一般", 70),
                new Option("基本无负担", 100));

        // Q8 备用金情况
        addQuestion("您是否有充足的应急备用金（3-6个月开支）？",
                new Option("没有", 0),
                new Option("有一些，但不足", 30),
                new Option("基本足够", 70),
                new Option("非常充足", 100));

        // Q9 对复杂产品的了解
        addQuestion("您对股票、基金等权益类产品的了解程度？",
                new Option("完全不了解", 0),
                new Option("了解一些", 30),
                new Option("比较了解", 70),
                new Option("非常了解", 100));

        // Q10 期望年化收益
        addQuestion("您期望的年化收益率是？",
                new Option("跑赢存款即可（3%以下）", 0),
                new Option("5%左右", 30),
                new Option("8%-10%", 70),
                new Option("15%以上", 100));
    }

    private static void addQuestion(String title, Option... options) {
        Question q = new Question();
        q.title = title;
        q.options = new ArrayList<>();
        for (Option o : options) {
            q.options.add(o);
        }
        QUESTIONS.add(q);
    }

    @Override
    public RiskQuestionnaireVO getQuestionnaire() {
        RiskQuestionnaireVO vo = new RiskQuestionnaireVO();
        List<RiskQuestionnaireVO.QuestionVO> list = new ArrayList<>();
        for (int i = 0; i < QUESTIONS.size(); i++) {
            Question q = QUESTIONS.get(i);
            RiskQuestionnaireVO.QuestionVO qv = new RiskQuestionnaireVO.QuestionVO();
            qv.setId(i + 1);
            qv.setTitle(q.title);
            List<RiskQuestionnaireVO.OptionVO> options = new ArrayList<>();
            for (int j = 0; j < q.options.size(); j++) {
                Option o = q.options.get(j);
                RiskQuestionnaireVO.OptionVO ov = new RiskQuestionnaireVO.OptionVO();
                ov.setValue(j);
                ov.setLabel(o.label);
                ov.setScore(o.score);
                options.add(ov);
            }
            qv.setOptions(options);
            list.add(qv);
        }
        vo.setQuestions(list);
        return vo;
    }

    @Override
    public RiskResultVO assess(RiskAssessmentDTO dto) {
        // 计算得分：取每题所选选项的分值，满分100
        List<Integer> answers = dto.getAnswers();
        if (answers.size() != QUESTIONS.size()) {
            throw new com.wealth.exception.BusinessException("问卷作答不完整");
        }
        int totalScore = 0;
        for (int i = 0; i < QUESTIONS.size(); i++) {
            int chosen = answers.get(i);
            if (chosen < 0 || chosen >= QUESTIONS.get(i).options.size()) {
                throw new com.wealth.exception.BusinessException("第 " + (i + 1) + " 题作答无效");
            }
            totalScore += QUESTIONS.get(i).options.get(chosen).score;
        }
        // 满分归一化为 0-100（当前每题满分100，共10题，取平均）
        int score = totalScore / QUESTIONS.size();

        String level = riskLevel(score);

        // 保存画像
        UserProfile profile = new UserProfile();
        profile.setUserId(dto.getUserId());
        profile.setRiskScore(score);
        profile.setRiskLevel(level);
        profile.setInvestmentHorizon(dto.getInvestmentHorizon());
        profile.setAnnualIncome(dto.getAnnualIncome());
        profile.setExperience(dto.getExperience());
        try {
            profile.setAnswerDetail(objectMapper.writeValueAsString(answers));
        } catch (Exception e) {
            profile.setAnswerDetail(answers.toString());
        }
        profileRepository.save(profile);

        // 组装返回
        RiskResultVO vo = new RiskResultVO();
        vo.setProfileId(profile.getId());
        vo.setRiskScore(score);
        vo.setRiskLevel(level);
        vo.setRiskLevelName(riskLevelName(level));

        List<RiskResultVO.SuggestedAllocationVO> suggestions = new ArrayList<>();
        suggestions.add(suggest("CASH", "现金类", cashWeight(score)));
        suggestions.add(suggest("FIXED_INCOME", "固收类", bondWeight(score)));
        suggestions.add(suggest("FUND", "基金类", fundWeight(score)));
        suggestions.add(suggest("STOCK", "股票类", stockWeight(score)));
        vo.setSuggestedAllocation(suggestions);

        return vo;
    }

    @Override
    public UserProfile getLatestProfile(Long userId) {
        return profileRepository.findFirstByUserIdOrderByCreateTimeDesc(userId).orElse(null);
    }

    private RiskResultVO.SuggestedAllocationVO suggest(String type, String name, BigDecimal weight) {
        RiskResultVO.SuggestedAllocationVO s = new RiskResultVO.SuggestedAllocationVO();
        s.setAssetType(type);
        s.setAssetTypeName(name);
        s.setWeight(weight);
        return s;
    }

    /** 不同风险等级的建议配置权重 */
    private BigDecimal cashWeight(int score) {
        if (score < 25) return pct(40);
        if (score < 50) return pct(20);
        if (score < 75) return pct(10);
        return pct(5);
    }

    private BigDecimal bondWeight(int score) {
        if (score < 25) return pct(45);
        if (score < 50) return pct(40);
        if (score < 75) return pct(30);
        return pct(15);
    }

    private BigDecimal fundWeight(int score) {
        if (score < 25) return pct(10);
        if (score < 50) return pct(30);
        if (score < 75) return pct(40);
        return pct(45);
    }

    private BigDecimal stockWeight(int score) {
        if (score < 25) return pct(5);
        if (score < 50) return pct(10);
        if (score < 75) return pct(20);
        return pct(35);
    }

    private BigDecimal pct(double v) {
        return BigDecimal.valueOf(v).setScale(0);
    }

    private String riskLevel(int score) {
        if (score < 25) return "CONSERVATIVE";
        if (score < 50) return "BALANCED";
        if (score < 75) return "GROWTH";
        return "AGGRESSIVE";
    }

    private String riskLevelName(String level) {
        switch (level) {
            case "CONSERVATIVE":
                return "稳健型";
            case "BALANCED":
                return "平衡型";
            case "GROWTH":
                return "成长型";
            case "AGGRESSIVE":
                return "进取型";
            default:
                return "平衡型";
        }
    }

    private static class Question {
        String title;
        List<Option> options;
    }

    private static class Option {
        String label;
        int score;

        Option(String label, int score) {
            this.label = label;
            this.score = score;
        }
    }
}
