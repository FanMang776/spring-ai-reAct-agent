package com.example.reactagent.agent;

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
 *   <li>Token 预算追踪（由 {@link ContextManager} 维护）</li>
 *   <li>上下文压缩状态</li>
 * </ul>
 */
public class AgentContext {

    /** 会话唯一标识（取 UUID 前 8 位） */
    private final String sessionId;
    /** Agent 当前分析的项目根路径 */
    private final Path projectPath;
    /** 已执行的历史步骤列表 */
    private final List<AgentStep> steps;
    /** 会话创建时间戳 */
    private final Instant createdAt;
    /** 最大 ReAct 步数（来自配置） */
    private final int maxSteps;
    /** 超时秒数（来自配置） */
    private final long timeoutSeconds;

    // ========== 上下文管理新增字段 ==========

    /** 用户原始需求（由 ContextManager 在每轮 user prompt 开头锚定） */
    private String requirement;
    /** Token 预算追踪：每轮 prompt tokens 记录 */
    private final List<Integer> promptTokenHistory;
    /** 是否已执行 LLM 压缩旧步骤 */
    private boolean compressed;
    /** 压缩后的步骤摘要文本 */
    private String compressedSummary;

    // ========== 构造函数 ==========

    public AgentContext(Path projectPath, int maxSteps, long timeoutSeconds) {
        this.sessionId = UUID.randomUUID().toString().substring(0, 8);
        this.projectPath = projectPath;
        this.steps = new ArrayList<>();
        this.createdAt = Instant.now();
        this.maxSteps = maxSteps;
        this.timeoutSeconds = timeoutSeconds;
        this.promptTokenHistory = new ArrayList<>();
        this.compressed = false;
        this.compressedSummary = null;
        this.requirement = null;
    }

    // ========== 原始访问器 ==========

    public String sessionId() { return sessionId; }
    public Path projectPath() { return projectPath; }
    public Instant createdAt() { return createdAt; }
    public int getMaxSteps() { return maxSteps; }

    /** 添加一个执行步骤到历史记录 */
    public void addStep(AgentStep step) { steps.add(step); }
    /** 返回历史步骤的不可变副本 */
    public List<AgentStep> steps() { return List.copyOf(steps); }
    /** 获取内部步骤列表（可变，供序列化/压缩用） */
    List<AgentStep> stepsInternal() { return steps; }
    /** 当前已执行的步数 */
    public int stepCount() { return steps.size(); }
    /** 是否达到步数上限 */
    public boolean isStepLimitReached() { return steps.size() >= maxSteps; }
    /** 是否超时 */
    public boolean isTimedOut() {
        return Instant.now().isAfter(createdAt.plusSeconds(timeoutSeconds));
    }

    // ========== 上下文管理字段 ==========

    public String getRequirement() { return requirement; }
    public void setRequirement(String requirement) { this.requirement = requirement; }

    public List<Integer> getPromptTokenHistory() { return promptTokenHistory; }

    public boolean isCompressed() { return compressed; }
    public void setCompressed(boolean compressed) { this.compressed = compressed; }

    public String getCompressedSummary() { return compressedSummary; }
    public void setCompressedSummary(String compressedSummary) { this.compressedSummary = compressedSummary; }
}
