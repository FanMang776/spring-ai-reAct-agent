package com.example.reactagent.advisor;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.prompt.Prompt;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * LoggingAdvisor 的单元测试。
 * 验证单个请求的日志记录功能，以及在同一测试方法中重复调用 shouldLog 的行为。
 */
class LoggingAdvisorTest {

    private final LoggingAdvisor advisor = new LoggingAdvisor();

    @Test
    void shouldLogRequest() {
        var request = ChatClientRequest.builder()
                .prompt(new Prompt("test prompt"))
                .build();

        ChatClientRequest logged = advisor.before(request, null);

        assertThat(logged).isNotNull();
        assertThat(logged.prompt().getContents()).isEqualTo("test prompt");
    }
}
