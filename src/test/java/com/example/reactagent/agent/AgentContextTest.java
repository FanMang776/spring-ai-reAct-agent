package com.example.reactagent.agent;

import com.example.reactagent.tool.ToolResult;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * AgentContext 的单元测试。
 * 验证步骤追踪、步骤数限制检测、超时检测、会话 ID 唯一性及项目路径存储。
 */

    @Test
    void shouldTrackSteps() {
        AgentContext ctx = new AgentContext(Path.of("/tmp"), 20, 300);

        assertThat(ctx.stepCount()).isZero();

        ctx.addStep(createStep(1, "read_file", ToolResult.ok("content")));
        ctx.addStep(createStep(2, "search_files", ToolResult.ok("found")));

        assertThat(ctx.stepCount()).isEqualTo(2);
        assertThat(ctx.steps()).hasSize(2);
    }

    @Test
    void shouldDetectStepLimit() {
        AgentContext ctx = new AgentContext(Path.of("/tmp"), 2, 300);

        ctx.addStep(createStep(1, "tool_a", ToolResult.ok("done")));
        assertThat(ctx.isStepLimitReached()).isFalse();

        ctx.addStep(createStep(2, "tool_b", ToolResult.ok("done")));
        assertThat(ctx.isStepLimitReached()).isTrue();
    }

    @Test
    void shouldNotBeTimedOutInitially() {
        AgentContext ctx = new AgentContext(Path.of("/tmp"), 20, 300);
        assertThat(ctx.isTimedOut()).isFalse();
    }

    @Test
    void shouldHaveUniqueSessionId() {
        AgentContext ctx1 = new AgentContext(Path.of("/tmp"), 20, 300);
        AgentContext ctx2 = new AgentContext(Path.of("/tmp"), 20, 300);
        assertThat(ctx1.sessionId()).isNotEqualTo(ctx2.sessionId());
    }

    @Test
    void shouldStoreProjectPath() {
        AgentContext ctx = new AgentContext(Path.of("/my/project"), 20, 300);
        assertThat(ctx.projectPath()).isEqualTo(Path.of("/my/project"));
    }

    private AgentStep createStep(int num, String toolName, ToolResult result) {
        return new AgentStep(num,
                new ThoughtResult("thinking", toolName, "{}", null),
                toolName, result);
    }
}
