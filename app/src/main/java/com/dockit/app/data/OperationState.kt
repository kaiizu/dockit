package com.dockit.app.data

data class OperationState(
    val working: Boolean = false,
    val progress: Float? = null,
    val status: String = "",
    val result: ToolResult? = null,
    val error: String? = null,
)
