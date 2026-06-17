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
 * ReadFileTool 的单元测试。
 * 验证全文件读取、行范围读取、文件不存在报错以及行号标注功能。
 */
class ReadFileToolTest {

    private final ReadFileTool tool = new ReadFileTool();

    @Test
    void shouldReadEntireFile(@TempDir Path tempDir) throws IOException {
        Path file = tempDir.resolve("test.txt");
        Files.writeString(file, "line1\nline2\nline3\n");

        ToolResult result = tool.execute(Map.of("path", file.toString()));

        assertThat(result.success()).isTrue();
        assertThat(result.output()).contains("line1");
        assertThat(result.output()).contains("line3");
    }

    @Test
    void shouldReadFileWithLineRange(@TempDir Path tempDir) throws IOException {
        Path file = tempDir.resolve("test.txt");
        Files.writeString(file, "line1\nline2\nline3\nline4\n");

        ToolResult result = tool.execute(Map.of(
            "path", file.toString(),
            "startLine", 2,
            "endLine", 3
        ));

        assertThat(result.success()).isTrue();
        assertThat(result.output()).contains("line2");
        assertThat(result.output()).contains("line3");
        assertThat(result.output()).doesNotContain("line1");
        assertThat(result.output()).doesNotContain("line4");
    }

    @Test
    void shouldReturnErrorForNonExistentFile() {
        ToolResult result = tool.execute(Map.of("path", "/nonexistent/file.txt"));

        assertThat(result.success()).isFalse();
        assertThat(result.error()).contains("not found");
    }

    @Test
    void shouldReportFileNameWithLineNumbers(@TempDir Path tempDir) throws IOException {
        Path file = tempDir.resolve("test.java");
        Files.writeString(file, "public class Test {\n    void run() { }\n}");

        ToolResult result = tool.execute(Map.of("path", file.toString()));

        assertThat(result.success()).isTrue();
        assertThat(result.output()).contains("     1:");
        assertThat(result.output()).contains("     2:");
    }
}
