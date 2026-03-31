package com.voice33.app.data.service

import com.google.firebase.database.FirebaseDatabase
import com.voice33.app.data.model.User

/**
 * Service untuk mengelola user roles dan synchronization dengan Firebase
 */
object UserManagementService {
    
    // Email admin primary
    private const val ADMIN_PRIMARY_EMAIL = "cleo18568@gmail.com"
    
    // Role constants
    const val ROLE_ADMIN    = "admin"
    const val ROLE_HOST     = "host"          // ← role global baru
    const val ROLE_LISTENER = "listener"
    const val ROOM_ROLE_HOST = "host"
    
    private val db = FirebaseDatabase.getInstance().getReference("users")
    
    /**
     * Role global permanen: admin atau listener.
     * Admin primary email selalu admin, user lain default listener.
     */
    fun getRoleForEmail(email: String): String {
        return if (email.equals(ADMIN_PRIMARY_EMAIL, ignoreCase = true)) ROLE_ADMIN else ROLE_LISTENER
    }

    /**
     * Normalisasi global role: admin | host | listener.
     */
    fun normalizeGlobalRole(
        role: String?,
        email: String = "",
        isAdmin: Boolean = false
    ): String {
        return when (role?.trim()?.lowercase()) {
            ROLE_ADMIN -> ROLE_ADMIN
            ROLE_HOST -> ROLE_HOST
            ROLE_LISTENER -> ROLE_LISTENER
            else -> if (isAdmin || isAdminEmail(email)) ROLE_ADMIN else ROLE_LISTENER
        }
    }

    fun normalizeRoomRole(role: String?): String {
        return when (role?.trim()?.lowercase()) {
            ROOM_ROLE_HOST -> ROOM_ROLE_HOST
            ROLE_ADMIN     -> ROLE_ADMIN
            ROLE_LISTENER, "user", "participan", "participant", "speaker" -> ROLE_LISTENER
            else -> ROLE_LISTENER
        }
    }

    fun isPermanentAdmin(role: String?, email: String = "", isAdmin: Boolean = false): Boolean {
        return normalizeGlobalRole(role = role, email = email, isAdmin = isAdmin) == ROLE_ADMIN
    }
    
    /**
     * Check apakah role adalah listener/non-admin.
     */
    fun isUserRole(role: String?): Boolean {
        return normalizeGlobalRole(role) == ROLE_LISTENER
    }
    
    /**
     * Get display name untuk role
     */
    fun getRoleDisplayName(role: String?): String {
        return when (normalizeGlobalRole(role)) {
            ROLE_ADMIN    -> "Admin"
            ROLE_HOST     -> "Host"
            ROLE_LISTENER -> "Listener"
            else          -> "Listener"
        }
    }
    
    /**
     * Menyimpan user ke Firebase dengan role yang tepat
     */
    fun saveUserWithRole(uid: String, name: String, photoUrl: String, email: String) {
        val role = normalizeGlobalRole(getRoleForEmail(email), email = email)
        val user = User(
            uid = uid,
            name = name,
            photoUrl = photoUrl,
            email = email,
            role = role,
            isAdmin = role == ROLE_ADMIN
        )
        
        db.child(uid).setValue(user)
    }
    
    /**
     * Update role user di Firebase.
     * isAdmin = true hanya untuk role admin.
     */
    fun updateUserRole(uid: String, newRole: String, email: String = "") {
        val normalizedRole = normalizeGlobalRole(newRole, email = email)
        db.child(uid).updateChildren(
            mapOf(
                "role"    to normalizedRole,
                "isAdmin" to (normalizedRole == ROLE_ADMIN)
            )
        )
    }
    
    /**
     * Check apakah email adalah admin primary
     */
    fun isAdminEmail(email: String): Boolean {
        return email.equals(ADMIN_PRIMARY_EMAIL, ignoreCase = true)
    }
    
    /**
     * Get admin primary email (untuk debugging/logging)
     */
    fun getAdminPrimaryEmail(): String = ADMIN_PRIMARY_EMAIL
}

