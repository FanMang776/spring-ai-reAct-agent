package com.example.reactagent.tool;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * 工具注册中心 — 管理所有 Tool 的注册、查找和提示文本生成。
 * <p>
 * 采用 Spring {@link Component} 自动注入，工具在 {@link com.example.reactagent.config.ToolConfig} 中注册。
 */
@Component
public class ToolRegistry {

    /** 已注册的工具列表 */
    private final List<Tool> tools = new ArrayList<>();

    /** 注册一个工具 */
    public void register(Tool tool) {
        tools.add(tool);
    }

    /** 按名称查找工具 */
    public Optional<Tool> select(String name) {
        return tools.stream()
                .filter(tool -> tool.name().equals(name))
                .findFirst();
    }

    /** 列出所有已注册工具 */
    public List<Tool> listAll() {
        return List.copyOf(tools);
    }

    /**
     * 生成供 LLM 系统提示使用的工具定义文本。
     * 每个工具的 name、description、safety 会被拼入提示，让 LLM 了解可用工具。
     */
    public String buildToolDefinitionsForPrompt() {
        if (tools.isEmpty()) return "";

        StringBuilder sb = new StringBuilder();
        sb.append("## Available Tools\n\n");
        for (Tool tool : tools) {
            sb.append("### ").append(tool.name()).append("\n");
            sb.append(tool.description()).append("\n");
            sb.append("Safety: ").append(tool.safety()).append("\n\n");
        }
        return sb.toString();
    }
}
