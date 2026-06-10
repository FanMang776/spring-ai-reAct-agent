package com.example.reactagent.advisor;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.ai.chat.client.advisor.api.AdvisorChain;
import org.springframework.ai.chat.client.advisor.api.BaseAdvisor;
import org.springframework.ai.chat.metadata.Usage;
import org.springframework.core.Ordered;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * 日志记录顾问 - 为每次请求生成追踪 ID，记录请求内容及 LLM 调用的 Token 用量信息。
 * 前置处理生成 traceId 并注入上下文，后置处理打印 Token 消耗统计。
 */
@Component
public class LoggingAdvisor implements BaseAdvisor {

    private static final Logger log = LoggerFactory.getLogger(LoggingAdvisor.class);

    @Override
    public String getName() {
        return "LoggingAdvisor";
    }

    @Override
    public ChatClientRequest before(ChatClientRequest request, AdvisorChain chain) {
        String traceId = UUID.randomUUID().toString().substring(0, 8);
        var mutated = request.mutate()
                .context("traceId", traceId)
                .build();
        log.debug("[{}] Request: {}", traceId, request.prompt().getContents());
        return mutated;
    }

    @Override
    public ChatClientResponse after(ChatClientResponse response, AdvisorChain chain) {
        String traceId = (String) response.context().get("traceId");
        var chatResponse = response.chatResponse();

        var metadata = chatResponse.getMetadata();
        Usage usage = metadata.getUsage();
        if (usage != null) {
            log.info("[{}] Token usage: prompt={}, completion={}, total={}",
                    traceId, usage.getPromptTokens(), usage.getCompletionTokens(), usage.getTotalTokens());
        } else {
            log.info("[{}] No token usage available.", traceId);
        }

        log.debug("[{}] Response received.", traceId);
        return response;
    }

    @Override
    public int getOrder() {
        return Ordered.LOWEST_PRECEDENCE - 100;
    }
}
