package com.example.reactagent.agent;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * ThoughtResult 的单元测试。
 * 验证 record 构造和 finalAnswer/toolCall 判断功能。
 */
class ThoughtResultTest {

    @Test
    void shouldCreateToolCallResult() {
        ThoughtResult result = new ThoughtResult("思考过程", "read_file", "{\"path\": \"/test\"}", null);

        assertThat(result.thinking()).isEqualTo("思考过程");
        assertThat(result.toolName()).isEqualTo("read_file");
        assertThat(result.toolInput()).isEqualTo("{\"path\": \"/test\"}");
        assertThat(result.finalAnswer()).isNull();
        assertThat(result.isToolCall()).isTrue();
        assertThat(result.isFinalAnswer()).isFalse();
    }

    @Test
    void shouldCreateFinalAnswerResult() {
        ThoughtResult result = new ThoughtResult("最终推理", null, null, "这是最终答案");

        assertThat(result.isFinalAnswer()).isTrue();
        assertThat(result.isToolCall()).isFalse();
        assertThat(result.finalAnswer()).isEqualTo("这是最终答案");
    }

    @Test
    void shouldIdentifyNonFinalAnswer() {
        ThoughtResult result = new ThoughtResult("思考中", "search_files", "{\"pattern\": \"test\"}", null);

        assertThat(result.isFinalAnswer()).isFalse();
        assertThat(result.isToolCall()).isTrue();
    }
}
