package com.example.reactagent.tool;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * ToolResult 的单元测试。
 * 验证成功结果和失败结果的创建及其属性是否正确。
 */

    @Test
    void okShouldCreateSuccessResult() {
        ToolResult result = ToolResult.ok("Operation completed");

        assertThat(result.success()).isTrue();
        assertThat(result.output()).isEqualTo("Operation completed");
        assertThat(result.error()).isNull();
    }

    @Test
    void failShouldCreateErrorResult() {
        ToolResult result = ToolResult.fail("Something went wrong");

        assertThat(result.success()).isFalse();
        assertThat(result.output()).isNull();
        assertThat(result.error()).isEqualTo("Something went wrong");
    }
}
