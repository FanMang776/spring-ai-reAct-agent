package com.example.reactagent.tool;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * ToolResult 的单元测试。
 * 验证成功和失败结果的创建、输出错误信息等。
 */
class ToolResultTest {

    @Test
    void shouldCreateSuccessResult() {
        ToolResult result = ToolResult.ok("operation completed");

        assertThat(result.success()).isTrue();
        assertThat(result.output()).isEqualTo("operation completed");
        assertThat(result.error()).isNull();
    }

    @Test
    void shouldCreateFailureResult() {
        ToolResult result = ToolResult.fail("something went wrong");

        assertThat(result.success()).isFalse();
        assertThat(result.output()).isNull();
        assertThat(result.error()).isEqualTo("something went wrong");
    }
}
