package com.example.reactagent.tool;

import java.util.Map;

/**
 * 工具接口 — Agent 可调用的所有能力均通过该接口定义。
 * <p>
 * 每个工具需要提供名称、描述、参数定义，以及执行逻辑。
 * 工具定义会自动拼接到 LLM 系统提示中，供模型选择调用。
 */
public interface Tool {

    /** 工具名称，LLM 通过此名称引用工具 */
    String name();

    /** 工具描述，向 LLM 说明工具的用途和参数 */
    String description();

    /** 工具参数的 JSON Schema 定义 */
    Map<String, Object> parameters();

    /** 执行工具，返回执行结果 */
    ToolResult execute(Map<String, Object> params);

    /** 工具的安全等级，用于前端展示和权限控制 */
    Safety safety();
}
