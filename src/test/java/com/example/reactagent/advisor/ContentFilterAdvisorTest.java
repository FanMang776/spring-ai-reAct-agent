package com.example.reactagent.advisor;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.prompt.Prompt;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 内容过滤器顾问的单元测试。
 * 验证敏感信息（密码、密钥等）是否被正确掩码，以及正常内容是否不受影响。
 */
class ContentFilterAdvisorTest {

    private final ContentFilterAdvisor advisor = new ContentFilterAdvisor();

    @Test
    void shouldFilterSensitiveContentInPrompt() {
        var request = ChatClientRequest.builder()
                .prompt(new Prompt("我的密码是 abc123，请分析代码"))
                .build();

        ChatClientRequest filtered = advisor.before(request, null);

        String promptText = filtered.prompt().getContents();
        assertThat(promptText)
                .doesNotContain("abc123")
                .contains("分析代码");
    }

    @Test
    void shouldAllowCleanContent() {
        var request = ChatClientRequest.builder()
                .prompt(new Prompt("请分析项目的缓存架构"))
                .build();

        ChatClientRequest filtered = advisor.before(request, null);

        assertThat(filtered.prompt().getContents()).isEqualTo("请分析项目的缓存架构");
    }
}
