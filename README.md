# Spring AI ReAct Agent

基于 Spring AI 1.0.0 构建的 LLM 驱动的自主代码助手。Agent 采用 **Reason + Act (ReAct)** 循环模式，理解用户需求、逐步推理、自主调用工具——读取、写入、编辑文件，搜索代码，解析 AST，执行 Shell 命令。

## 功能特性

- **ReAct 循环**：LLM 反复进行推理（`thinking`）和行动（`tool calls`），直到生成最终答案或达到步数/时间限制
- **工具系统**：8 个内置工具，覆盖文件操作、代码搜索、AST 解析和 Shell 命令执行
- **REPL Shell**：基于 JLine3 的交互式 Shell，类似 Copilot CLI 风格，支持多会话管理
- **多会话**：可同时运行多个分析任务，在会话间切换，查看历史记录
- **会话持久化**：所有会话自动持久化到 `~/.react-agent/sessions/`，支持重启后恢复
- **智能上下文管理**：自动追踪 Token 用量，超限时触发 LLM 驱动的上下文压缩，保留核心信息
- **流式输出**：通过 Reactor Flux 实时展示每一步的思考与执行过程
- **Advisors**：日志记录（Token 用量）、重试（指数退避）、内容过滤、响应验证、对话历史注入
- **可配置**：最大步数、超时时间、Token 预算、模型、温度 —— 全部通过 `application.yml` 或环境变量控制

## 快速开始

### 环境要求

- JDK 17+
- Maven 3.8+
- 有效的 OpenAI API Key（或兼容的 API，如 DeepSeek，通过 `base-url` 配置）

### 配置

编辑 `src/main/resources/application.yml` 或设置环境变量：

```yaml
spring:
  ai:
    openai:
      base-url: ${DEEPSEEK_BASE_URL:https://api.deepseek.com}
      api-key: ${DEEPSEEK_API_KEY:your-api-key}
      chat:
        options:
          model: ${DEEPSEEK_MODEL:deepseek-chat}
          temperature: ${AGENT_TEMPERATURE:0.3}

agent:
  max-steps: 20              # 达到该步数后生成摘要
  timeout-seconds: 300       # 会话超时时间
  max-output-tokens: 4096    # LLM 输出最大 Token
  context-max-tokens: 8192   # 上下文 Token 预算，超限后触发压缩
  max-tool-output-len: 2000  # 工具输出截断长度（智能截断）
```

### 构建与运行

```bash
# 构建项目
mvn clean package -DskipTests

# 设置 API Key 并运行
set DEEPSEEK_API_KEY=sk-your-key
java -jar target/spring-ai-reAct-agent-0.1.0-SNAPSHOT.jar

# 或内联设置
set DEEPSEEK_API_KEY=sk-your-key && java -jar target/spring-ai-reAct-agent-0.1.0-SNAPSHOT.jar
```

## 使用指南

### REPL Shell

```
agent> 帮我分析这个项目的结构
```

直接输入自然语言需求，Agent 将：

1. **思考** — 逐步推理需求
2. **行动** — 调用工具（读文件、搜索代码等）
3. **观察** — 整合工具执行结果
4. **重复** — 直到生成最终答案

### Shell 命令

| 命令 | 说明 |
|------|------|
| `<自然语言>` | 向 Agent 提交任务 |
| `/cd <路径>` | 切换工作项目路径 |
| `/pwd` | 查看当前工作路径 |
| `/sessions` | 列出所有活跃会话 |
| `/switch <会话ID>` | 切换到指定会话 |
| `/history` | 查看当前会话的步骤记录 |
| `/help` | 显示帮助信息 |
| `exit` / `quit` | 退出 Shell |

### 示例

```text
agent> 分析这个项目用了哪些依赖
```

Agent 会自动搜索 `pom.xml`，读取并分析依赖，最后生成总结。

## 架构

```
┌──────────────────────────────────────────────────────────────────┐
│                         AgentShell                              │
│  (REPL: JLine3 + ShellCommand 解析 + ShellPrinter 格式化)       │
└──┬───────────────────────────────────────────────────────────────┘
   │  自然语言任务                        │  /sessions /switch /history
   ▼                                     ▼
┌──────────────────────────────────────────────────────────────────┐
│                         ReActAgent                               │
│  ┌──────────────────────────────────────────────────────┐       │
│  │                    loop()                             │       │
│  │  ┌──────┐  ┌────────┐  ┌──────────────┐  ┌───────┐  │       │
│  │  │思考  │→ │行动    │→ │ 观察         │→ │压缩   │  │       │
│  │  │(LLM) │  │(Tool)  │  │(ToolResult)  │  │(可选) │  │       │
│  │  └──────┘  └────────┘  └──────────────┘  └───────┘  │       │
│  │              ↻ 直到完成或达到限制                      │       │
│  └──────────────────────────────────────────────────────┘       │
└──┬──────────────────────────────────┬───────────────────────────┘
   │ ChatClient.prompt()              │ tool.execute()
   ▼                                  ▼
┌──────────────────────┐  ┌────────────────────────────────────────┐
│ ChatClient           │  │         ToolRegistry                    │
│ + Advisor 链         │  │  ReadFileTool   (SAFE)                 │
│                      │  │  WriteFileTool  (NEEDS_CONFIRM)        │
│  • MessageChatMemory │  │  EditFileTool   (NEEDS_CONFIRM)        │
│  • Logging           │  │  SearchFilesTool(SAFE)                 │
│  • Retry             │  │  RunCommandTool (DESTRUCTIVE)          │
│  • ContentFilter     │  │  ParseCodeTool  (SAFE)  ← AST JavaParser│
│  • Validation        │  │  FindReferencesTool(SAFE) ← 符号引用   │
└──────────────────────┘  │  FileStructureTool(SAFE) ← 文件概览   │
                          └────────────────────────────────────────┘
┌──────────────────────┐  ┌────────────────────────────────────────┐
│  ContextManager      │  │  SessionStore                          │
│  • buildPrompt       │  │  saveSession / loadSession             │
│  • checkTokenBudget  │  │  → ~/.react-agent/sessions/{id}.json  │
│  • triggerCompression│  └────────────────────────────────────────┘
│  • generateSummary   │
│  • intelligentTruncate│
└─────────┬────────────┘
          ▼
┌──────────────────────┐
│  ContextCompressor   │
│  compressSteps()     │
│  LLM 驱动的步骤压缩   │
└──────────────────────┘
```

### 核心组件

| 包路径 | 说明 |
|--------|------|
| `agent` | `ReActAgent` — 主循环；`AgentContext` — 会话状态、步数追踪；`ContextManager` — System/User Prompt 构建、Token 预算检查、上下文压缩触发；`ContextCompressor` — LLM 驱动的步骤摘要压缩；`ThoughtResult` — LLM 结构化输出；`AgentStep` — 单步记录 |
| `tool` | `Tool` 接口、`ToolRegistry`、`Safety` 安全等级、`ToolResult` |
| `tool/file` | `ReadFileTool`、`WriteFileTool`、`EditFileTool`、`SearchFilesTool` |
| `tool/ast` | `ParseCodeTool`（JavaParser AST 解析）、`FindReferencesTool`（跨文件符号引用查找）、`FileStructureTool`（文件结构概览） |
| `tool/shell` | `RunCommandTool` — 执行 Shell 命令 |
| `advisor` | `LoggingAdvisor`（Token 用量）、`RetryAdvisor`（指数退避）、`ContentFilterAdvisor`、`ValidationAdvisor` |
| `shell` | `AgentShell`（REPL 主循环）、`ShellCommand`（命令解析）、`ShellPrinter`（输出格式化） |
| `config` | `ChatClientConfig`（ChatClient + Advisor 链装配）、`SessionChatMemory`（多会话对话记忆）、`ShellConfig`（JLine3 终端配置）、`ToolConfig`（工具注册） |
| `persistence` | `SessionStore`（JSON 文件持久化）、`SessionData`（序列化 DTO） |

### 内置工具

| 工具 | 安全等级 | 说明 |
|------|---------|------|
| `read_file` | `SAFE` | 读取文件内容，支持指定行范围 |
| `write_file` | `NEEDS_CONFIRM` | 创建新文件或覆盖已有文件 |
| `edit_file` | `NEEDS_CONFIRM` | 替换文件中指定的文本块 |
| `search_files` | `SAFE` | 按内容正则或文件名 Glob 搜索文件 |
| `parse_code` | `SAFE` | 使用 JavaParser 解析 .java 文件，返回结构化类型、方法、字段信息 |
| `find_references` | `SAFE` | 跨文件查找符号引用的所有出现位置 |
| `file_structure` | `SAFE` | 快速输出 Java 文件的导入数、类型数、方法/字段行号概览 |
| `run_command` | `DESTRUCTIVE` | 执行 Shell 命令（60 秒超时） |

### Agent 循环流程

1. **系统提示** — 由 `ContextManager.buildSystemPrompt()` 构建：角色定义、行为规则、工作项目路径、8 个工具的 JSON Schema 定义
2. **用户提示** — 由 `ContextManager.buildUserPrompt()` 构建：需求锚定 + 上一步 thinking 保留 + 步骤历史智能截断 + 当前进度状态
3. **LLM 调用** — 通过 `ChatClient` 的 Advisor 链：`MessageChatMemoryAdvisor` → `LoggingAdvisor` → `RetryAdvisor` → `ContentFilterAdvisor` → `ValidationAdvisor`
4. **LLM 响应解析** — 提取 JSON 并解析为 `ThoughtResult`（包含 thinking、toolName、toolInput、finalAnswer）
5. **如果是 `finalAnswer`** — 输出并退出循环
6. **如果是 `toolCall`** — 执行工具，记录步骤：
   - 调用 `ContextManager.checkTokenBudget()` 检查 Token 预算，超限 80% 时自动触发 `ContextCompressor.compressSteps()` 压缩旧步骤
   - 通过 `AgentStep` 记录思考+执行结果，步骤追加到 `AgentContext.steps`
   - 循环继续
7. **达到步数或超时限制** — 调用 `ContextManager.generateSummary()` 生成会话摘要

## 项目结构

```
spring-ai-reAct-agent/
├── pom.xml                               # Maven 配置 (Spring Boot 3.4.5, Spring AI 1.0.0)
├── src/main/java/com/example/reactagent/
│   ├── ReActApplication.java             # Spring Boot 入口
│   ├── agent/
│   │   ├── ReActAgent.java               # 核心 ReAct 循环
│   │   ├── AgentContext.java             # 会话状态（步骤、计时、聊天记忆、压缩状态）
│   │   ├── AgentStep.java                # 单步执行记录
│   │   ├── ContextManager.java           # 上下文管理：Prompt 构建、Token 预算、压缩触发
│   │   ├── ContextCompressor.java        # LLM 驱动的步骤压缩
│   │   └── ThoughtResult.java            # LLM 结构化输出模型
│   ├── tool/
│   │   ├── Tool.java                     # 工具接口
│   │   ├── ToolRegistry.java             # 工具注册与查找
│   │   ├── ToolResult.java               # 工具执行结果
│   │   ├── Safety.java                   # 安全等级枚举
│   │   ├── file/
│   │   │   ├── ReadFileTool.java
│   │   │   ├── WriteFileTool.java
│   │   │   ├── EditFileTool.java
│   │   │   └── SearchFilesTool.java
│   │   ├── ast/                          # ← Phase 1 新增
│   │   │   ├── ParseCodeTool.java        # JavaParser AST 结构解析
│   │   │   ├── FindReferencesTool.java   # 跨文件符号引用查找
│   │   │   └── FileStructureTool.java    # 文件结构快速概览
│   │   └── shell/
│   │       └── RunCommandTool.java
│   ├── advisor/
│   │   ├── LoggingAdvisor.java           # Token 用量日志
│   │   ├── RetryAdvisor.java             # 指数退避重试
│   │   ├── ContentFilterAdvisor.java     # 内容安全过滤
│   │   └── ValidationAdvisor.java        # 响应验证
│   ├── config/
│   │   ├── ChatClientConfig.java         # ChatClient Bean（含 Advisor 链）
│   │   ├── SessionChatMemory.java        # 多会话对话记忆（ChatMemory 实现）
│   │   ├── ShellConfig.java              # JLine3 终端配置
│   │   └── ToolConfig.java               # 工具注册
│   ├── persistence/                      # ← Phase 1 新增
│   │   ├── SessionData.java              # 会话持久化 DTO
│   │   └── SessionStore.java             # JSON 文件读写存储
│   └── shell/
│       ├── AgentShell.java               # REPL 主循环（含会话管理）
│       ├── ShellCommand.java             # 命令解析
│       └── ShellPrinter.java             # 输出格式化
└── src/main/resources/
    └── application.yml                   # 应用配置
```

## 扩展 Agent

### 添加新工具

1. 创建一个实现 `Tool` 接口的类：

```java
public class MyTool implements Tool {
    @Override public String name() { return "my_tool"; }
    @Override public String description() { return "执行某些操作..."; }
    @Override public Map<String, Object> parameters() { return Map.of(...); }
    @Override public ToolResult execute(Map<String, Object> params) { ... }
    @Override public Safety safety() { return Safety.SAFE; }
}
```

2. 在 `ToolConfig` 中注册：

```java
registry.register(new MyTool());
```

工具定义会自动包含在系统提示中，供 LLM 使用。

### 配置 Agent

在 `application.yml` 中调整：

```yaml
agent:
  max-steps: 30           # 复杂任务可适当增大
  timeout-seconds: 600    # 增大超时时间
```

### 切换 LLM

Agent 使用 Spring AI 的 OpenAI Starter，支持所有兼容 OpenAI API 的服务。修改 `base-url` 和 `model` 即可：

```yaml
spring:
  ai:
    openai:
      base-url: https://api.openai.com
      chat:
        options:
          model: gpt-4o
```

## 已知问题

- **摘要缺乏上下文**：当 Agent 达到步数/时间限制时，`generateSummary()` 方法仅将步数传递给 LLM，未包含步骤历史或原始需求，导致生成的摘要没有信息量
- **步数边界**：`isStepLimitReached()` 使用 `>=` 判断，意味着第 20 步完整执行后才触发限制，摘要在第 20 步之后才生成，而非为最终答案预留容量
- **Token 预算为软限制**：`context-max-tokens` 仅作为压缩触发阈值，LLM 实际能接收的上下文长度仍取决于模型自身限制，超过模型窗口的请求会静默失败

## 依赖清单

| 依赖 | 版本 | 用途 |
|------|------|------|
| Spring Boot | 3.4.5 | 应用框架 |
| Spring AI | 1.0.0 | LLM 集成 |
| spring-ai-starter-model-openai | 1.0.0 | OpenAI/DeepSeek 兼容 API |
| JLine | 3.26.3 | 终端 REPL |
| JavaParser Core | 3.28.2 | Java 源代码 AST 解析 |
| Spring Retry + AspectJ | — | 重试机制 |
| Jackson | (Spring Boot 内置) | JSON 解析 |

## 许可证

本项目为演示项目，未指定许可证。
