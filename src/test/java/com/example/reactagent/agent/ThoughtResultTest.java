package com.example.reactagent.agent;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * ThoughtResult 的单元测试。
 * 验证最终答案检测、工具调用检测以及空答案的处理逻辑。
 */

    @Test
    void shouldDetectFinalAnswer() {
        ThoughtResult result = new ThoughtResult("Done", null, null, "The fix is complete");
        assertThat(result.isFinalAnswer()).isTrue();
        assertThat(result.isToolCall()).isFalse();
    }

    @Test
    void shouldDetectToolCall() {
        ThoughtResult result = new ThoughtResult("Let me read the file", "read_file", "{\"path\":\"/tmp/test\"}", null);
        assertThat(result.isToolCall()).isTrue();
        assertThat(result.isFinalAnswer()).isFalse();
    }

    @Test
    void shouldHandleEmptyFinalAnswer() {
        ThoughtResult result = new ThoughtResult("Thinking...", null, null, "");
        assertThat(result.isFinalAnswer()).isFalse();
    }
}
