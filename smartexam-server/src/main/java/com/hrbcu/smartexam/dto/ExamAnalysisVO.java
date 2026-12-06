package com.hrbcu.smartexam.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/**
 * 单场考试分析，字段与接口约定第 10 节一致。
 * 所有 rate 类字段均为 0~100 的百分数。
 */
@Data
public class ExamAnalysisVO {

    private ExamVO exam;

    private Summary summary;

    private List<DistributionItem> distribution;

    private List<QuestionStat> questionStats;

    private List<KpStat> kpStats;

    private List<ScoreItem> scoreList;

    @Data
    public static class Summary {

        /** 参考人数（班级学生数） */
        private Integer participants;

        /** 已交卷人数 */
        private Integer submitted;

        private BigDecimal avgScore;

        private BigDecimal maxScore;

        private BigDecimal minScore;

        /** 及格率（百分数） */
        private BigDecimal passRate;

        /** 优秀率（百分数） */
        private BigDecimal excellentRate;
    }

    @Data
    public static class DistributionItem {

        /** 分数段，如 60-69 */
        private String range;

        private Integer count;
    }

    @Data
    public static class QuestionStat {

        private Long questionId;

        private String stem;

        private String type;

        /** 平均得分率（百分数） */
        private BigDecimal avgRate;

        /** 难度指数，等于平均得分率 */
        private BigDecimal difficultyIndex;

        /** 区分度：高分组平均得分率 - 低分组平均得分率 */
        private BigDecimal discrimination;
    }

    @Data
    public static class KpStat {

        private String kpName;

        /** 平均得分率（百分数） */
        private BigDecimal avgRate;
    }

    @Data
    public static class ScoreItem {

        private String studentName;

        private BigDecimal score;

        private Integer rank;
    }
}
