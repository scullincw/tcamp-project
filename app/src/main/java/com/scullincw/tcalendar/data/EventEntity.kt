package com.scullincw.tcalendar.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "events",
    indices = [
        Index(value = ["startAt"]),
        Index(value = ["endAt"]),
        Index(value = ["icsUid"]),
        Index(value = ["subscriptionId"]),
        Index(value = ["subscriptionId", "icsUid"]),
    ]
)
data class EventEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val title: String,
    val startAt: Long,
    val endAt: Long,
    val allDay: Boolean,
    val location: String? = null,
    val notes: String? = null,
    /**
     * 事件来源：0=本地创建（LOCAL） 1=导入（IMPORT） 2=订阅（SUBSCRIPTION）
     */
    val sourceType: Int = 0,
    /**
     * RFC5545 VEVENT.UID，用于导入/订阅的幂等去重与更新。
     */
    val icsUid: String? = null,
    /**
     * 网络订阅来源（E2），本地/文件导入可为空。
     */
    val subscriptionId: Long? = null,
    val icsEtag: String? = null,
    val icsLastModified: String? = null,
    val createdAt: Long,
    val updatedAt: Long
)


