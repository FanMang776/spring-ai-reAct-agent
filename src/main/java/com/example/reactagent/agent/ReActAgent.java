package com.example.reactagent.agent;

import com.example.reactagent.tool.Tool;
import com.example.reactagent.tool.ToolRegistry;
import com.example.reactagent.tool.ToolResult;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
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

    /** Spring AI ChatClient，用于与 LLM 通信 */
    private final ChatClient chatClient;
    /** 工具注册中心，根据名称查找 Tool */
    private final ToolRegistry toolRegistry;
    /** Jackson ObjectMapper，用于解析 LLM 返回的 JSON 参数 */
    private final ObjectMapper objectMapper;
    /** 最大 ReAct 迭代步数（来自配置 agent.max-steps） */
    private final int maxSteps;
    /** 会话超时秒数（来自配置 agent.timeout-seconds） */
    private final long timeoutSeconds;

    /** 供外部读取最大步数配置 */
    public int getMaxSteps() { return maxSteps; }
    /** 供外部读取超时配置 */
    public long getTimeoutSeconds() { return timeoutSeconds; }

    public ReActAgent(ChatClient chatClient, ToolRegistry toolRegistry,
                      @Value("${agent.max-steps:20}") int maxSteps,
                      @Value("${agent.timeout-seconds:300}") long timeoutSeconds) {
        this.chatClient = chatClient;
        this.toolRegistry = toolRegistry;
        this.objectMapper = new ObjectMapper();
        this.maxSteps = maxSteps;
        this.timeoutSeconds = timeoutSeconds;
    }

    /**
     * 启动 ReAct Agent — 自动创建上下文并运行。
     *
     * @param requirement 用户原始需求
     * @param projectPath 项目根路径
     * @return 流式输出，每个元素是一段文本（思考过程、工具调用、结果等）
     */
    public Flux<String> run(String requirement, Path projectPath) {
        AgentContext ctx = new AgentContext(projectPath, maxSteps, timeoutSeconds);
        return run(requirement, ctx);
    }

    /**
     * 在已有上下文中继续运行 Agent（支持多会话恢复）。
     *
     * @param requirement 用户原始需求
     * @param ctx         已有会话上下文（含历史步骤）
     * @return 流式输出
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

    /**
     * ReAct 主循环：
     * 1. 调用 LLM 推理 → ThoughtResult
     * 2. 如果是 finalAnswer → 输出并结束
     * 3. 如果是 toolCall → 执行工具，记录步骤，继续循环
     * 4. 达到步数/时间限制 → 生成摘要后结束
     */
    private void loop(String requirement, AgentContext ctx, reactor.core.publisher.FluxSink<String> sink) {
        while (!ctx.isStepLimitReached() && !ctx.isTimedOut()) {
            int stepNum = ctx.stepCount() + 1;

            sink.next(formatThinking(stepNum));
            ThoughtResult thought = callLLM(requirement, ctx);
            log.info("Step {}: thinking={}, toolName={}", stepNum, thought.thinking(), thought.toolName());

            // LLM 认为任务完成，输出最终答案
            if (thought.isFinalAnswer()) {
                sink.next(formatFinalAnswer(thought.finalAnswer()));
                return;
            }

            // LLM 决定调用某个工具
            if (thought.isToolCall()) {
                Optional<Tool> toolOpt = toolRegistry.select(thought.toolName());
                // 工具不存在 → 记录失败步骤
                if (toolOpt.isEmpty()) {
                    sink.next(formatToolNotFound(thought.toolName()));
                    ctx.addStep(new AgentStep(stepNum, thought, thought.toolName(),
                            ToolResult.fail("Tool not found: " + thought.toolName())));
                    continue;
                }

                Tool tool = toolOpt.get();
                sink.next(formatAction(tool));

                // 解析工具参数并执行
                Map<String, Object> params = parseToolInput(thought.toolInput());
                ToolResult result = tool.execute(params);
                sink.next(formatObservation(result));
                // 将执行结果记录到上下文，供下一轮 LLM 调用使用
                ctx.addStep(new AgentStep(stepNum, thought, thought.toolName(), result));
            }
        }

        // 步数/时间限制到达，生成摘要
        sink.next("\n[WARN] Reached step/time limit. Generating summary...\n");
        String summary = generateSummary(ctx);
        sink.next(summary);
    }

    /**
     * 调用 LLM 进行推理。
     * 构建系统提示（角色 + 可用工具定义）和用户提示（原始需求 + 历史步骤）后发给 LLM，
     * 期望返回符合 ThoughtResult JSON 结构的响应。
     */
    private ThoughtResult callLLM(String requirement, AgentContext ctx) {
        String systemPrompt = buildSystemPrompt(ctx);
        String userPrompt = buildUserPrompt(requirement, ctx);

        return chatClient.prompt()
                .system(systemPrompt)
                .user(userPrompt)
                .call()
                .entity(ThoughtResult.class);
    }

    /**
     * 构建系统提示：设置 Agent 角色、行为规则、当前项目路径、可用工具定义、响应格式要求。
     */
    private String buildSystemPrompt(AgentContext ctx) {
        return """
                You are a senior Java developer assistant. You have access to tools for reading, writing,
                editing, and searching code files, and running shell commands.

                CRITICAL RULES:
                1. You MUST use tools to interact with the codebase. Do NOT guess or fabricate code.
                2. Before editing any file, read it first to understand its current state.
                3. After making changes, verify them (e.g., run tests if applicable).
                4. Never execute destructive commands without considering the impact.
                5. When the task is complete, provide a clear final_answer.

                PROJECT PATH: %s

                RESPONSE FORMAT (JSON):
                {
                  "thinking": "your reasoning step by step",
                  "toolName": "tool_name or null",
                  "toolInput": "JSON params string or null",
                  "finalAnswer": "final answer to user or null"
                }

                %s
                """.formatted(ctx.projectPath(), toolRegistry.buildToolDefinitionsForPrompt());
    }

    /**
     * 构建用户提示：包含原始需求 + 之前所有步骤的执行结果（每条截断至 500 字符）。
     */
    private String buildUserPrompt(String requirement, AgentContext ctx) {
        StringBuilder sb = new StringBuilder();
        sb.append("USER REQUEST: ").append(requirement).append("\n\n");

        if (!ctx.steps().isEmpty()) {
            sb.append("## Previous Steps\n");
            for (AgentStep step : ctx.steps()) {
                sb.append("Step ").append(step.stepNumber()).append(":\n");
                sb.append("  Tool: ").append(step.toolName()).append("\n");
                sb.append("  Result: ").append(truncate(step.toolResult().output(), 500)).append("\n\n");
            }
        }

        return sb.toString();
    }

    /**
     * 将 LLM 返回的 JSON 工具参数字符串解析为 Map。
     * 解析失败时兜底为 {"command": 原始输入}。
     */
    @SuppressWarnings("unchecked")
    private Map<String, Object> parseToolInput(String toolInput) {
        try {
            return objectMapper.readValue(toolInput, Map.class);
        } catch (Exception e) {
            log.warn("Failed to parse tool input: {}", toolInput, e);
            return Map.of("command", toolInput);
        }
    }

    /**
     * 生成会话摘要（步数/时间限制到达时调用）。
     * 注意：当前版本仅传入步数，缺少历史步骤和原始需求，导致摘要缺乏信息量。
     */
    private String generateSummary(AgentContext ctx) {
        String prompt = """
                You are summarizing an incomplete session. Based on the steps taken so far,
                provide a brief summary of what was accomplished and what remains to be done.

                Steps completed: %d
                """.formatted(ctx.stepCount());

        return chatClient.prompt(prompt).call().content();
    }

    // ========== 输出格式化方法 ==========

    /** 输出会话头部：会话 ID、项目路径、配置信息 */
    private String formatHeader(AgentContext ctx) {
        return "\n=== ReAct Agent Session [" + ctx.sessionId() + "] ===\n" +
                "Project: " + ctx.projectPath() + "\n" +
                "Max Steps: " + maxSteps + " | Timeout: " + timeoutSeconds + "s\n\n";
    }

    /** 输出"思考中"提示 */
    private String formatThinking(int step) {
        return "\n[Step " + step + "] ...thinking...\n";
    }

    /** 根据工具安全等级输出对应的操作提示图标 */
    private String formatAction(Tool tool) {
        String icon = switch (tool.safety()) {
            case SAFE -> "📖";
            case NEEDS_CONFIRM -> "✏️";
            case DESTRUCTIVE -> "⚠️";
        };
        return "  " + icon + " Calling: " + tool.name() + "\n";
    }

    /** 输出工具执行结果（成功/失败） */
    private String formatObservation(ToolResult result) {
        String prefix = result.success() ? "  ✅ Result:" : "  ❌ Error:";
        return prefix + "\n" + indent(result.success() ? result.output() : result.error(), 4) + "\n";
    }

    /** 输出工具未找到提示 */
    private String formatToolNotFound(String name) {
        return "  ❌ Tool not found: " + name + "\n";
    }

    /** 输出最终答案 */
    private String formatFinalAnswer(String answer) {
        return "\n=== Final Answer ===\n" + answer + "\n";
    }

    /** 文本缩进辅助方法 */
    private String indent(String text, int spaces) {
        if (text == null) return " ".repeat(spaces) + "null";
        String pad = " ".repeat(spaces);
        return pad + text.replace("\n", "\n" + pad);
    }

    /** 文本截断辅助方法 */
    private String truncate(String text, int maxLen) {
        if (text == null) return "null";
        return text.length() > maxLen ? text.substring(0, maxLen) + "..." : text;
    }
}
