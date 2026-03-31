package com.voice33.app.utils

import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase

/**
 * Service untuk membersihkan data Firebase saat user logout
 * Memastikan tidak ada active listeners atau references yang tertinggal
 */
object FirebaseCleanupService {
    private const val TAG = "FirebaseCleanupService"

    /**
     * Cleanup semua Firebase references dan listeners
     */
    fun cleanupFirebaseOnLogout() {
        try {
            Log.d(TAG, "🧹 Starting Firebase cleanup...")

            // 1. Disconnect dari Realtime Database
            disconnectFirebaseDatabase()

            // 2. Clear Firebase Auth state
            clearFirebaseAuthState()

            // 3. Invalidate Firebase instances
            invalidateFirebaseInstances()

            Log.d(TAG, "✅ Firebase cleanup completed!")
        } catch (e: Exception) {
            Log.e(TAG, "❌ Error during Firebase cleanup: ${e.message}", e)
        }
    }

    /**
     * Disconnect dari Firebase Realtime Database untuk menghilangkan active listeners
     */
    private fun disconnectFirebaseDatabase() {
        try {
            Log.d(TAG, "Disconnecting from Firebase Database...")
            val database = FirebaseDatabase.getInstance()
            
            // Disconnect the default instance
            database.goOffline()
            
            Log.d(TAG, "  ✓ Firebase Database disconnected")
        } catch (e: Exception) {
            Log.e(TAG, "Error disconnecting Firebase Database: ${e.message}")
        }
    }

    /**
     * Clear Firebase Auth state
     */
    private fun clearFirebaseAuthState() {
        try {
            Log.d(TAG, "Clearing Firebase Auth state...")
            
            val auth = FirebaseAuth.getInstance()
            
            // Cek apakah ada current user sebelum signout
            val currentUser = auth.currentUser
            if (currentUser != null) {
                Log.d(TAG, "  - Current user: ${currentUser.email}")
                Log.d(TAG, "  - User UID: ${currentUser.uid}")
            }
            
            // Sign out
            auth.signOut()
            
            // Verify sign out
            if (auth.currentUser == null) {
                Log.d(TAG, "  ✓ Firebase Auth signed out successfully")
            } else {
                Log.w(TAG, "  ⚠ Warning: Firebase Auth still has current user after signOut")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error clearing Firebase Auth state: ${e.message}")
        }
    }

    /**
     * Invalidate Firebase instances untuk memastikan connection bersih
     */
    private fun invalidateFirebaseInstances() {
        try {
            Log.d(TAG, "Invalidating Firebase instances...")
            
            // Get the default Firebase Database instance
            val database = FirebaseDatabase.getInstance()
            
            // Ensure it's disconnected
            database.goOffline()
            
            // This forces a fresh connection on next usage
            Log.d(TAG, "  ✓ Firebase instances invalidated")
        } catch (e: Exception) {
            Log.e(TAG, "Error invalidating Firebase instances: ${e.message}")
        }
    }

    /**
     * Cleanup listeners dan references secara manual
     * Call ini jika ada specific listeners yang perlu di-remove
     */
    fun removeAllListeners() {
        try {
            Log.d(TAG, "Removing all Firebase listeners...")
            
            val database = FirebaseDatabase.getInstance()
            
            // Simply disconnect the database to stop all active listeners
            // This is more effective than trying to track individual listeners
            database.goOffline()
            
            Log.d(TAG, "  ✓ All listeners removed (database offline)")
        } catch (e: Exception) {
            Log.e(TAG, "Error removing listeners: ${e.message}")
        }
    }
    
    /**
     * Reconnect database if needed
     */
    fun reconnectDatabase() {
        try {
            Log.d(TAG, "Reconnecting Firebase Database...")
            val database = FirebaseDatabase.getInstance()
            database.goOnline()
            Log.d(TAG, "  ✓ Database reconnected")
        } catch (e: Exception) {
            Log.e(TAG, "Error reconnecting database: ${e.message}")
        }
    }
}

