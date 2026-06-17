package com.example.reactagent.tool;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * ToolRegistry 的单元测试。
 * 验证工具注册、按名称查找、列出所有工具以及生成 Prompt 工具定义的功能。
 */
class ToolRegistryTest {

    private ToolRegistry registry;
    private Tool dummyTool;

    @BeforeEach
    void setUp() {
        registry = new ToolRegistry();
        dummyTool = new Tool() {
            @Override
            public String name() {
                return "dummy";
            }

            @Override
            public String description() {
                return "A dummy tool for testing";
            }

            @Override
            public Map<String, Object> parameters() {
                return Map.of("type", "object", "properties", Map.of());
            }

            @Override
            public ToolResult execute(Map<String, Object> params) {
                return ToolResult.ok("executed");
            }

            @Override
            public Safety safety() {
                return Safety.SAFE;
            }
        };
    }

    @Test
    void shouldRegisterAndSelectTool() {
        registry.register(dummyTool);

        Optional<Tool> selected = registry.select("dummy");
        assertThat(selected).isPresent();
        assertThat(selected.get().name()).isEqualTo("dummy");

        Optional<Tool> notFound = registry.select("nonexistent");
        assertThat(notFound).isEmpty();
    }

    @Test
    void shouldListAllTools() {
        registry.register(dummyTool);

        List<Tool> tools = registry.listAll();
        assertThat(tools).hasSize(1);
        assertThat(tools.get(0).name()).isEqualTo("dummy");
    }

    @Test
    void shouldBuildToolDefinitionsForPrompt() {
        registry.register(dummyTool);

        String definitions = registry.buildToolDefinitionsForPrompt();
        assertThat(definitions).contains("dummy");
        assertThat(definitions).contains("A dummy tool for testing");
    }
}
