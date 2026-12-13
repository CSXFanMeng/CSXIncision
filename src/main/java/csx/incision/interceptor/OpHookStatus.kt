package csx.incision.interceptor

import java.time.Instant

/** 状态码用于控制台和命令输出，枚举名需保持兼容。 */
internal enum class OpHookState {
    NOT_CHECKED,
    ACTIVE,
    PARTIAL,
    INACTIVE,
    UNVERIFIED,
}

/** 保留失败证据，并区分当前方法未生效和无法验证覆盖范围。 */
internal enum class OpHookIssueCode(val uncertain: Boolean, val description: String) {
    BACKEND_UNAVAILABLE(false, "织入后端不可用"),
    BYTECODE_UNAVAILABLE(true, "未能确认重转换字节码"),
    SPLICE_MISSING(false, "未发现 SPLICE 入口"),
    ADVICE_MISSING(false, "未发现本插件的分派条目"),
    NMS_TARGET_MISSING(true, "未定位到对应的 NMS 方法"),
    OPERATION_UNKNOWN(true, "操作归属未确认"),
}

internal data class OpHookIssue(
    val code: OpHookIssueCode,
    val target: String? = null,
    val detail: String? = null,
) {
    fun line(operation: OpOperation): String = buildString {
        append("OP_HOOK_DETAIL operation=${operation.name} reason=${code.name}")
        target?.let { append(" target=$it") }
        append(" | ${code.description}")
        detail?.let { append("（$it）") }
    }
}

/** 共享切点同时计入授予和撤销，NMS 切点按解析出的操作归类。 */
internal data class OpHookStatus(
    val operation: OpOperation,
    val bukkitActive: Int,
    val bukkitTotal: Int,
    val nativeActive: Int,
    val nativeTotal: Int,
    val issues: List<OpHookIssue>,
    val checkedAt: Instant?,
) {
    val state: OpHookState
        get() =
            when {
                checkedAt == null -> OpHookState.NOT_CHECKED
                issues.isEmpty() -> OpHookState.ACTIVE
                bukkitActive + nativeActive > 0 -> OpHookState.PARTIAL
                issues.any { it.code.uncertain } -> OpHookState.UNVERIFIED
                else -> OpHookState.INACTIVE
            }

    /** 固定字段供监控读取，竖线后保留服主可读的简要说明。 */
    fun lines(): List<String> = buildList {
        val status = state
        val summary =
            when (status) {
                OpHookState.ACTIVE -> "已生效"
                OpHookState.NOT_CHECKED -> "暂无检查结果"
                else -> "未完整确认生效"
            }
        add(
            "OP_HOOK operation=${operation.name} status=${status.name} " +
                "bukkit=$bukkitActive/$bukkitTotal nms=$nativeActive/$nativeTotal " +
                "checkedAt=${checkedAt ?: "-"} | OP ${operation.label}切点 $summary"
        )
        issues.forEach { add(it.line(operation)) }
    }
}
