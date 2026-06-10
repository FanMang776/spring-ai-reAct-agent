package com.example.reactagent.agent;

import com.fasterxml.jackson.annotation.JsonPropertyDescription;

/**
 * LLM 返回的结构化思考结果。
 * <p>
 * Agent 要求 LLM 以 JSON 格式输出，包含推理过程、工具调用信息或最终答案。
 * 每次 ReAct 循环中，callLLM() 将 LLM 输出反序列化为该对象。
 *
 * @param thinking    LLM 的逐步推理过程
 * @param toolName    要调用的工具名称，若为 finalAnswer 则为 null
 * @param toolInput   工具参数字符串（JSON 格式），若为 finalAnswer 则为 null
 * @param finalAnswer 直接给用户的最终答案，若为工具调用则为 null
 */
public record ThoughtResult(
    @JsonPropertyDescription("The agent's reasoning process") String thinking,
    @JsonPropertyDescription("Tool name to call, null if this is a final answer") String toolName,
    @JsonPropertyDescription("Tool parameters as JSON string") String toolInput,
    @JsonPropertyDescription("Final answer to user, null if calling a tool") String finalAnswer
) {
    /** 是否为最终答案（finalAnswer 非空） */
    public boolean isFinalAnswer() {
        return finalAnswer != null && !finalAnswer.isBlank();
    }

    /** 是否为工具调用（toolName 非空） */
    public boolean isToolCall() {
        return toolName != null && !toolName.isBlank();
    }
}
