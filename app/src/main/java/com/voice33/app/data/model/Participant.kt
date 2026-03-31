package com.voice33.app.data.model

import com.google.firebase.database.IgnoreExtraProperties

@IgnoreExtraProperties
data class Participant(
    val uid: String = "",
    val name: String = "",
    val role: String = "listener",
    val isMuted: Boolean = true,
    val photoUrl: String = ""
)
