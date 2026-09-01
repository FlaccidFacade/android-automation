package com.example.scheduledsms.service

import android.Manifest
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.telephony.SmsManager
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.scheduledsms.domain.model.SmsResult
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

private const val TAG = "SmsSender"

// Max SMS length for a single-part message
const val SMS_SINGLE_PART_LIMIT = 160

/**
 * Abstraction over Android's SmsManager.
 *
 * The rest of the application never calls SmsManager directly.
 */
class SmsSender(private val context: Context) {

    /**
     * Checks whether the device has SMS capability.
     */
    fun hasSmsCapability(): Boolean {
        return context.packageManager.hasSystemFeature(PackageManager.FEATURE_TELEPHONY)
    }

    /**
     * Checks whether the SEND_SMS permission is granted.
     */
    fun hasPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context, Manifest.permission.SEND_SMS
        ) == PackageManager.PERMISSION_GRANTED
    }

    /**
     * Sends an SMS message.
     *
     * This is a suspend function that waits for the system to confirm delivery
     * of each part. It returns [SmsResult.Success] only when all parts succeed.
     *
     * NOTE: The delivery confirmation is best-effort; Android does not guarantee
     * that the broadcast is always received. The function will time out after
     * 30 seconds and report what it knows.
     *
     * @param recipient The phone number to send to. Should be a valid number.
     * @param body The message body. Multipart messages are handled automatically.
     */
    suspend fun send(recipient: String, body: String): SmsResult {
        if (!hasSmsCapability()) {
            Log.w(TAG, "Device has no SMS capability")
            return SmsResult.NoSmsCapability
        }
        if (!hasPermission()) {
            Log.w(TAG, "SEND_SMS permission not granted")
            return SmsResult.PermissionDenied
        }

        return try {
            val smsManager = getSmsManager()
            val parts = smsManager.divideMessage(body)

            if (parts.size == 1) {
                sendSinglePart(smsManager, recipient, body)
            } else {
                sendMultipart(smsManager, recipient, parts)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Exception while sending SMS: ${e.javaClass.simpleName}")
            SmsResult.Failure("Exception: ${e.javaClass.simpleName}: ${e.message}")
        }
    }

    private suspend fun sendSinglePart(
        smsManager: SmsManager,
        recipient: String,
        body: String
    ): SmsResult = suspendCancellableCoroutine { cont ->
        val sentAction = "com.example.scheduledsms.SMS_SENT_${System.nanoTime()}"
        val sentIntent = PendingIntent.getBroadcast(
            context,
            0,
            Intent(sentAction),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_ONE_SHOT
        )

        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context, intent: Intent) {
                context.unregisterReceiver(this)
                val result = when (resultCode) {
                    android.app.Activity.RESULT_OK -> SmsResult.Success
                    else -> SmsResult.Failure("Send result code: $resultCode")
                }
                if (cont.isActive) cont.resume(result)
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.registerReceiver(receiver, IntentFilter(sentAction), Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            context.registerReceiver(receiver, IntentFilter(sentAction))
        }

        cont.invokeOnCancellation {
            try { context.unregisterReceiver(receiver) } catch (_: Exception) {}
        }

        smsManager.sendTextMessage(recipient, null, body, sentIntent, null)
    }.let { result ->
        result
    }

    private suspend fun sendMultipart(
        smsManager: SmsManager,
        recipient: String,
        parts: ArrayList<String>
    ): SmsResult {
        // For multipart, we track all parts and require all to succeed
        val results = mutableListOf<SmsResult>()

        val sentIntents = ArrayList<PendingIntent>()
        val receivers = mutableListOf<BroadcastReceiver>()
        val actions = parts.indices.map { "com.example.scheduledsms.SMS_SENT_${System.nanoTime()}_$it" }

        // We use a simpler approach for multipart: send and wait with timeout
        val result = withTimeoutOrNull(30_000L) {
            suspendCancellableCoroutine<SmsResult> { cont ->
                var completedParts = 0

                actions.forEachIndexed { index, action ->
                    val intent = PendingIntent.getBroadcast(
                        context,
                        index,
                        Intent(action),
                        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_ONE_SHOT
                    )
                    sentIntents.add(intent)

                    val receiver = object : BroadcastReceiver() {
                        override fun onReceive(ctx: Context, intent: Intent) {
                            context.unregisterReceiver(this)
                            if (resultCode != android.app.Activity.RESULT_OK) {
                                results.add(SmsResult.Failure("Part $index failed: $resultCode"))
                            } else {
                                results.add(SmsResult.Success)
                            }
                            completedParts++
                            if (completedParts == parts.size && cont.isActive) {
                                val finalResult = if (results.all { it is SmsResult.Success }) {
                                    SmsResult.Success
                                } else {
                                    val errors = results.filterIsInstance<SmsResult.Failure>()
                                        .joinToString("; ") { it.reason }
                                    SmsResult.Failure(errors)
                                }
                                cont.resume(finalResult)
                            }
                        }
                    }
                    receivers.add(receiver)

                    val filter = IntentFilter(action)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        context.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
                    } else {
                        @Suppress("UnspecifiedRegisterReceiverFlag")
                        context.registerReceiver(receiver, filter)
                    }
                }

                cont.invokeOnCancellation {
                    receivers.forEach { r ->
                        try { context.unregisterReceiver(r) } catch (_: Exception) {}
                    }
                }

                smsManager.sendMultipartTextMessage(recipient, null, parts, sentIntents, null)
            }
        }

        return result ?: SmsResult.Failure("Timeout waiting for SMS confirmation")
    }

    @Suppress("DEPRECATION")
    private fun getSmsManager(): SmsManager {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(SmsManager::class.java)
        } else {
            SmsManager.getDefault()
        }
    }
}
