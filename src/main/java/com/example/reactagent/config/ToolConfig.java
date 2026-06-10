package com.example.reactagent.config;

import com.example.reactagent.tool.ToolRegistry;
import com.example.reactagent.tool.file.*;
import com.example.reactagent.tool.shell.RunCommandTool;
import jakarta.annotation.PostConstruct;
import org.springframework.context.annotation.Configuration;

/**
 * 工具注册配置类 - 在应用启动时将文件操作和 Shell 命令工具注册到 ToolRegistry。
 * 注册的工具包括：读取文件、写入文件、编辑文件、搜索文件和运行命令。
 */
@Configuration
public class ToolConfig {

    private final ToolRegistry registry;

    public ToolConfig(ToolRegistry registry) {
        this.registry = registry;
    }

    @PostConstruct
    public void registerTools() {
        registry.register(new ReadFileTool());
        registry.register(new WriteFileTool());
        registry.register(new EditFileTool());
        registry.register(new SearchFilesTool());
        registry.register(new RunCommandTool());
    }
}
