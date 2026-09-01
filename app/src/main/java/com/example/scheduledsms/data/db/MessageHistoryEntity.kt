package com.example.scheduledsms.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.scheduledsms.domain.model.SendResult

@Entity(
    tableName = "message_history",
    foreignKeys = [
        ForeignKey(
            entity = ScheduledMessageEntity::class,
            parentColumns = ["id"],
            childColumns = ["scheduledMessageId"],
            onDelete = ForeignKey.SET_DEFAULT
        )
    ],
    indices = [Index("scheduledMessageId")]
)
data class MessageHistoryEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    /** References the schedule; can be null if the schedule was deleted (SET_DEFAULT). */
    val scheduledMessageId: Long? = null,
    val recipient: String,
    val messageBody: String,
    val attemptedAt: Long,
    val result: SendResult,
    val errorMessage: String?
)
