package com.example.reactagent.agent;

import com.example.reactagent.tool.ToolResult;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * AgentContext 的单元测试。
 * 验证会话创建、步骤记录和步数限制功能。
 */
class AgentContextTest {

    @Test
    void shouldCreateContextWithProjectPath() {
        AgentContext ctx = new AgentContext(Path.of("/test"), 20, 300);

        assertThat(ctx.sessionId()).isNotBlank();
        assertThat(ctx.projectPath()).isEqualTo(Path.of("/test"));
        assertThat(ctx.stepCount()).isZero();
    }

    @Test
    void shouldRecordStep() {
        AgentContext ctx = new AgentContext(Path.of("/test"), 20, 300);
        ThoughtResult thought = new ThoughtResult("thinking", null, null, "answer");
        ctx.addStep(new AgentStep(1, thought, "tool", ToolResult.ok("ok")));

        assertThat(ctx.stepCount()).isEqualTo(1);
        assertThat(ctx.steps()).hasSize(1);
    }

    @Test
    void shouldDetectStepLimit() {
        AgentContext ctx = new AgentContext(Path.of("/test"), 1, 300);
        ThoughtResult thought = new ThoughtResult("thinking", null, null, "answer");
        ctx.addStep(new AgentStep(1, thought, "tool", ToolResult.ok("ok")));
        assertThat(ctx.isStepLimitReached()).isTrue();
    }

    @Test
    void shouldNotReachStepLimit() {
        AgentContext ctx = new AgentContext(Path.of("/test"), 2, 300);
        ThoughtResult thought = new ThoughtResult("thinking", null, null, "answer");
        ctx.addStep(new AgentStep(1, thought, "tool", ToolResult.ok("ok")));
        assertThat(ctx.isStepLimitReached()).isFalse();
    }
}
