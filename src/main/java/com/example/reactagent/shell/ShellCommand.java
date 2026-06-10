package com.example.reactagent.shell;

/**
 * Shell 命令解析结果。
 * <p>
 * 自然语言输入（不以 / 开头）= TASK 类型，直接发送给 ReActAgent。
 * 以斜杠 / 开头的命令用于管理工作目录和会话。
 * </p>
 *
 * @param type     命令类型
 * @param argument 命令参数字符串
 */
public record ShellCommand(Type type, String argument) {

    public enum Type {
        TASK,       // 自然语言需求 → ReActAgent
        CD,         // /cd <路径>
        PWD,        // /pwd
        SESSIONS,   // /sessions
        SWITCH,     // /switch <会话ID>
        HISTORY,    // /history
        HELP,       // /help
        EXIT;       // exit / quit（退出）
    }

    public static ShellCommand parse(String line) {
        if (line == null || line.isBlank()) {
            return new ShellCommand(Type.TASK, "");
        }
        String trimmed = line.trim();

        // 处理 exit / quit 命令
        if (trimmed.equalsIgnoreCase("exit") || trimmed.equalsIgnoreCase("quit")) {
            return new ShellCommand(Type.EXIT, "");
        }

        // 处理以 / 开头的命令
        if (trimmed.startsWith("/")) {
            return parseSlashCommand(trimmed);
        }

        // 其他所有输入视为自然语言任务
        return new ShellCommand(Type.TASK, trimmed);
    }

    private static ShellCommand parseSlashCommand(String trimmed) {
        String lower = trimmed.toLowerCase();

        if (lower.equals("/help")) {
            return new ShellCommand(Type.HELP, "");
        }
        if (lower.equals("/history")) {
            return new ShellCommand(Type.HISTORY, "");
        }
        if (lower.equals("/sessions")) {
            return new ShellCommand(Type.SESSIONS, "");
        }
        if (lower.equals("/pwd")) {
            return new ShellCommand(Type.PWD, "");
        }
        if (lower.startsWith("/switch ")) {
            String id = trimmed.substring("/switch ".length()).trim();
            return new ShellCommand(Type.SWITCH, id);
        }
        if (lower.startsWith("/cd ")) {
            String path = trimmed.substring("/cd ".length()).trim();
            return new ShellCommand(Type.CD, restoreBackslashes(path));
        }

        // 未知的斜杠命令 → 按 TASK 处理
        return new ShellCommand(Type.TASK, trimmed);
    }

    private static String restoreBackslashes(String s) {
        if (s == null || s.isEmpty()) return s;
        return s.replaceAll("^([A-Za-z]:)(?=[A-Za-z/])", "$1\\\\");
    }
}
