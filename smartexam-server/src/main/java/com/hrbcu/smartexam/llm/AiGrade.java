package com.hrbcu.smartexam.llm;

import lombok.AllArgsConstructor;
import lombok.Data;

/**
 * 主观题辅助评分结果。
 */
@Data
@AllArgsConstructor
public class AiGrade {

    /** 建议得分。 */
    private double score;

    /** 评分理由。 */
    private String reason;

    /** 置信度，0 到 1，低于 0.7 时提示教师重点复核。 */
    private double confidence;

    /** 是否由本地规则引擎给出。 */
    private boolean fallback;
}
