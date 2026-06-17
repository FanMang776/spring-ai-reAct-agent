package com.example.reactagent.config;

import com.example.reactagent.tool.ToolRegistry;
import com.example.reactagent.tool.ast.FindReferencesTool;
import com.example.reactagent.tool.ast.FileStructureTool;
import com.example.reactagent.tool.ast.ParseCodeTool;
import com.example.reactagent.tool.file.*;
import com.example.reactagent.tool.shell.RunCommandTool;
import jakarta.annotation.PostConstruct;
import org.springframework.context.annotation.Configuration;

/**
 * 工具注册配置类 - 在应用启动时将文件操作、Shell 命令和 AST 解析工具注册到 ToolRegistry。
 * 注册的工具包括：读取文件、写入文件、编辑文件、搜索文件、运行命令、代码解析、引用查找和文件结构概览。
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
        registry.register(new ParseCodeTool());
        registry.register(new FindReferencesTool());
        registry.register(new FileStructureTool());
    }
}
