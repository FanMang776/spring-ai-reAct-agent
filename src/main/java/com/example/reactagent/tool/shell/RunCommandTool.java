package com.example.reactagent.tool.shell;

import com.example.reactagent.tool.Safety;
import com.example.reactagent.tool.Tool;
import com.example.reactagent.tool.ToolResult;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * Shell 命令执行工具。
 * <p>
 * 在系统 Shell 中执行命令并返回输出。自动适配 Windows (cmd.exe) 和 Unix (sh -c)。
 * 安全等级为 DESTRUCTIVE，需要用户确认。
 * 命令执行超时时间为 60 秒。
 */
public class RunCommandTool implements Tool {

    /** 单条命令执行超时（秒） */
    private static final int TIMEOUT_SECONDS = 60;

    @Override
    public String name() {
        return "run_command";
    }

    @Override
    public String description() {
        return """
            Execute a shell command and return its output.
            Parameters:
            - command (string, required): The shell command to execute
            - workDir (string, optional): Working directory for the command
            """;
    }

    @Override
    public Map<String, Object> parameters() {
        return Map.of(
            "type", "object",
            "properties", Map.of(
                "command", Map.of("type", "string", "description", "Shell command to execute"),
                "workDir", Map.of("type", "string", "description", "Working directory")
            ),
            "required", List.of("command")
        );
    }

    @Override
    public ToolResult execute(Map<String, Object> params) {
        String command = (String) params.get("command");
        String workDirStr = (String) params.get("workDir");

        try {
            // 构建进程 — 根据操作系统选择 shell
            ProcessBuilder pb = new ProcessBuilder();
            if (isWindows()) {
                pb.command("cmd.exe", "/c", command);
            } else {
                pb.command("sh", "-c", command);
            }

            // 设置工作目录
            if (workDirStr != null && !workDirStr.isBlank()) {
                pb.directory(new java.io.File(workDirStr));
            }

            pb.redirectErrorStream(true);
            Process process = pb.start();

            // 读取输出
            StringBuilder output = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    output.append(line).append(System.lineSeparator());
                }
            }

            // 等待完成（带超时）
            boolean finished = process.waitFor(TIMEOUT_SECONDS, TimeUnit.SECONDS);
            if (!finished) {
                process.destroyForcibly();
                return ToolResult.fail("Command timed out after " + TIMEOUT_SECONDS + " seconds");
            }

            // 根据退出码判断成功/失败
            int exitCode = process.exitValue();
            if (exitCode == 0) {
                return ToolResult.ok(output.toString().trim());
            } else {
                return ToolResult.fail("Command exited with code " + exitCode + ":\n" + output.toString().trim());
            }
        } catch (Exception e) {
            return ToolResult.fail("Command execution failed: " + e.getMessage());
        }
    }

    /** 判断当前是否为 Windows 系统 */
    private boolean isWindows() {
        return System.getProperty("os.name").toLowerCase().contains("win");
    }

    @Override
    public Safety safety() {
        return Safety.DESTRUCTIVE;
    }
}
