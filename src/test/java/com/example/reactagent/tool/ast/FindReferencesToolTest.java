package com.example.reactagent.tool.ast;

import com.example.reactagent.tool.ToolResult;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * FindReferencesTool 的单元测试。
 * 验证跨文件符号引用查找功能。
 */
class FindReferencesToolTest {

    private final FindReferencesTool tool = new FindReferencesTool();

    @Test
    void shouldFindMethodReferenceInSingleFile(@TempDir Path tempDir) throws IOException {
        Path file = tempDir.resolve("Service.java");
        Files.writeString(file, """
            package com.example;
            public class Service {
                public void doWork() {
                    helper();
                }
                private void helper() { }
            }
            """);

        ToolResult result = tool.execute(Map.of(
            "directory", tempDir.toString(),
            "symbol", "helper"
        ));

        assertThat(result.success()).isTrue();
        assertThat(result.output()).contains("helper");
    }

    @Test
    void shouldFindReferencesAcrossMultipleFiles(@TempDir Path tempDir) throws IOException {
        // File A: defines findUser
        Path a = tempDir.resolve("UserService.java");
        Files.writeString(a, """
            package com.example;
            public class UserService {
                public void findUser() { }
            }
            """);

        // File B: calls findUser
        Path b = tempDir.resolve("OrderService.java");
        Files.writeString(b, """
            package com.example;
            public class OrderService {
                private final UserService userService;
                public void process() {
                    userService.findUser();
                }
            }
            """);

        ToolResult result = tool.execute(Map.of(
            "directory", tempDir.toString(),
            "symbol", "findUser"
        ));

        assertThat(result.success()).isTrue();
        assertThat(result.output()).contains("UserService.java");
        assertThat(result.output()).contains("OrderService.java");
    }

    @Test
    void shouldReturnNoReferencesForUnknownSymbol(@TempDir Path tempDir) throws IOException {
        Path file = tempDir.resolve("Test.java");
        Files.writeString(file, """
            package com.example;
            public class Test { }
            """);

        ToolResult result = tool.execute(Map.of(
            "directory", tempDir.toString(),
            "symbol", "nonExistent"
        ));

        assertThat(result.success()).isTrue();
        assertThat(result.output()).contains("No references found");
    }

    @Test
    void shouldReturnErrorForMissingDirectory() {
        ToolResult result = tool.execute(Map.of(
            "directory", "/nonexistent/dir",
            "symbol", "foo"
        ));

        assertThat(result.success()).isFalse();
        assertThat(result.error()).contains("not found");
    }

    @Test
    void shouldReturnErrorForMissingSymbol() {
        ToolResult result = tool.execute(Map.of(
            "directory", System.getProperty("user.dir"),
            "symbol", ""
        ));

        assertThat(result.success()).isFalse();
        assertThat(result.error()).contains("required");
    }

    @Test
    void shouldFindTypeReference(@TempDir Path tempDir) throws IOException {
        Path a = tempDir.resolve("MyDto.java");
        Files.writeString(a, """
            package com.example;
            public class MyDto {
                private String name;
            }
            """);

        Path b = tempDir.resolve("MyService.java");
        Files.writeString(b, """
            package com.example;
            public class MyService {
                private MyDto dto;
                public void process(MyDto input) { }
            }
            """);

        ToolResult result = tool.execute(Map.of(
            "directory", tempDir.toString(),
            "symbol", "MyDto"
        ));

        assertThat(result.success()).isTrue();
        assertThat(result.output()).contains("MyDto");
        assertThat(result.output()).contains("MyService.java");
    }
}
