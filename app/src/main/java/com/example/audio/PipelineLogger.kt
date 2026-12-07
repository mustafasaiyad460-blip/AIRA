package com.example.audio

import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class PipelineLogEntry(
    val timestamp: String,
    val stage: String,
    val message: String,
    val isError: Boolean = false
)

class PipelineLogger {
    private val formatter = SimpleDateFormat("HH:mm:ss.SSS", Locale.US)
    private val _logs = MutableStateFlow<List<PipelineLogEntry>>(emptyList())
    val logs: StateFlow<List<PipelineLogEntry>> = _logs.asStateFlow()

    @Synchronized
    fun log(stage: String, message: String, isError: Boolean = false, throwable: Throwable? = null) {
        val tag = "ArushiPipeline"
        if (isError) {
            Log.e(tag, "[$stage] $message", throwable)
        } else {
            Log.d(tag, "[$stage] $message")
        }
        val entry = PipelineLogEntry(
            timestamp = formatter.format(Date()),
            stage = stage,
            message = if (throwable != null) "$message (${throwable.message})" else message,
            isError = isError
        )
        val updated = (_logs.value + entry).takeLast(160)
        _logs.value = updated
    }

    @Synchronized
    fun clear() {
        _logs.value = emptyList()
    }
}
