package com.example.reactagent.config;

import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.memory.InMemoryChatMemoryRepository;
import org.springframework.ai.chat.memory.MessageWindowChatMemory;
import org.springframework.ai.chat.messages.Message;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 多会话 {@link ChatMemory} 实现 — 每个 {@code conversationId} 对应一个独立的 {@link MessageWindowChatMemory}。
 * <p>
 * 配合 {@link org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor} 使用，
 * 实现每个 ReAct 会话拥有独立的对话历史窗口，自动管理 LLM 上下文注入。
 */
@Component
public class SessionChatMemory implements ChatMemory {

    private final Map<String, ChatMemory> sessions = new ConcurrentHashMap<>();

    @Override
    public void add(String conversationId, List<Message> messages) {
        getOrCreate(conversationId).add(conversationId, messages);
    }

    @Override
    public List<Message> get(String conversationId) {
        return getOrCreate(conversationId).get(conversationId);
    }

    @Override
    public void clear(String conversationId) {
        ChatMemory removed = sessions.remove(conversationId);
        if (removed != null) {
            removed.clear(conversationId);
        }
    }

    /** 清理指定会话的 ChatMemory（会话结束后调用） */
    public void clearSession(String conversationId) {
        ChatMemory removed = sessions.remove(conversationId);
        if (removed != null) {
            removed.clear(conversationId);
        }
    }

    private ChatMemory getOrCreate(String conversationId) {
        return sessions.computeIfAbsent(conversationId,
                id -> MessageWindowChatMemory.builder()
                        .chatMemoryRepository(new InMemoryChatMemoryRepository())
                        .maxMessages(20)
                        .build());
    }
}
