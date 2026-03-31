package com.voice33.app.data.model

import com.google.firebase.database.IgnoreExtraProperties

@IgnoreExtraProperties
data class Room(
    val id: String = "",
    val name: String = "",
    val description: String = "",
    val password: String = "",
    val hostId: String = "",
    val creatorId: String = "",
    val channelName: String = "",
    val channelToken: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)
