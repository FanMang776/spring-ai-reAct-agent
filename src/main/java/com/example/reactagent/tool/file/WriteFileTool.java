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
 * 文件写入工具。
 * <p>
 * 创建新文件或覆盖已有文件。自动创建父目录。
 * 安全等级为 NEEDS_CONFIRM，需要用户确认后才能执行。
 */
public class WriteFileTool implements Tool {

    @Override
    public String name() {
        return "write_file";
    }

    @Override
    public String description() {
        return """
            Create a new file or overwrite an existing file with new content.
            Parameters:
            - path (string, required): Absolute path to create/write
            - content (string, required): File content to write
            """;
    }

    @Override
    public Map<String, Object> parameters() {
        return Map.of(
            "type", "object",
            "properties", Map.of(
                "path", Map.of("type", "string", "description", "Absolute file path"),
                "content", Map.of("type", "string", "description", "Content to write")
            ),
            "required", List.of("path", "content")
        );
    }

    @Override
    public ToolResult execute(Map<String, Object> params) {
        String pathStr = (String) params.get("path");
        String content = (String) params.get("content");
        Path path = Path.of(pathStr);

        try {
            // 确保父目录存在
            Files.createDirectories(path.getParent());
            boolean existed = Files.exists(path);
            Files.writeString(path, content);

            String msg = existed
                ? "File overwritten: " + pathStr
                : "File created: " + pathStr;
            return ToolResult.ok(msg);
        } catch (IOException e) {
            return ToolResult.fail("Failed to write file: " + e.getMessage());
        }
    }

    @Override
    public Safety safety() {
        return Safety.NEEDS_CONFIRM;
    }
}
