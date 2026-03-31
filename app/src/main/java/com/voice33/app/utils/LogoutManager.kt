package com.voice33.app.utils

import android.content.Context
import android.util.Log
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.firebase.auth.FirebaseAuth

/**
 * Simple logout manager - handles user logout and session cleanup
 */
object LogoutManager {
    private const val TAG = "LogoutManager"

    /**
     * Perform logout - clean and simple
     */
    fun logout(context: Context) {
        try {
            Log.d(TAG, "🔄 Starting logout...")

            // 1. Sign out from Firebase
            try {
                FirebaseAuth.getInstance().signOut()
                Log.d(TAG, "✓ Firebase signed out")
            } catch (e: Exception) {
                Log.e(TAG, "Error signing out from Firebase: ${e.message}")
            }

            // 2. Sign out from Google
            try {
                GoogleSignIn.getClient(
                    context,
                    GoogleSignInOptions.DEFAULT_SIGN_IN
                ).signOut()
                Log.d(TAG, "✓ Google signed out")
            } catch (e: Exception) {
                Log.e(TAG, "Error signing out from Google: ${e.message}")
            }

            // 3. Clear cache and preferences
            try {
                CacheManager.clearAllCacheOnLogout(context)
                Log.d(TAG, "✓ Cache cleared")
            } catch (e: Exception) {
                Log.e(TAG, "Error clearing cache: ${e.message}")
            }

            Log.d(TAG, "✅ Logout completed successfully!")
        } catch (e: Exception) {
            Log.e(TAG, "❌ Error during logout: ${e.message}", e)
        }
    }
}

