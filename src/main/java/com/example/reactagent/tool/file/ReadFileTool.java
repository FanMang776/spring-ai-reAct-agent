package com.example.reactagent.tool.file;

import com.example.reactagent.tool.Safety;
import com.example.reactagent.tool.Tool;
import com.example.reactagent.tool.ToolResult;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

/**
 * 读取文件内容工具。
 * <p>
 * 支持指定行范围（可选 startLine / endLine），
 * 输出格式包含文件名、行范围和带行号的内容。
 */
public class ReadFileTool implements Tool {

    @Override
    public String name() {
        return "read_file";
    }

    @Override
    public String description() {
        return """
            Read the contents of a file.
            Parameters:
            - path (string, required): Absolute path to the file
            - startLine (int, optional): Start line number (1-based, inclusive)
            - endLine (int, optional): End line number (1-based, inclusive)
            """;
    }

    @Override
    @SuppressWarnings("unchecked")
    public Map<String, Object> parameters() {
        return Map.of(
            "type", "object",
            "properties", Map.of(
                "path", Map.of("type", "string", "description", "Absolute file path"),
                "startLine", Map.of("type", "integer", "description", "Start line number (1-based)"),
                "endLine", Map.of("type", "integer", "description", "End line number (1-based)")
            ),
            "required", List.of("path")
        );
    }

    @Override
    public ToolResult execute(Map<String, Object> params) {
        // 获取文件路径参数
        String pathStr = (String) params.get("path");
        Path path = Path.of(pathStr);

        // 校验文件是否存在
        if (!Files.exists(path)) {
            return ToolResult.fail("File not found: " + pathStr);
        }
        if (!Files.isRegularFile(path)) {
            return ToolResult.fail("Not a regular file: " + pathStr);
        }

        try {
            // 读取所有行，计算起止行号
            List<String> lines = Files.readAllLines(path);
            int start = getIntParam(params, "startLine", 1);
            int end = getIntParam(params, "endLine", lines.size());

            // 约束行号范围
            start = Math.max(1, Math.min(start, lines.size()));
            end = Math.max(start, Math.min(end, lines.size()));

            // 拼接输出内容（带行号）
            StringBuilder sb = new StringBuilder();
            sb.append("File: ").append(pathStr).append("\n");
            sb.append("Lines ").append(start).append("-").append(end)
              .append(" of ").append(lines.size()).append("\n\n");
            for (int i = start - 1; i < end; i++) {
                sb.append(String.format("%6d: %s%n", i + 1, lines.get(i)));
            }
            return ToolResult.ok(sb.toString());
        } catch (IOException e) {
            return ToolResult.fail("Failed to read file: " + e.getMessage());
        }
    }

    @Override
    public Safety safety() {
        return Safety.SAFE;
    }

    /**
     * 从参数 Map 中读取整型参数，支持 Integer 或 String 类型。
     *
     * @param params       参数 Map
     * @param key          参数名
     * @param defaultValue 默认值
     * @return 整型参数值
     */
    private int getIntParam(Map<String, Object> params, String key, int defaultValue) {
        Object val = params.get(key);
        if (val instanceof Integer i) return i;
        if (val instanceof String s) {
            try { return Integer.parseInt(s); } catch (NumberFormatException e) { /* fall through */ }
        }
        return defaultValue;
    }
}
