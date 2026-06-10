package com.example.reactagent.shell;

import com.example.reactagent.agent.AgentContext;

import java.util.List;

/**
 * Shell 格式化输出工具类 - 提供横幅、帮助信息、分隔线、会话列表和步骤历史等输出功能。
 */
public class ShellPrinter {

    private static final String SEPARATOR = "  " + "-".repeat(60);
    private static final String BANNER = """
            ╔══════════════════════════════════════════════════╗
            ║   Spring AI ReAct Agent Shell v3.0               ║
            ║   Type your requirement directly, or /help       ║
            ╚══════════════════════════════════════════════════╝
            """;

    public static void printBanner() {
        System.out.println(BANNER);
    }

    public static void printHelp() {
        System.out.println("""
                Available commands:
                  <自然语言需求>                     直接提需求，Agent 自主执行
                  /cd <path>                       切换工作项目路径
                  /pwd                             查看当前工作项目路径
                  /sessions                        列出所有活跃会话
                  /switch <sessionId>              切换到指定会话
                  /history                         查看当前会话步骤记录
                  /help                            显示此帮助信息
                  exit                             退出 Shell
                """);
    }

    public static void printSeparator() {
        System.out.println(SEPARATOR);
    }

    public static void print(String msg) {
        System.out.println(msg);
    }

    public static void printError(String msg) {
        System.out.println("[Error] " + msg);
    }

    public static void printSessions(List<? extends SessionInfo> sessions) {
        if (sessions.isEmpty()) {
            System.out.println("No active sessions.");
            return;
        }
        System.out.println("Active sessions:");
        for (SessionInfo s : sessions) {
            System.out.printf("  %s  |  %s  |  %s  |  %d steps |  %s%n",
                    s.sessionId(),
                    s.projectPath(),
                    s.createdAt() != null ? s.createdAt() : "",
                    s.stepCount(),
                    s.lastRequest() != null ? s.lastRequest() : "");
        }
    }

    public static void printStepHistory(List<StepInfo> steps) {
        if (steps == null || steps.isEmpty()) {
            System.out.println("No history in this session.");
            return;
        }
        for (StepInfo s : steps) {
            System.out.printf("  Step %d: %s → %s%n", s.stepNumber(), s.toolName(), s.status());
        }
    }

    /** 轻量 DTO，用于会话列表展示 */
    public record SessionInfo(String sessionId, String projectPath, String createdAt,
                              int stepCount, String lastRequest) {}

    /** 轻量 DTO，用于步骤历史展示 */
    public record StepInfo(int stepNumber, String toolName, String status) {}
}
