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
 * FileStructureTool 的单元测试。
 * 验证文件结构概览功能。
 */
class FileStructureToolTest {

    private final FileStructureTool tool = new FileStructureTool();

    @Test
    void shouldShowCompactStructure(@TempDir Path tempDir) throws IOException {
        Path file = tempDir.resolve("UserController.java");
        Files.writeString(file, """
            package com.example;
            
            import java.util.List;
            
            public class UserController {
                private UserService userService;
            
                public List<String> listUsers() {
                    return List.of();
                }
            
                public User getUser(Long id) {
                    return null;
                }
            }
            """);

        ToolResult result = tool.execute(Map.of("path", file.toString()));

        assertThat(result.success()).isTrue();
        assertThat(result.output()).contains("UserController");
        assertThat(result.output()).contains("listUsers");
        assertThat(result.output()).contains("getUser");
        assertThat(result.output()).contains("userService");
        assertThat(result.output()).contains("lines");
    }

    @Test
    void shouldShowInterfaceStructure(@TempDir Path tempDir) throws IOException {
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
    void shouldShowEnumStructure(@TempDir Path tempDir) throws IOException {
        Path file = tempDir.resolve("Status.java");
        Files.writeString(file, """
            package com.example;
            
            public enum Status {
                ACTIVE, INACTIVE
            }
            """);

        ToolResult result = tool.execute(Map.of("path", file.toString()));

        assertThat(result.success()).isTrue();
        assertThat(result.output()).contains("enum");
        assertThat(result.output()).contains("Status");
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
    void shouldShowExtendsAndImplements(@TempDir Path tempDir) throws IOException {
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
    void shouldShowFileLineCount(@TempDir Path tempDir) throws IOException {
        Path file = tempDir.resolve("SmallClass.java");
        Files.writeString(file, """
            package com.example;
            public class SmallClass {
                public void foo() { }
            }
            """);

        ToolResult result = tool.execute(Map.of("path", file.toString()));

        assertThat(result.success()).isTrue();
        assertThat(result.output()).contains("lines");
    }
}
