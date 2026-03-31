package com.voice33.app.data.model

data class User(
    val uid: String = "",
    val name: String = "",
    val photoUrl: String = "",
    val email: String = "",
    val role: String = "listener",
    val isAdmin: Boolean = false
)
