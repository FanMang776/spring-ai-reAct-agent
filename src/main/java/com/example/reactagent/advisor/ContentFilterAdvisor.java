package com.example.reactagent.advisor;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.ai.chat.client.advisor.api.AdvisorChain;
import org.springframework.ai.chat.client.advisor.api.BaseAdvisor;
import org.springframework.core.Ordered;
import org.springframework.stereotype.Component;

import java.util.regex.Pattern;

/**
 * 内容过滤器顾问 - 检测并掩码用户输入中的敏感信息（如密码、密钥、Token、API Key 等）。
 * 在请求发送到 LLM 之前进行脱敏处理，防止敏感信息泄露。
 */
@Component
public class ContentFilterAdvisor implements BaseAdvisor {

    private static final Logger log = LoggerFactory.getLogger(ContentFilterAdvisor.class);

    private static final Pattern SENSITIVE_PATTERN =
            Pattern.compile("(密码[是:：]?|password[=:]?|密钥[=:]?|secret[=:]?|api.?key[=:]?|token[=:]?)\\s*([\\w@#$%^&*!]{4,})",
                    Pattern.CASE_INSENSITIVE);

    private static final String MASK = "****";

    @Override
    public String getName() {
        return "ContentFilterAdvisor";
    }

    @Override
    public ChatClientRequest before(ChatClientRequest request, AdvisorChain chain) {
        String content = request.prompt().getContents();
        String masked = SENSITIVE_PATTERN.matcher(content).replaceAll("$1" + MASK);

        if (!masked.equals(content)) {
            log.info("Sensitive content detected and masked in user input.");
        }

        var mutated = request.mutate()
                .prompt(mutatePrompt(request, masked))
                .build();
        return mutated;
    }

    @Override
    public ChatClientResponse after(ChatClientResponse response, AdvisorChain chain) {
        return response;
    }

    @Override
    public int getOrder() {
        return Ordered.LOWEST_PRECEDENCE - 30;
    }

    private org.springframework.ai.chat.prompt.Prompt mutatePrompt(
            ChatClientRequest request, String maskedContent) {
        return new org.springframework.ai.chat.prompt.Prompt(maskedContent,
                request.prompt().getOptions());
    }
}
