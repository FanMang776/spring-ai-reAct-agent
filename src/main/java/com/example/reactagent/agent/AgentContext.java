package com.example.reactagent.agent;

import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.memory.MessageWindowChatMemory;

import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Agent 会话上下文，管理单个会话的生命周期状态。
 * <p>
 * 每个任务创建一个 {@code AgentContext} 实例，包含：
 * <ul>
 *   <li>唯一会话 ID</li>
 *   <li>目标项目路径</li>
 *   <li>已执行的历史步骤列表</li>
 *   <li>创建时间和超时判断</li>
 *   <li>Spring AI ChatMemory（当前未使用）</li>
 * </ul>
 */
public class AgentContext {

    /** 会话唯一标识（取 UUID 前 8 位） */
    private final String sessionId;
    /** Agent 当前分析的项目根路径 */
    private final Path projectPath;
    /**
     * Spring AI ChatMemory 实例（预留）。
     * 当前版本未实际接入 LLM 调用链路，历史步骤通过 buildUserPrompt() 手动拼接。
     */
    private final ChatMemory chatMemory;
    /** 已执行的历史步骤列表 */
    private final List<AgentStep> steps;
    /** 会话创建时间戳 */
    private final Instant createdAt;
    /** 最大 ReAct 步数（来自配置） */
    private final int maxSteps;
    /** 超时秒数（来自配置） */
    private final long timeoutSeconds;

    public AgentContext(Path projectPath, int maxSteps, long timeoutSeconds) {
        this.sessionId = UUID.randomUUID().toString().substring(0, 8);
        this.projectPath = projectPath;
        // 创建 ChatMemory 实例但暂未接入 LLM 调用（TODO）
        this.chatMemory = MessageWindowChatMemory.builder()
                .chatMemoryRepository(new org.springframework.ai.chat.memory.InMemoryChatMemoryRepository())
                .maxMessages(20)
                .build();
        this.steps = new ArrayList<>();
        this.createdAt = Instant.now();
        this.maxSteps = maxSteps;
        this.timeoutSeconds = timeoutSeconds;
    }

    public String sessionId() { return sessionId; }
    public Path projectPath() { return projectPath; }
    public ChatMemory chatMemory() { return chatMemory; }
    public Instant createdAt() { return createdAt; }

    /** 添加一个执行步骤到历史记录 */
    public void addStep(AgentStep step) { steps.add(step); }
    /** 返回历史步骤的不可变副本 */
    public List<AgentStep> steps() { return List.copyOf(steps); }
    /** 当前已执行的步数 */
    public int stepCount() { return steps.size(); }
    /** 是否达到步数上限（使用 >= 判断，即第 maxSteps 步执行后触发） */
    public boolean isStepLimitReached() { return steps.size() >= maxSteps; }
    /** 是否超时 */
    public boolean isTimedOut() {
        return Instant.now().isAfter(createdAt.plusSeconds(timeoutSeconds));
    }
}
