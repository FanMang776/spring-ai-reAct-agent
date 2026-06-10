package com.example.reactagent.config;

import org.jline.reader.History;
import org.jline.reader.LineReader;
import org.jline.reader.LineReaderBuilder;
import org.jline.reader.impl.history.DefaultHistory;
import org.jline.terminal.Terminal;
import org.jline.terminal.TerminalBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.io.IOException;

/**
 * Shell 终端配置类 - 配置 JLine Terminal、History 和 LineReader 等交互式 Shell 组件。
 * 启用事件扩展禁用，设置历史记录文件路径为 ~/.react-agent-history。
 */
@Configuration
public class ShellConfig {

    @Bean
    public Terminal terminal() throws IOException {
        return TerminalBuilder.builder()
                .system(true)
                .build();
    }

    @Bean
    public History shellHistory() {
        return new DefaultHistory();
    }

    @Bean
    public LineReader lineReader(Terminal terminal, History shellHistory) {
        return LineReaderBuilder.builder()
                .terminal(terminal)
                .history(shellHistory)
                .option(LineReader.Option.DISABLE_EVENT_EXPANSION, true)
                .variable(LineReader.HISTORY_FILE,
                    java.nio.file.Paths.get(System.getProperty("user.home"), ".react-agent-history"))
                .build();
    }
}
