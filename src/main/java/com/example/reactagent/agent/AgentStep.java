package com.example.reactagent.agent;

import com.example.reactagent.tool.ToolResult;

/**
 * 单步执行记录 — 记录 ReAct 循环中一次思考 + 工具调用的完整信息。
 *
 * @param stepNumber 步骤编号（从 1 开始）
 * @param thought    该步骤的 LLM 思考结果
 * @param toolName   调用的工具名称
 * @param toolResult 工具执行结果
 */
public record AgentStep(
    int stepNumber,
    ThoughtResult thought,
    String toolName,
    ToolResult toolResult
) {}
