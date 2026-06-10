package com.example.reactagent.config;

import com.example.reactagent.advisor.*;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * ChatClient 配置类 - 装配所有顾问（Advisor）并构建 ChatClient Bean。
 * 注册了日志记录、重试、内容过滤和格式验证四个顾问。
 */
@Configuration
public class ChatClientConfig {

    @Bean
    public ChatClient chatClient(ChatClient.Builder builder,
                                  LoggingAdvisor loggingAdvisor,
                                  RetryAdvisor retryAdvisor,
                                  ContentFilterAdvisor contentFilterAdvisor,
                                  ValidationAdvisor validationAdvisor) {
        return builder
                .defaultAdvisors(loggingAdvisor, retryAdvisor, contentFilterAdvisor, validationAdvisor)
                .build();
    }
}
