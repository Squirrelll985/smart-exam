package com.hrbcu.smartexam.dto;

import lombok.Data;

import java.util.List;

/**
 * Excel 导入结果。messages 只回传有限条错误，避免整列刷屏。
 */
@Data
public class ImportResult {

    private int success;
    private int failed;
    private List<String> messages;

    public ImportResult() {
    }

    public ImportResult(int success, int failed, List<String> messages) {
        this.success = success;
        this.failed = failed;
        this.messages = messages;
    }
}
