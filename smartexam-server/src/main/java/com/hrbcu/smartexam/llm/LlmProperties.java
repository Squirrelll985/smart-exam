package com.hrbcu.smartexam.llm;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 大模型接入参数，可在 application.yml 或环境变量中覆盖。
 */
@Data
@Component
@ConfigurationProperties(prefix = "smartexam.llm")
public class LlmProperties {

    /** 是否启用大模型调用，关闭后全部走本地规则引擎。 */
    private boolean enabled = true;

    /** OpenAI 兼容接口地址。 */
    private String baseUrl = "https://api.deepseek.com/v1";

    /** 接口密钥，为空时自动降级为本地规则引擎。 */
    private String apiKey = "";

    /** 模型名称。 */
    private String model = "deepseek-chat";

    private int timeoutSeconds = 45;

    private double temperature = 0.4;

    private int maxTokens = 1200;
}
