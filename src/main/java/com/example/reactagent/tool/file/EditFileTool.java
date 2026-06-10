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
 * 文件编辑工具 — 替换文件中指定的文本块。
 * <p>
 * 类似 IDE 中的"查找替换"功能。要求 old_str 在文件中唯一，
 * 避免歧义替换。安全等级为 NEEDS_CONFIRM。
 */
public class EditFileTool implements Tool {

    @Override
    public String name() {
        return "edit_file";
    }

    @Override
    public String description() {
        return """
            Replace a specific text block in a file. The old_str must be unique in the file.
            Parameters:
            - path (string, required): Absolute path to the file
            - old_str (string, required): Exact text to replace (must be unique in file)
            - new_str (string, required): Replacement text
            """;
    }

    @Override
    public Map<String, Object> parameters() {
        return Map.of(
            "type", "object",
            "properties", Map.of(
                "path", Map.of("type", "string", "description", "Absolute file path"),
                "old_str", Map.of("type", "string", "description", "Exact text to replace"),
                "new_str", Map.of("type", "string", "description", "Replacement text")
            ),
            "required", List.of("path", "old_str", "new_str")
        );
    }

    @Override
    public ToolResult execute(Map<String, Object> params) {
        String pathStr = (String) params.get("path");
        String oldStr = (String) params.get("old_str");
        String newStr = (String) params.get("new_str");
        Path path = Path.of(pathStr);

        // 校验文件存在
        if (!Files.exists(path)) {
            return ToolResult.fail("File not found: " + pathStr);
        }

        try {
            String content = Files.readString(path);
            // 统计 old_str 出现次数（必须唯一）
            int count = countOccurrences(content, oldStr);

            if (count == 0) {
                return ToolResult.fail("old_str not found in file: " + pathStr);
            }
            if (count > 1) {
                return ToolResult.fail(String.format(
                    "old_str is not unique (found %d occurrences). Provide more context to make it unique.", count));
            }

            // 执行替换并写回文件
            String newContent = content.replace(oldStr, newStr);
            Files.writeString(path, newContent);

            return ToolResult.ok(String.format("File edited successfully: %s%n--- old_str ---%n%s%n--- new_str ---%n%s",
                pathStr, oldStr, newStr));
        } catch (IOException e) {
            return ToolResult.fail("Failed to edit file: " + e.getMessage());
        }
    }

    /** 统计子字符串在文本中出现的次数 */
    private int countOccurrences(String text, String substr) {
        int count = 0;
        int idx = 0;
        while ((idx = text.indexOf(substr, idx)) != -1) {
            count++;
            idx += substr.length();
        }
        return count;
    }

    @Override
    public Safety safety() {
        return Safety.NEEDS_CONFIRM;
    }
}
