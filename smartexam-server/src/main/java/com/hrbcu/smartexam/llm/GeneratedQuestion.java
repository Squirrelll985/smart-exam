package com.hrbcu.smartexam.llm;

import lombok.Data;

/**
 * 大模型返回的题目草稿，尚未写入题库。
 */
@Data
public class GeneratedQuestion {

    private String type;
    private String stem;
    private String options;
    private String answer;
    private String analysis;
    private Integer difficulty;
    private Double score;
    private String kpName;
}
