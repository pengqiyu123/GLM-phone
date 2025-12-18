package com.autoglm.phone.agent

data class StepResult(
    val success: Boolean,
    val finished: Boolean,
    val action: Action? = null,
    val thinking: String = "",
    val message: String? = null
)

data class Action(
    val type: String,
    val payload: Map<String, Any?> = emptyMap()
)

data class ActionResult(
    val success: Boolean,
    val shouldFinish: Boolean = false,
    val message: String? = null
)

