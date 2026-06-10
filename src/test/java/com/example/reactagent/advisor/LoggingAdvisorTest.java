package com.example.reactagent.advisor;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.prompt.Prompt;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 日志记录顾问的单元测试。
 * 验证 traceId 是否成功注入上下文，以及原始上下文是否被保留。
 */

    private final LoggingAdvisor advisor = new LoggingAdvisor();

    @Test
    void shouldInjectTraceContextOnBefore() {
        var request = ChatClientRequest.builder()
                .prompt(new Prompt("分析代码"))
                .context("existingKey", "existingValue")
                .build();

        ChatClientRequest result = advisor.before(request, null);

        assertThat(result).isNotNull();
        assertThat(result.context()).containsKey("traceId");
        assertThat(result.context()).containsEntry("existingKey", "existingValue");
    }

    @Test
    void shouldNotRemoveOriginalContext() {
        var request = ChatClientRequest.builder()
                .prompt(new Prompt("分析代码"))
                .build();

        ChatClientRequest result = advisor.before(request, null);

        assertThat(result.context()).containsKey("traceId");
    }
}
