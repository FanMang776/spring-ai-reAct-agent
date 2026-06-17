package com.example.reactagent.agent;

import com.example.reactagent.tool.ToolRegistry;
import com.example.reactagent.tool.ToolResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 上下文管理器 — 统一管理 ReAct Agent 的上下文生命周期。
 * <p>
 * 职责：
 * <ul>
 *   <li>构建 system prompt（角色 + 工具定义 + 行为规则，同原 {@code ReActAgent.buildSystemPrompt()}）</li>
 *   <li>构建 user prompt（需求锚定 + 上一步 thinking 保留 + 智能截断，替代原暴力 500 字符截断）</li>
 *   <li>需求锚定：每轮 user prompt 开头注入原始需求 + 进度，防止长对话中目标漂移</li>
 *   <li>Token 预算检查 + 触发 LLM 压缩（通过 {@link ContextCompressor}）</li>
 *   <li>生成会话摘要（修复后的 {@code generateSummary}，传入完整步骤上下文）</li>
 * </ul>
 */
@Component
public class ContextManager {

    private static final Logger log = LoggerFactory.getLogger(ContextManager.class);

    private final ToolRegistry toolRegistry;
    private final ContextCompressor contextCompressor;
    private final int maxContextTokens;
    private final int maxToolOutputLen;

    /** 触发压缩的 Token 阈值百分比 */
    private static final double COMPRESSION_THRESHOLD = 0.80;
    /** 触发压缩所需的最少连续超阈值轮数 */
    private static final int COMPRESSION_TRIGGER_ROUNDS = 3;

    public ContextManager(ToolRegistry toolRegistry,
                          ContextCompressor contextCompressor,
                          @Value("${agent.context-max-tokens:8192}") int maxContextTokens,
                          @Value("${agent.max-tool-output-len:2000}") int maxToolOutputLen) {
        this.toolRegistry = toolRegistry;
        this.contextCompressor = contextCompressor;
        this.maxContextTokens = maxContextTokens;
        this.maxToolOutputLen = maxToolOutputLen;
    }

    // ====================== System Prompt ======================

    /**
     * 构建系统提示：Agent 角色、行为规则、当前项目路径、可用工具定义、响应格式要求。
     * 内容与原 {@code ReActAgent.buildSystemPrompt()} 一致。
     */
    public String buildSystemPrompt(AgentContext ctx) {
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

    // ====================== User Prompt ======================

    /**
     * 构建用户提示 — 轻量化设计，完整对话历史由 {@code MessageChatMemoryAdvisor} 自动注入。
     * <p>
     * 包含：
     * <ol>
     *   <li>需求锚定：原始需求 + 进度状态</li>
     *   <li>上一步 thinking 保留：上一步推理 + 工具名 + 截断后的结果</li>
     *   <li>过往步骤摘要（已压缩则使用压缩摘要，否则显示最近若干步）</li>
     *   <li>下一步指引</li>
     * </ol>
     */
    public String buildUserPrompt(String requirement, AgentContext ctx) {
        StringBuilder sb = new StringBuilder();

        // 1. 需求锚定
        sb.append("ORIGINAL GOAL: ").append(requirement).append("\n\n");
        sb.append("Progress: ").append(ctx.stepCount()).append("/").append(ctx.getMaxSteps()).append(" steps completed.\n\n");

        // 2. 已压缩时显示压缩摘要
        if (ctx.isCompressed() && ctx.getCompressedSummary() != null && !ctx.getCompressedSummary().isBlank()) {
            sb.append("## Compressed History\n");
            sb.append(ctx.getCompressedSummary()).append("\n\n");
        }

        // 3. 显示最近步骤（thinking 保留）
        List<AgentStep> steps = ctx.steps();
        if (!steps.isEmpty()) {
            AgentStep lastStep = steps.get(steps.size() - 1);

            sb.append("## Most Recent Step\n");
            sb.append("**Thinking**: ").append(lastStep.thought() != null ? lastStep.thought().thinking() : "N/A").append("\n");
            sb.append("**Action**: ").append(lastStep.toolName()).append("\n");
            sb.append("**Observation**: ").append(intelligentTruncate(lastStep.toolResult())).append("\n\n");

            // 显示前几步摘要（仅当未压缩且步骤 > 1）
            if (!ctx.isCompressed() && steps.size() > 1) {
                sb.append("## Earlier Steps\n");
                int displayFrom = Math.max(0, steps.size() - 4);
                int displayTo = steps.size() - 1; // exclude last (already shown above)
                for (int i = displayFrom; i < displayTo; i++) {
                    AgentStep s = steps.get(i);
                    sb.append("- Step ").append(s.stepNumber()).append(": ");
                    sb.append("**Action**: ").append(s.toolName()).append(" → ");
                    sb.append("**Result**: ").append(intelligentTruncate(s.toolResult())).append("\n");
                }
            }
        }

        // 4. 下一步指引
        sb.append("\n## What to Do Next\n");
        sb.append("Continue working toward the ORIGINAL GOAL above. ");
        sb.append("If the goal is fully achieved, respond with a finalAnswer.\n");

        return sb.toString();
    }

    // ====================== 智能截断 ======================

    /**
     * 智能截断工具输出 — 根据输出类型做不同策略：
     * <ul>
     *   <li>代码/长输出：保留首尾各 40%，中间省略</li>
     *   <li>错误信息：完整保留</li>
     *   <li>短输出：完整保留</li>
     * </ul>
     */
    public String intelligentTruncate(ToolResult result) {
        if (result == null) return "null";

        String text = result.success() ? result.output() : result.error();
        if (text == null || text.isBlank()) {
            return result.success() ? "(empty)" : result.error();
        }

        if (text.length() <= maxToolOutputLen) {
            return text;
        }

        // 长文本：保留头尾
        int headLen = (int) (maxToolOutputLen * 0.4);
        int tailLen = (int) (maxToolOutputLen * 0.4);
        String head = text.substring(0, headLen);
        String tail = text.substring(text.length() - tailLen);
        return head + "\n\n... [TRUNCATED " + (text.length() - maxToolOutputLen) + " chars] ...\n\n" + tail;
    }

    // ====================== Token 预算管理 ======================

    /**
     * 检查 Token 预算 — 当连续 {@code COMPRESSION_TRIGGER_ROUNDS} 轮
     * promptTokens 超过上限的 {@code COMPRESSION_THRESHOLD} 时，触发 LLM 压缩。
     */
    public void checkTokenBudget(AgentContext ctx) {
        if (ctx.isCompressed()) {
            return; // 已压缩过，不再重复
        }

        List<Integer> history = ctx.getPromptTokenHistory();
        if (history.size() < COMPRESSION_TRIGGER_ROUNDS) {
            return;
        }

        // 检查最近 N 轮是否都超阈值
        long overThresholdCount = history.stream()
                .skip(Math.max(0, history.size() - COMPRESSION_TRIGGER_ROUNDS))
                .filter(tokens -> tokens >= maxContextTokens * COMPRESSION_THRESHOLD)
                .count();

        if (overThresholdCount >= COMPRESSION_TRIGGER_ROUNDS) {
            log.warn("Token budget exceeded for {} consecutive rounds. Triggering LLM compression...", COMPRESSION_TRIGGER_ROUNDS);
            triggerCompression(ctx);
        }
    }

    /**
     * 执行压缩：取前 50% 的步骤发送给 {@link ContextCompressor} 生成摘要，
     * 然后将压缩标记设为 true。
     */
    private void triggerCompression(AgentContext ctx) {
        List<AgentStep> allSteps = ctx.steps();
        if (allSteps.size() < 2) return;

        // 取前 50% 步骤压缩（至少保留最后 2 步不压缩）
        int compressCount = Math.max(0, allSteps.size() - 3);
        if (compressCount <= 0) return;

        List<AgentStep> toCompress = allSteps.subList(0, compressCount);
        String summary = contextCompressor.compressSteps(ctx.getRequirement(), toCompress);

        ctx.setCompressed(true);
        ctx.setCompressedSummary(summary);
        log.info("Compression complete. {} steps compressed.", compressCount);
    }

    // ====================== 会话摘要 ======================

    /**
     * 生成会话摘要（步数/时间限制到达或正常结束时调用）。
     * 修复版本：传入完整步骤上下文 + 原始需求，使 LLM 能产出有意义的总结。
     * 使用 ContextCompressor 的 ChatClient 独立调用，不影响主会话的 ChatMemory。
     */
    public String generateSummary(AgentContext ctx, String requirement) {
        if (ctx.steps().isEmpty()) {
            return "No steps were executed.";
        }
        return contextCompressor.compressSteps(requirement, ctx.steps());
    }
}
