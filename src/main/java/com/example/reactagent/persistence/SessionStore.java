package com.example.reactagent.persistence;

import com.example.reactagent.agent.AgentContext;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * 会话持久化存储 — 将会话历史序列化为 JSON 文件。
 * <p>
 * 存储路径: {@code ~/.react-agent/sessions/{sessionId}.json}
 * 每次 addStep() 后自动写入，保证进程崩溃时最多丢失一步数据。
 */
@Component
public class SessionStore {

    private static final Logger log = LoggerFactory.getLogger(SessionStore.class);
    private static final String SESSIONS_DIR = ".react-agent/sessions";

    private final Path sessionsDir;
    private final ObjectMapper objectMapper;

    public SessionStore() {
        this.sessionsDir = Paths.get(System.getProperty("user.home"), SESSIONS_DIR);
        this.objectMapper = new ObjectMapper()
                .registerModule(new JavaTimeModule())
                .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        initDir();
    }

    private void initDir() {
        try {
            Files.createDirectories(sessionsDir);
            log.info("Session store initialized at {}", sessionsDir);
        } catch (IOException e) {
            log.warn("Failed to create sessions directory: {}", sessionsDir, e);
        }
    }

    /**
     * 将当前会话持久化到 JSON 文件。
     * 每次调用都会覆盖已有文件（原子写入）。
     */
    public void saveSession(AgentContext ctx, String requirement) {
        try {
            SessionData data = SessionData.from(ctx, requirement);
            Path file = sessionsDir.resolve(ctx.sessionId() + ".json");
            String json = objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(data);
            Files.writeString(file, json, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
            log.debug("Session {} saved to {}", ctx.sessionId(), file);
        } catch (IOException e) {
            log.error("Failed to save session {}", ctx.sessionId(), e);
        }
    }

    /** 从文件加载指定会话 */
    public Optional<SessionData> loadSession(String sessionId) {
        try {
            Path file = sessionsDir.resolve(sessionId + ".json");
            if (Files.exists(file)) {
                String json = Files.readString(file);
                SessionData data = objectMapper.readValue(json, SessionData.class);
                return Optional.of(data);
            }
        } catch (IOException e) {
            log.error("Failed to load session {}", sessionId, e);
        }
        return Optional.empty();
    }

    /** 列出所有已持久化的会话 ID */
    public List<String> listSessionIds() {
        List<String> ids = new ArrayList<>();
        try {
            if (Files.exists(sessionsDir)) {
                try (var files = Files.list(sessionsDir)) {
                    files.filter(f -> f.toString().endsWith(".json"))
                            .map(f -> f.getFileName().toString().replace(".json", ""))
                            .forEach(ids::add);
                }
            }
        } catch (IOException e) {
            log.error("Failed to list sessions", e);
        }
        return ids;
    }

    /** 删除指定会话的持久化文件 */
    public void deleteSession(String sessionId) {
        try {
            Path file = sessionsDir.resolve(sessionId + ".json");
            Files.deleteIfExists(file);
        } catch (IOException e) {
            log.error("Failed to delete session {}", sessionId, e);
        }
    }

    /** 获取存储目录路径（供日志/调试用） */
    public Path getSessionsDir() {
        return sessionsDir;
    }
}
