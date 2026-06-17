package com.example.reactagent.tool.shell;

import com.example.reactagent.tool.ToolResult;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * RunCommandTool 的单元测试。
 * 验证命令执行、命令不存在时的错误处理以及指定工作目录的功能。
 */
class RunCommandToolTest {

    private final RunCommandTool tool = new RunCommandTool();

    @Test
    void shouldRunEchoCommand() {
        ToolResult result = tool.execute(Map.of("command", "echo hello world"));

        assertThat(result.success()).isTrue();
        assertThat(result.output()).contains("hello world");
    }

    @Test
    void shouldFailForNonExistentCommand() {
        ToolResult result = tool.execute(Map.of("command", "nonexistent_cmd_xyz 2>&1"));

        assertThat(result.success()).isFalse();
    }

    @Test
    void shouldWorkFromSpecifiedWorkingDirectory() {
        String dir = System.getProperty("java.io.tmpdir");
        String cmd = System.getProperty("os.name").toLowerCase().contains("win")
            ? "echo %cd%"
            : "pwd";
        ToolResult result = tool.execute(Map.of(
            "command", cmd,
            "workDir", dir
        ));

        assertThat(result.success()).isTrue();
    }
}
