package com.example.reactagent.advisor;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.prompt.Prompt;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 格式验证顾问的单元测试。
 * 验证验证指令是否正确注入上下文，以及原始提示内容是否未被修改。
 */

    private final ValidationAdvisor advisor = new ValidationAdvisor();

    @Test
    void shouldAddValidationInstructionToContext() {
        var request = ChatClientRequest.builder()
                .prompt(new Prompt("生成缓存方案"))
                .build();

        ChatClientRequest processed = advisor.before(request, null);

        assertThat(processed.context()).containsKey("validationInstruction");
    }

    @Test
    void shouldNotModifyPromptContent() {
        var request = ChatClientRequest.builder()
                .prompt(new Prompt("生成缓存方案"))
                .build();

        ChatClientRequest processed = advisor.before(request, null);

        assertThat(processed.prompt().getContents()).isEqualTo("生成缓存方案");
    }
}
