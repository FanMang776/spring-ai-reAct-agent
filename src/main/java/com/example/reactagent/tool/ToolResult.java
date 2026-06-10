package com.example.reactagent.tool;

/**
 * 工具执行结果记录。
 *
 * @param success 是否执行成功
 * @param output  成功时的输出内容
 * @param error   失败时的错误信息
 */
public record ToolResult(boolean success, String output, String error) {

    /** 创建成功结果 */
    public static ToolResult ok(String output) {
        return new ToolResult(true, output, null);
    }

    /** 创建失败结果 */
    public static ToolResult fail(String error) {
        return new ToolResult(false, null, error);
    }
}
