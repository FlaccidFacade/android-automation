package com.example.scheduledsms.domain.model

/**
 * Represents a single SMS send attempt (success or failure).
 */
data class MessageHistory(
    val id: Long = 0,
    val scheduledMessageId: Long,
    val recipient: String,
    val messageBody: String,
    /** Epoch millis when the send was attempted. */
    val attemptedAt: Long = System.currentTimeMillis(),
    val result: SendResult,
    /** Human-readable error description, null on success. */
    val errorMessage: String? = null
)

enum class SendResult {
    SUCCESS,
    FAILED,
    MISSED,           // One-time message that passed while device was off
    PERMISSION_DENIED,
    NO_SMS_CAPABILITY,
    SCHEDULE_DISABLED,
    SCHEDULE_DELETED
}
