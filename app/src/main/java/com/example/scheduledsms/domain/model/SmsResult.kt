package com.example.scheduledsms.domain.model

/**
 * Result of an SMS send attempt.
 */
sealed class SmsResult {
    object Success : SmsResult()
    data class Failure(val reason: String) : SmsResult()
    object PermissionDenied : SmsResult()
    object NoSmsCapability : SmsResult()
}
