package com.example.reactagent.agent;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * LLM 驱动的上下文压缩器 — 当 Token 预算超限时，将旧步骤压缩为一段简洁摘要。
 * <p>
 * 用于 {@link ContextManager#checkTokenBudget(AgentContext)} 的触发链路：
 * 当连续 3 轮 promptTokens 超过上限的 80% 时，调用此压缩器。
 */
@Component
public class ContextCompressor {

    private static final Logger log = LoggerFactory.getLogger(ContextCompressor.class);

    private final ChatClient chatClient;

    public ContextCompressor(ChatClient chatClient) {
        this.chatClient = chatClient;
    }

    /**
     * 将指定步骤列表压缩为一段摘要文本。
     *
     * @param requirement 用户原始需求
     * @param steps       需要压缩的步骤（通常是前 50% 的旧步骤）
     * @return 压缩后的摘要文本
     */
    public String compressSteps(String requirement, List<AgentStep> steps) {
        if (steps == null || steps.isEmpty()) {
            return "";
        }

        StringBuilder prompt = new StringBuilder();
        prompt.append("""
                You are summarizing an AI agent's work session concisely.
                Extract only the essential facts: what was done, what was found, what files changed, what decisions were made.
                Keep the summary under 300 words, organized chronologically.
                Do NOT include meta-commentary about the agent itself.
                """);
        prompt.append("\n## Original Goal\n").append(requirement).append("\n\n");
        prompt.append("## Steps to Summarize\n");

        for (AgentStep step : steps) {
            prompt.append("- Step ").append(step.stepNumber()).append(": ")
                    .append(step.thought() != null ? step.thought().thinking() : "No thought recorded")
                    .append("\n");
            prompt.append("  Action: ").append(step.toolName()).append("\n");

            var result = step.toolResult();
            if (result != null) {
                String resultText = result.success() ? result.output() : result.error();
                prompt.append("  Result: ").append(truncate(resultText, 300)).append("\n\n");
            }
        }

        log.info("Compressing {} steps via LLM...", steps.size());
        String summary = chatClient.prompt(prompt.toString()).call().content();
        log.debug("Compression result: {}", summary);
        return summary != null ? summary : "";
    }

    private String truncate(String text, int maxLen) {
        if (text == null) return "";
        if (text.length() <= maxLen) return text;
        return text.substring(0, maxLen) + "...";
    }
}
