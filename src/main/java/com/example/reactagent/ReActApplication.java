package com.example.reactagent;

import com.example.reactagent.shell.AgentShell;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.retry.annotation.EnableRetry;

/**
 * Spring Boot 应用入口。
 * 启动后以 CommandLineRunner 方式直接进入 REPL Shell，无需 Web 容器。
 */
@SpringBootApplication
@EnableRetry
public class ReActApplication implements CommandLineRunner {

    /** REPL Shell 主控，负责读取用户输入并调用 Agent */
    private final AgentShell agentShell;

    public ReActApplication(AgentShell agentShell) {
        this.agentShell = agentShell;
    }

    public static void main(String[] args) {
        SpringApplication.run(ReActApplication.class, args);
    }

    @Override
    public void run(String... args) {
        // 应用启动后立即进入交互式 Shell 循环
        agentShell.start();
    }
}
