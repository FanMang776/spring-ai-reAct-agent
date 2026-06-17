package com.example.reactagent.agent;

import com.example.reactagent.persistence.SessionStore;
import com.example.reactagent.tool.Tool;
import com.example.reactagent.tool.ToolRegistry;
import com.example.reactagent.tool.ToolResult;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.metadata.Usage;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;

import java.nio.file.Path;
import java.util.*;

/**
 * 核心 Agent 服务 — 实现 ReAct (Reason + Act) 循环。
 * <p>
 * 工作流程：
 * <ol>
 *   <li>调用 LLM 获取思考结果（思考内容 + 工具调用 或 最终答案）</li>
 *   <li>如果是工具调用，执行对应的 Tool 并记录结果</li>
 *   <li>如果是最终答案，输出并结束循环</li>
 *   <li>重复直到达到步数/时间限制，然后生成摘要</li>
 * </ol>
 */
@Service
public class ReActAgent {

    private static final Logger log = LoggerFactory.getLogger(ReActAgent.class);

    private final ChatClient chatClient;
    private final ToolRegistry toolRegistry;
    private final ObjectMapper objectMapper;
    private final ContextManager contextManager;
    private final SessionStore sessionStore;
    private final int maxSteps;
    private final long timeoutSeconds;

    public int getMaxSteps() { return maxSteps; }
    public long getTimeoutSeconds() { return timeoutSeconds; }

    public ReActAgent(ChatClient chatClient, ToolRegistry toolRegistry,
                      ContextManager contextManager, SessionStore sessionStore,
                      @Value("${agent.max-steps:20}") int maxSteps,
                      @Value("${agent.timeout-seconds:300}") long timeoutSeconds) {
        this.chatClient = chatClient;
        this.toolRegistry = toolRegistry;
        this.objectMapper = new ObjectMapper();
        this.contextManager = contextManager;
        this.sessionStore = sessionStore;
        this.maxSteps = maxSteps;
        this.timeoutSeconds = timeoutSeconds;
    }

    // ====================== Public Entry Points ======================

    /**
     * 启动 ReAct Agent — 自动创建上下文并运行。
     */
    public Flux<String> run(String requirement, Path projectPath) {
        AgentContext ctx = new AgentContext(projectPath, maxSteps, timeoutSeconds);
        ctx.setRequirement(requirement);
        return run(requirement, ctx);
    }

    /**
     * 在已有上下文中继续运行 Agent（支持多会话恢复）。
     */
    public Flux<String> run(String requirement, AgentContext ctx) {
        return Flux.create(sink -> {
            try {
                sink.next(formatHeader(ctx));
                loop(requirement, ctx, sink);
                sink.complete();
            } catch (Exception e) {
                log.error("ReAct loop error", e);
                sink.next("\n[ERROR] " + e.getMessage() + "\n");
                sink.complete();
            }
        });
    }

    // ====================== ReAct Main Loop ======================

    /**
     * ReAct 主循环：
     * 1. 通过 ContextManager 构建 system + user prompt
     * 2. 调用 LLM（携带 conversationId 供 ChatMemoryAdvisor 注入历史）
     * 3. 如果是 finalAnswer -> 输出并结束
     * 4. 如果是 toolCall -> 执行工具，记录步骤，持久化，继续循环
     * 5. 达到步数/时间限制 -> 生成摘要后结束
     */
    private void loop(String requirement, AgentContext ctx,
                      reactor.core.publisher.FluxSink<String> sink) {
        while (!ctx.isStepLimitReached() && !ctx.isTimedOut()) {
            int stepNum = ctx.stepCount() + 1;

            sink.next(formatThinking(stepNum));
            LLMResult result = callLLM(requirement, ctx);
            log.info("Step {}: thinking={}, toolName={}, tokens={}",
                    stepNum, result.thought.thinking(), result.thought.toolName(),
                    result.promptTokens);

            // 记录 token 历史 -> ContextManager 会检查是否需要压缩
            ctx.getPromptTokenHistory().add(result.promptTokens);
            contextManager.checkTokenBudget(ctx);

            // 持久化当前状态（每步后保存，最多丢一步）
            sessionStore.saveSession(ctx, requirement);

            // LLM 认为任务完成
            if (result.thought.isFinalAnswer()) {
                sink.next(formatFinalAnswer(result.thought.finalAnswer()));
                return;
            }

            // LLM 决定调用工具
            if (result.thought.isToolCall()) {
                Optional<Tool> toolOpt = toolRegistry.select(result.thought.toolName());
                if (toolOpt.isEmpty()) {
                    sink.next(formatToolNotFound(result.thought.toolName()));
                    ctx.addStep(new AgentStep(stepNum, result.thought, result.thought.toolName(),
                            ToolResult.fail("Tool not found: " + result.thought.toolName())));
                    continue;
                }

                Tool tool = toolOpt.get();
                sink.next(formatAction(tool));

                Map<String, Object> params = parseToolInput(result.thought.toolInput());
                ToolResult toolResult = tool.execute(params);
                sink.next(formatObservation(toolResult));

                ctx.addStep(new AgentStep(stepNum, result.thought,
                        result.thought.toolName(), toolResult));
            }
        }

        // 步数/时间限制到达，生成摘要
        sink.next("\n[WARN] Reached step/time limit. Generating summary...\n");
        String summary = contextManager.generateSummary(ctx, requirement);
        sink.next(summary);

        // 最终持久化
        sessionStore.saveSession(ctx, requirement);
    }

    // ====================== LLM Call ======================

    /**
     * LLM 调用结果包装（包含 ThoughtResult 和 Token 用量）。
     */
    private record LLMResult(ThoughtResult thought, int promptTokens) {}

    /**
     * 调用 LLM 进行推理。
     * <p>
     * 通过 MessageChatMemoryAdvisor 自动注入对话历史，
     * 通过 "chat_memory_conversation_id" advisor 参数区分不同会话。
     */
    private LLMResult callLLM(String requirement, AgentContext ctx) {
        String systemPrompt = contextManager.buildSystemPrompt(ctx);
        String userPrompt = contextManager.buildUserPrompt(requirement, ctx);

        var response = chatClient.prompt()
                .system(systemPrompt)
                .user(userPrompt)
                .advisors(a -> a.param("chat_memory_conversation_id", ctx.sessionId()))
                .call()
                .chatResponse();

        // 提取 Token 用量
        int promptTokens = 0;
        Usage usage = response.getMetadata() != null
                ? response.getMetadata().getUsage() : null;
        if (usage != null) {
            promptTokens = usage.getPromptTokens() != null
                    ? usage.getPromptTokens() : 0;
        }

        // 反序列化 LLM 响应为 ThoughtResult
        // 处理 LLM 在 JSON 前后附加自然语言的情况（如"好的，我来分析..."）
        String content = response.getResult().getOutput().getText();
        ThoughtResult thought;
        try {
            String json = extractJsonBlock(content);
            if (json != null) {
                thought = objectMapper.readValue(json, ThoughtResult.class);
            } else {
                throw new RuntimeException("No JSON block found in response");
            }
        } catch (Exception e) {
            log.warn("Failed to parse LLM response as ThoughtResult. Raw (first 200): {}",
                    content.length() > 200 ? content.substring(0, 200) + "..." : content);
            log.debug("Full LLM response: {}", content);
            thought = new ThoughtResult(
                    "Failed to parse response: " + e.getMessage(),
                    null, null,
                    "I encountered an error processing the response. Please try again.");
        }

        return new LLMResult(thought, promptTokens);
    }

    /**
     * 从 LLM 响应文本中提取第一个 JSON 对象块。
     * LLM 经常在 JSON 前后附加自然语言，此方法通过查找首对 {@code {} } 边界剥离干扰文本。
     */
    private String extractJsonBlock(String text) {
        if (text == null || text.isBlank()) return null;
        int start = text.indexOf('{');
        if (start == -1) return null;
        // 查找匹配的闭合括号（支持嵌套）
        int depth = 0;
        for (int i = start; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '{') depth++;
            else if (c == '}') depth--;
            if (depth == 0) {
                return text.substring(start, i + 1);
            }
        }
        return null;
    }

    // ====================== Tool Input Parsing ======================

    @SuppressWarnings("unchecked")
    private Map<String, Object> parseToolInput(String toolInput) {
        try {
            return objectMapper.readValue(toolInput, Map.class);
        } catch (Exception e) {
            log.warn("Failed to parse tool input: {}", toolInput, e);
            return Map.of("command", toolInput);
        }
    }

    // ====================== Output Formatting ======================

    private String formatHeader(AgentContext ctx) {
        return "\n=== ReAct Agent Session [" + ctx.sessionId() + "] ===\n" +
                "Project: " + ctx.projectPath() + "\n" +
                "Max Steps: " + maxSteps + " | Timeout: " + timeoutSeconds + "s\n\n";
    }

    private String formatThinking(int step) {
        return "\n[Step " + step + "] ...thinking...\n";
    }

    private String formatAction(Tool tool) {
        String icon = switch (tool.safety()) {
            case SAFE -> "\uD83D\uDCD6";
            case NEEDS_CONFIRM -> "\u270F\uFE0F";
            case DESTRUCTIVE -> "\u26A0\uFE0F";
        };
        return "  " + icon + " Calling: " + tool.name() + "\n";
    }

    private String formatObservation(ToolResult result) {
        String prefix = result.success()
                ? "  \u2705 Result:" : "  \u274C Error:";
        return prefix + "\n"
                + indent(result.success() ? result.output() : result.error(), 4) + "\n";
    }

    private String formatToolNotFound(String name) {
        return "  \u274C Tool not found: " + name + "\n";
    }

    private String formatFinalAnswer(String answer) {
        return "\n=== Final Answer ===\n" + answer + "\n";
    }

    /** 文本缩进辅助方法 */
    private String indent(String text, int spaces) {
        if (text == null) return " ".repeat(spaces) + "null";
        String pad = " ".repeat(spaces);
        return pad + text.replace("\n", "\n" + pad);
    }
}
