package com.wealth.vo;

import lombok.Data;

import java.util.List;

/**
 * 风险测评问卷 VO（题目与选项）
 */
@Data
public class RiskQuestionnaireVO {

    private List<QuestionVO> questions;

    @Data
    public static class QuestionVO {
        private Integer id;
        private String title;
        private List<OptionVO> options;
    }

    @Data
    public static class OptionVO {
        private Integer value;
        private String label;
        private Integer score;
    }
}
