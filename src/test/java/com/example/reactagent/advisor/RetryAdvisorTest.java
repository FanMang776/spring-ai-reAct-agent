package com.example.reactagent.advisor;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.ai.chat.client.advisor.api.CallAdvisor;
import org.springframework.ai.chat.client.advisor.api.CallAdvisorChain;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.prompt.Prompt;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 重试顾问的单元测试。
 * 验证失败重试后成功恢复，以及超过最大重试次数后正确抛出异常。
 */

    private final RetryAdvisor advisor = new RetryAdvisor();

    @Test
    void shouldRetryOnExceptionAndSucceed() {
        var request = ChatClientRequest.builder()
                .prompt(new Prompt("测试"))
                .build();
        AtomicInteger attempts = new AtomicInteger(0);

        ChatClientResponse result = advisor.adviseCall(request, new CallAdvisorChain() {
            @Override
            public ChatClientResponse nextCall(ChatClientRequest req) {
                int attempt = attempts.incrementAndGet();
                if (attempt < 2) {
                    throw new RuntimeException("临时失败");
                }
                var chatResp = new ChatResponse(List.of(new Generation(new AssistantMessage("成功"))));
                return new ChatClientResponse(chatResp, req.context());
            }

            @Override
            public List<CallAdvisor> getCallAdvisors() {
                return List.of();
            }
        });

        assertThat(attempts.get()).isEqualTo(2);
        assertThat(result.chatResponse().getResult().getOutput().getText()).isEqualTo("成功");
    }

    @Test
    void shouldThrowAfterMaxRetries() {
        var request = ChatClientRequest.builder()
                .prompt(new Prompt("测试"))
                .build();

        assertThatThrownBy(() ->
                advisor.adviseCall(request, new CallAdvisorChain() {
                    @Override
                    public ChatClientResponse nextCall(ChatClientRequest req) {
                        throw new RuntimeException("持续失败");
                    }

                    @Override
                    public List<CallAdvisor> getCallAdvisors() {
                        return List.of();
                    }
                }))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("持续失败");
    }
}
