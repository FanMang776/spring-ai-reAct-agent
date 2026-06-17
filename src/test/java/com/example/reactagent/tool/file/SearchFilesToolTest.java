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
 * SearchFilesTool 的单元测试。
 * 验证内容搜索、Glob 文件查找以及目录不存在时的错误处理。
 */
class SearchFilesToolTest {

    private final SearchFilesTool tool = new SearchFilesTool();

    @Test
    void shouldSearchContentInFiles(@TempDir Path tempDir) throws IOException {
        Files.writeString(tempDir.resolve("A.java"), "public class A { }");
        Files.writeString(tempDir.resolve("B.java"), "public class B extends A { }");
        Files.writeString(tempDir.resolve("test.txt"), "some text");

        ToolResult result = tool.execute(Map.of(
            "directory", tempDir.toString(),
            "pattern", "class",
            "fileTypes", ".java"
        ));

        assertThat(result.success()).isTrue();
        assertThat(result.output()).contains("A.java");
        assertThat(result.output()).contains("B.java");
        assertThat(result.output()).doesNotContain("test.txt");
    }

    @Test
    void shouldFindFilesByGlob(@TempDir Path tempDir) throws IOException {
        Files.createDirectories(tempDir.resolve("src/main/java/com/example"));
        Files.writeString(tempDir.resolve("src/main/java/com/example/Main.java"), "class Main{}");

        ToolResult result = tool.execute(Map.of(
            "directory", tempDir.toString(),
            "glob", "**/*.java"
        ));

        assertThat(result.success()).isTrue();
        assertThat(result.output()).contains("Main.java");
    }

    @Test
    void shouldReturnErrorForNonExistentDirectory() {
        ToolResult result = tool.execute(Map.of(
            "directory", "/nonexistent",
            "pattern", "test"
        ));

        assertThat(result.success()).isFalse();
    }
}
