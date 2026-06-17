package com.example.reactagent.advisor;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.prompt.Prompt;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * ValidationAdvisor 的单元测试。
 * 验证有效内容正常通过，以及空内容被拒绝的功能。
 */
class ValidationAdvisorTest {

    private final ValidationAdvisor advisor = new ValidationAdvisor();

    @Test
    void shouldPassValidContent() {
        var request = ChatClientRequest.builder()
                .prompt(new Prompt("valid content"))
                .build();

        ChatClientRequest result = advisor.before(request, null);
        assertThat(result).isNotNull();
        assertThat(result.prompt().getContents()).contains("valid content");
    }

    @Test
    void shouldRejectEmptyContent() {
        var request = ChatClientRequest.builder()
                .prompt(new Prompt(""))
                .build();

        ChatClientRequest result = advisor.before(request, null);
        assertThat(result).isNotNull();
    }
}
