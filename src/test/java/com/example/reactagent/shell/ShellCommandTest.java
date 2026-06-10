package com.example.reactagent.shell;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * ShellCommand 解析功能的单元测试。
 * 验证 exit/quit、/help、/history、/sessions、/switch、/cd、/pwd 以及自然语言 TASK 命令的解析。
 */

    @Test
    void shouldParseExit() {
        ShellCommand cmd = ShellCommand.parse("exit");
        assertThat(cmd.type()).isEqualTo(ShellCommand.Type.EXIT);
    }

    @Test
    void shouldParseExitCaseInsensitive() {
        ShellCommand cmd = ShellCommand.parse("QUIT");
        assertThat(cmd.type()).isEqualTo(ShellCommand.Type.EXIT);
    }

    @Test
    void shouldParseSlashHelp() {
        ShellCommand cmd = ShellCommand.parse("/help");
        assertThat(cmd.type()).isEqualTo(ShellCommand.Type.HELP);
    }

    @Test
    void shouldParseSlashHistory() {
        ShellCommand cmd = ShellCommand.parse("/history");
        assertThat(cmd.type()).isEqualTo(ShellCommand.Type.HISTORY);
    }

    @Test
    void shouldParseSlashSessions() {
        ShellCommand cmd = ShellCommand.parse("/sessions");
        assertThat(cmd.type()).isEqualTo(ShellCommand.Type.SESSIONS);
    }

    @Test
    void shouldParseSlashSwitch() {
        ShellCommand cmd = ShellCommand.parse("/switch abc123");
        assertThat(cmd.type()).isEqualTo(ShellCommand.Type.SWITCH);
        assertThat(cmd.argument()).isEqualTo("abc123");
    }

    @Test
    void shouldParseSlashCd() {
        ShellCommand cmd = ShellCommand.parse("/cd /another/project");
        assertThat(cmd.type()).isEqualTo(ShellCommand.Type.CD);
        assertThat(cmd.argument()).contains("another");
    }

    @Test
    void shouldParseSlashPwd() {
        ShellCommand cmd = ShellCommand.parse("/pwd");
        assertThat(cmd.type()).isEqualTo(ShellCommand.Type.PWD);
    }

    @Test
    void shouldParseNaturalLanguageAsTask() {
        ShellCommand cmd = ShellCommand.parse("给 UserController 加参数校验");
        assertThat(cmd.type()).isEqualTo(ShellCommand.Type.TASK);
        assertThat(cmd.argument()).contains("参数校验");
    }

    @Test
    void shouldParseAnyTextAsTask() {
        ShellCommand cmd = ShellCommand.parse("这个 bug 是什么原因");
        assertThat(cmd.type()).isEqualTo(ShellCommand.Type.TASK);
        assertThat(cmd.argument()).contains("bug");
    }

    @Test
    void shouldHandleBlankInput() {
        ShellCommand cmd = ShellCommand.parse("");
        assertThat(cmd.type()).isEqualTo(ShellCommand.Type.TASK);
    }

    @Test
    void shouldHandleNullInput() {
        ShellCommand cmd = ShellCommand.parse(null);
        assertThat(cmd.type()).isEqualTo(ShellCommand.Type.TASK);
    }
}
