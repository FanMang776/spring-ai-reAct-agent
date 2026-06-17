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
 * ParseCodeTool 的单元测试。
 * 验证 Java 文件结构化解析：类、接口、枚举的方法/字段信息提取。
 */
class ParseCodeToolTest {

    private final ParseCodeTool tool = new ParseCodeTool();

    @Test
    void shouldParseClassWithMethodsAndFields(@TempDir Path tempDir) throws IOException {
        Path file = tempDir.resolve("UserService.java");
        Files.writeString(file, """
            package com.example;
            
            import java.util.List;
            
            public class UserService {
                private String name;
                
                public List<String> getUsers() {
                    return List.of();
                }
                
                private void helper(int x) { }
            }
            """);

        ToolResult result = tool.execute(Map.of("path", file.toString()));

        assertThat(result.success()).isTrue();
        assertThat(result.output()).contains("UserService");
        assertThat(result.output()).contains("getUsers");
        assertThat(result.output()).contains("helper");
        assertThat(result.output()).contains("name");
    }

    @Test
    void shouldParseInterface(@TempDir Path tempDir) throws IOException {
        Path file = tempDir.resolve("MyInterface.java");
        Files.writeString(file, """
            package com.example;
            
            public interface MyInterface {
                void doSomething();
            }
            """);

        ToolResult result = tool.execute(Map.of("path", file.toString()));

        assertThat(result.success()).isTrue();
        assertThat(result.output()).contains("interface");
        assertThat(result.output()).contains("MyInterface");
        assertThat(result.output()).contains("doSomething");
    }

    @Test
    void shouldReturnErrorForNonJavaFile(@TempDir Path tempDir) throws IOException {
        Path file = tempDir.resolve("test.txt");
        Files.writeString(file, "not java");

        ToolResult result = tool.execute(Map.of("path", file.toString()));

        assertThat(result.success()).isFalse();
        assertThat(result.error()).contains("Not a Java file");
    }

    @Test
    void shouldReturnErrorForNonExistentFile() {
        ToolResult result = tool.execute(Map.of("path", "/nonexistent/Test.java"));

        assertThat(result.success()).isFalse();
        assertThat(result.error()).contains("not found");
    }

    @Test
    void shouldParseClassWithExtendsAndImplements(@TempDir Path tempDir) throws IOException {
        Path file = tempDir.resolve("MyClass.java");
        Files.writeString(file, """
            package com.example;
            
            import java.io.Serializable;
            
            public class MyClass extends BaseClass implements Serializable {
                public void run() { }
            }
            """);

        ToolResult result = tool.execute(Map.of("path", file.toString()));

        assertThat(result.success()).isTrue();
        assertThat(result.output()).contains("extends");
        assertThat(result.output()).contains("BaseClass");
        assertThat(result.output()).contains("implements");
        assertThat(result.output()).contains("Serializable");
    }

    @Test
    void shouldParseEnum(@TempDir Path tempDir) throws IOException {
        Path file = tempDir.resolve("Status.java");
        Files.writeString(file, """
            package com.example;
            
            public enum Status {
                ACTIVE, INACTIVE, PENDING
            }
            """);

        ToolResult result = tool.execute(Map.of("path", file.toString()));

        assertThat(result.success()).isTrue();
        assertThat(result.output()).contains("enum");
        assertThat(result.output()).contains("Status");
    }
}
