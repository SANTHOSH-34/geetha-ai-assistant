package com.geetha.geetha.models

data class ResponseResult(
    val text: String,
    val langCode: String,
    val sources: List<String> = emptyList(),
    val success: Boolean = true,
    val errorCode: String? = null
)

