package com.example.reactagent.persistence;

import com.example.reactagent.agent.AgentContext;
import com.example.reactagent.agent.AgentStep;

import java.util.ArrayList;
import java.util.List;

/**
 * 会话数据的序列化 DTO — 用于 JSON 持久化存储。
 */
public record SessionData(
    String sessionId,
    String projectPath,
    String createdAt,
    String requirement,
    List<StepData> steps
) {

    /** 从 AgentContext 构建 SessionData 用于持久化 */
    public static SessionData from(AgentContext ctx, String requirement) {
        List<StepData> stepDataList = new ArrayList<>();
        for (AgentStep step : ctx.steps()) {
            stepDataList.add(StepData.from(step));
        }
        return new SessionData(
            ctx.sessionId(),
            ctx.projectPath().toString(),
            ctx.createdAt().toString(),
            requirement,
            stepDataList
        );
    }

    /** 序列化单步记录 */
    public record StepData(
        int stepNumber,
        String thinking,
        String toolName,
        String toolInput,
        String finalAnswer,
        String resultOutput,
        String resultError,
        boolean resultSuccess
    ) {
        static StepData from(AgentStep step) {
            var thought = step.thought();
            var result = step.toolResult();
            return new StepData(
                step.stepNumber(),
                thought != null ? thought.thinking() : null,
                step.toolName(),
                thought != null ? thought.toolInput() : null,
                thought != null ? thought.finalAnswer() : null,
                result != null ? result.output() : null,
                result != null ? result.error() : null,
                result != null && result.success()
            );
        }
    }
}
