package com.hrbcu.smartexam.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;

/**
 * 批量保存答案请求体。
 */
@Data
public class SaveAnswerRequest {

    @NotNull(message = "答案列表不能为空")
    private List<ExamPaperVO.AnswerItem> answers;
}
