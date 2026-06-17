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
 * WriteFileTool 的单元测试。
 * 验证新建文件、覆盖已有文件以及自动创建父目录的功能。
 */
class WriteFileToolTest {

    private final WriteFileTool tool = new WriteFileTool();

    @Test
    void shouldCreateNewFile(@TempDir Path tempDir) {
        Path file = tempDir.resolve("newfile.txt");

        ToolResult result = tool.execute(Map.of(
            "path", file.toString(),
            "content", "hello world"
        ));

        assertThat(result.success()).isTrue();
        assertThat(Files.exists(file)).isTrue();
    }

    @Test
    void shouldOverwriteExistingFile(@TempDir Path tempDir) throws IOException {
        Path file = tempDir.resolve("existing.txt");
        Files.writeString(file, "old content");

        ToolResult result = tool.execute(Map.of(
            "path", file.toString(),
            "content", "new content"
        ));

        assertThat(result.success()).isTrue();
        assertThat(Files.readString(file)).isEqualTo("new content");
        assertThat(result.output()).contains("overwritten");
    }

    @Test
    void shouldCreateParentDirectories(@TempDir Path tempDir) {
        Path file = tempDir.resolve("deep/nested/file.txt");

        ToolResult result = tool.execute(Map.of(
            "path", file.toString(),
            "content", "deep content"
        ));

        assertThat(result.success()).isTrue();
        assertThat(Files.exists(file)).isTrue();
    }
}
