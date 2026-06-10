package com.example.reactagent.shell;

import com.example.reactagent.agent.AgentContext;
import com.example.reactagent.agent.ReActAgent;
import org.jline.reader.EndOfFileException;
import org.jline.reader.LineReader;
import org.jline.reader.UserInterruptException;
import org.springframework.stereotype.Component;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * REPL Shell 主循环 — 类似 Copilot CLI 风格的交互式终端。
 * <p>
 * 自然语言输入直接发送给 {@link ReActAgent} 处理。
 * 以斜杠 / 开头的命令用于管理工作目录和会话。
 * </p>
 */
@Component
public class AgentShell {

    private static final String PROMPT = "agent> ";

    private final ReActAgent reActAgent;
    private final LineReader lineReader;

    /** 当前工作目录（默认：user.dir） */
    private Path currentDir;

    /** 所有活跃会话：sessionId → AgentContext */
    private final Map<String, AgentContext> sessions = new ConcurrentHashMap<>();

    /** 当前活跃会话 ID */
    private String currentSessionId;

    /** 会话 ID → 原始请求文本的映射 */
    private final Map<String, String> sessionRequests = new ConcurrentHashMap<>();

    public AgentShell(ReActAgent reActAgent, LineReader lineReader) {
        this.reActAgent = reActAgent;
        this.lineReader = lineReader;
        this.currentDir = Paths.get(System.getProperty("user.dir"));
    }

    /**
     * 启动 REPL 主循环。
     */
    public void start() {
        ShellPrinter.printBanner();
        ShellPrinter.printHelp();
        ShellPrinter.print("\nCurrent project: " + currentDir.toAbsolutePath().normalize());
        ShellPrinter.printSeparator();

        while (true) {
            try {
                String line = lineReader.readLine(PROMPT);
                ShellCommand cmd = ShellCommand.parse(line);
                if (!processCommand(cmd)) {
                    break;
                }
            } catch (UserInterruptException e) {
                System.out.println("\n(Type 'exit' to quit)");
            } catch (EndOfFileException e) {
                System.out.println("\nGoodbye!");
                break;
            }
        }
    }

    /**
     * 处理单个命令。
     *
     * @param cmd 解析后的命令
     * @return true 继续循环，false 退出
     */
    private boolean processCommand(ShellCommand cmd) {
        try {
            return switch (cmd.type()) {
                case TASK -> executeTask(cmd);
                case CD -> executeCd(cmd);
                case PWD -> executePwd();
                case SESSIONS -> executeSessions();
                case SWITCH -> executeSwitch(cmd);
                case HISTORY -> executeHistory();
                case HELP -> executeHelp();
                case EXIT -> executeExit();
            };
        } catch (Exception e) {
            ShellPrinter.printError(e.getMessage());
            return true;
        }
    }

    private boolean executeTask(ShellCommand cmd) {
        String requirement = cmd.argument();
        if (requirement.isBlank()) {
            return true; // 空白输入，无需处理
        }

        // 为此任务创建新会话
        AgentContext ctx = new AgentContext(currentDir.toAbsolutePath().normalize(),
                reActAgent.getMaxSteps(), reActAgent.getTimeoutSeconds());
        currentSessionId = ctx.sessionId();
        sessions.put(ctx.sessionId(), ctx);
        sessionRequests.put(ctx.sessionId(), requirement);

        ShellPrinter.print("Session: " + ctx.sessionId());
        ShellPrinter.print("Project: " + ctx.projectPath());
        ShellPrinter.printSeparator();

        // 通过 Flux 流式运行 Agent
        reActAgent.run(requirement, ctx)
                .doOnNext(ShellPrinter::print)
                .doOnComplete(() -> {
                    ShellPrinter.printSeparator();
                    ShellPrinter.print("Session " + ctx.sessionId() + " complete.");
                    ShellPrinter.printSeparator();
                })
                .doOnError(err -> {
                    ShellPrinter.printError("Agent error: " + err.getMessage());
                })
                .blockLast();

        return true;
    }

    private boolean executeCd(ShellCommand cmd) {
        String pathStr = cmd.argument();
        Path newDir;
        if (pathStr.isEmpty()) {
            newDir = Paths.get(System.getProperty("user.dir"));
        } else {
            newDir = Paths.get(pathStr);
        }
        if (newDir.toFile().exists() && newDir.toFile().isDirectory()) {
            currentDir = newDir.toAbsolutePath().normalize();
            ShellPrinter.print("Switched to: " + currentDir);
        } else {
            ShellPrinter.printError("Directory not found: " + newDir.toAbsolutePath().normalize());
        }
        return true;
    }

    private boolean executePwd() {
        ShellPrinter.print(currentDir.toAbsolutePath().normalize().toString());
        return true;
    }

    private boolean executeSessions() {
        List<ShellPrinter.SessionInfo> infoList = sessions.entrySet().stream()
                .map(e -> {
                    AgentContext ctx = e.getValue();
                    return new ShellPrinter.SessionInfo(
                            ctx.sessionId(),
                            ctx.projectPath().toString(),
                            ctx.createdAt() != null ? ctx.createdAt().toString() : "",
                            ctx.stepCount(),
                            sessionRequests.getOrDefault(ctx.sessionId(), "")
                    );
                })
                .collect(Collectors.toList());
        ShellPrinter.printSessions(infoList);
        return true;
    }

    private boolean executeSwitch(ShellCommand cmd) {
        String id = cmd.argument();
        if (sessions.containsKey(id)) {
            currentSessionId = id;
            AgentContext ctx = sessions.get(id);
            ShellPrinter.print("Switched to session: " + id);
            ShellPrinter.print("  Project: " + ctx.projectPath());
            ShellPrinter.print("  Steps: " + ctx.stepCount());
            ShellPrinter.print("  Last request: " + sessionRequests.getOrDefault(id, ""));
        } else {
            ShellPrinter.printError("Session not found: " + id);
        }
        return true;
    }

    private boolean executeHistory() {
        AgentContext ctx = getCurrentContext();
        if (ctx == null) {
            ShellPrinter.print("No active session. Start with a requirement.");
            return true;
        }
        List<ShellPrinter.StepInfo> steps = ctx.steps().stream()
                .map(s -> new ShellPrinter.StepInfo(
                        s.stepNumber(),
                        s.toolName(),
                        s.toolResult().success() ? "OK" : "FAIL"
                ))
                .collect(Collectors.toList());
        ShellPrinter.printStepHistory(steps);
        return true;
    }

    private boolean executeHelp() {
        ShellPrinter.printHelp();
        return true;
    }

    private boolean executeExit() {
        // 清理当前会话
        if (currentSessionId != null) {
            sessions.remove(currentSessionId);
            sessionRequests.remove(currentSessionId);
        }
        ShellPrinter.print("Goodbye!");
        return false;
    }

    private AgentContext getCurrentContext() {
        if (currentSessionId == null) return null;
        return sessions.get(currentSessionId);
    }
}
