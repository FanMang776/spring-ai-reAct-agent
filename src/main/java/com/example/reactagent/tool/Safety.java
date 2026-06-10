package com.example.reactagent.tool;

/**
 * 工具安全等级枚举。
 * <p>
 * 用于区分不同危险等级的工具操作，在前端展示对应图标，以及未来实现确认流程。
 */
public enum Safety {
    /** 只读操作，安全直接执行 */
    SAFE,
    /** 写入操作，需用户确认 */
    NEEDS_CONFIRM,
    /** 命令执行等破坏性操作，需用户确认 */
    DESTRUCTIVE
}
