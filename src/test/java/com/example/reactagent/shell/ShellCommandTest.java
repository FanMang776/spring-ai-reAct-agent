package com.example.reactagent.shell;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * ShellCommand 的单元测试。
 * 验证命令解析功能。
 */
class ShellCommandTest {

    @Test
    void shouldParseTaskCommand() {
        ShellCommand cmd = ShellCommand.parse("帮我查找文件");
        assertThat(cmd.type()).isEqualTo(ShellCommand.Type.TASK);
        assertThat(cmd.argument()).isEqualTo("帮我查找文件");
    }

    @Test
    void shouldParseExitCommand() {
        ShellCommand cmd = ShellCommand.parse("exit");
        assertThat(cmd.type()).isEqualTo(ShellCommand.Type.EXIT);

        ShellCommand quit = ShellCommand.parse("quit");
        assertThat(quit.type()).isEqualTo(ShellCommand.Type.EXIT);
    }

    @Test
    void shouldParseHelpCommand() {
        ShellCommand cmd = ShellCommand.parse("/help");
        assertThat(cmd.type()).isEqualTo(ShellCommand.Type.HELP);
    }

    @Test
    void shouldParseSlashCommands() {
        ShellCommand pwd = ShellCommand.parse("/pwd");
        assertThat(pwd.type()).isEqualTo(ShellCommand.Type.PWD);

        ShellCommand hist = ShellCommand.parse("/history");
        assertThat(hist.type()).isEqualTo(ShellCommand.Type.HISTORY);
    }

    @Test
    void shouldHandleEmptyInput() {
        ShellCommand cmd = ShellCommand.parse("");
        assertThat(cmd.type()).isEqualTo(ShellCommand.Type.TASK);
    }
}
