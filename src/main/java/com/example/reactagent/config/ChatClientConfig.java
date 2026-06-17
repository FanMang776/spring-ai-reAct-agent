package com.example.reactagent.config;

import com.example.reactagent.advisor.*;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * ChatClient 配置类 - 装配所有顾问（Advisor）并构建 ChatClient Bean。
 * <p>
 * 注册了：
 * <ul>
 *   <li>{@link MessageChatMemoryAdvisor} — 自动注入对话历史（按 conversationId 区分会话）</li>
 *   <li>{@link LoggingAdvisor} — 请求追踪 + Token 用量日志</li>
 *   <li>{@link RetryAdvisor} — 指数退避重试</li>
 *   <li>{@link ContentFilterAdvisor} — 内容过滤</li>
 *   <li>{@link ValidationAdvisor} — 响应格式验证</li>
 * </ul>
 */
@Configuration
public class ChatClientConfig {

    @Bean
    public ChatClient chatClient(ChatClient.Builder builder,
                                  SessionChatMemory sessionChatMemory,
                                  LoggingAdvisor loggingAdvisor,
                                  RetryAdvisor retryAdvisor,
                                  ContentFilterAdvisor contentFilterAdvisor,
                                  ValidationAdvisor validationAdvisor) {
        return builder
                .defaultAdvisors(
                        MessageChatMemoryAdvisor.builder(sessionChatMemory).build(),
                        loggingAdvisor,
                        retryAdvisor,
                        contentFilterAdvisor,
                        validationAdvisor
                )
                .build();
    }
}
