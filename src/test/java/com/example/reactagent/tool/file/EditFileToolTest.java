package com.example.reactagent.tool.file;

import com.example.reactagent.tool.ToolResult;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * EditFileTool 的单元测试。
 * 验证文本替换、old_str 未找到时的报错、以及 old_str 不唯一时的报错。
 */
class EditFileToolTest {

    private final EditFileTool tool = new EditFileTool();

    @Test
    void shouldReplaceMatchingText(@TempDir Path tempDir) throws IOException {
        Path file = tempDir.resolve("test.java");
        Files.writeString(file, "public class Old { \n    void run() { }\n}");

        ToolResult result = tool.execute(Map.of(
            "path", file.toString(),
            "old_str", "public class Old",
            "new_str", "public class New"
        ));

        assertThat(result.success()).isTrue();
        assertThat(Files.readString(file)).contains("public class New");
        assertThat(result.output()).contains("old_str");
        assertThat(result.output()).contains("new_str");
    }

    @Test
    void shouldFailIfOldStrNotFound(@TempDir Path tempDir) throws IOException {
        Path file = tempDir.resolve("test.java");
        Files.writeString(file, "hello world");

        ToolResult result = tool.execute(Map.of(
            "path", file.toString(),
            "old_str", "nonexistent",
            "new_str", "replacement"
        ));

        assertThat(result.success()).isFalse();
        assertThat(result.error()).contains("not found");
    }

    @Test
    void shouldFailIfOldStrNotUnique(@TempDir Path tempDir) throws IOException {
        Path file = tempDir.resolve("test.java");
        Files.writeString(file, "TODO: fix this\nTODO: fix that\n");

        ToolResult result = tool.execute(Map.of(
            "path", file.toString(),
            "old_str", "TODO",
            "new_str", "DONE"
        ));

        assertThat(result.success()).isFalse();
        assertThat(result.error()).contains("not unique");
    }
}
