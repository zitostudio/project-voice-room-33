package com.voice33.app.utils

import android.content.Context
import android.util.Log
import java.io.File

/**
 * Utility untuk membersihkan semua cache dan data lokal ketika user logout
 * Memastikan tidak ada sisa data user sebelumnya
 */
object CacheManager {
    private const val TAG = "CacheManager"

    /**
     * Membersihkan semua cache saat user logout
     * - SharedPreferences
     * - Cache directory
     * - Files directory
     * - External cache
     */
    fun clearAllCacheOnLogout(context: Context) {
        try {
            Log.d(TAG, "🧹 Starting complete cache clear...")

            // 1. Bersihkan SharedPreferences
            clearSharedPreferences(context)

            // 2. Bersihkan cache directory
            clearCacheDirectory(context)

            // 3. Bersihkan files directory
            clearFilesDirectory(context)

            // 4. Bersihkan external cache
            clearExternalCache(context)

            // 5. Bersihkan app-specific data
            clearAppSpecificData(context)

            Log.d(TAG, "✅ All cache cleared successfully!")
        } catch (e: Exception) {
            Log.e(TAG, "❌ Error clearing cache: ${e.message}", e)
        }
    }

    /**
     * Membersihkan semua SharedPreferences
     */
    private fun clearSharedPreferences(context: Context) {
        try {
            Log.d(TAG, "Clearing SharedPreferences...")

            // Get all SharedPreferences files
            val sharedPrefDir = File(context.filesDir.parent, "shared_prefs")
            if (sharedPrefDir.exists()) {
                val files = sharedPrefDir.listFiles()
                files?.forEach { file ->
                    if (file.name.endsWith(".xml")) {
                        val prefName = file.name.replace(".xml", "")
                        val prefs = context.getSharedPreferences(prefName, Context.MODE_PRIVATE)
                        prefs.edit().clear().apply()
                        Log.d(TAG, "  ✓ Cleared SharedPreferences: $prefName")
                    }
                }
            }

            // Clear default SharedPreferences
            val defaultPrefs = context.getSharedPreferences(
                context.packageName + "_preferences",
                Context.MODE_PRIVATE
            )
            defaultPrefs.edit().clear().apply()
            Log.d(TAG, "  ✓ Cleared default SharedPreferences")
        } catch (e: Exception) {
            Log.e(TAG, "Error clearing SharedPreferences: ${e.message}")
        }
    }

    /**
     * Membersihkan cache directory
     */
    private fun clearCacheDirectory(context: Context) {
        try {
            Log.d(TAG, "Clearing cache directory...")
            val cacheDir = context.cacheDir
            deleteDir(cacheDir)
            Log.d(TAG, "  ✓ Cache directory cleared")
        } catch (e: Exception) {
            Log.e(TAG, "Error clearing cache directory: ${e.message}")
        }
    }

    /**
     * Membersihkan files directory
     */
    private fun clearFilesDirectory(context: Context) {
        try {
            Log.d(TAG, "Clearing files directory...")
            val filesDir = context.filesDir
            deleteDir(filesDir)
            Log.d(TAG, "  ✓ Files directory cleared")
        } catch (e: Exception) {
            Log.e(TAG, "Error clearing files directory: ${e.message}")
        }
    }

    /**
     * Membersihkan external cache
     */
    private fun clearExternalCache(context: Context) {
        try {
            Log.d(TAG, "Clearing external cache...")
            val externalCacheDir = context.externalCacheDir
            if (externalCacheDir != null && externalCacheDir.exists()) {
                deleteDir(externalCacheDir)
                Log.d(TAG, "  ✓ External cache cleared")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error clearing external cache: ${e.message}")
        }
    }

    /**
     * Membersihkan data spesifik aplikasi
     */
    private fun clearAppSpecificData(context: Context) {
        try {
            Log.d(TAG, "Clearing app-specific data...")

            // Clear backup files
            val backupDir = File(context.filesDir.parent, "backup")
            if (backupDir.exists()) {
                deleteDir(backupDir)
                Log.d(TAG, "  ✓ Backup directory cleared")
            }

            // Clear temp files
            val tempDir = File(context.cacheDir.parent, "temp")
            if (tempDir.exists()) {
                deleteDir(tempDir)
                Log.d(TAG, "  ✓ Temp directory cleared")
            }

            Log.d(TAG, "  ✓ App-specific data cleared")
        } catch (e: Exception) {
            Log.e(TAG, "Error clearing app-specific data: ${e.message}")
        }
    }

    /**
     * Utility function untuk menghapus direktori dan semua isinya
     */
    private fun deleteDir(dir: File?): Boolean {
        return if (dir != null && dir.isDirectory) {
            val children = dir.listFiles()
            if (children != null) {
                for (child in children) {
                    deleteDir(child)
                }
            }
            dir.delete()
        } else if (dir != null && dir.isFile) {
            dir.delete()
        } else {
            false
        }
    }

    /**
     * Clear SharedPreferences dengan nama spesifik
     */
    fun clearSpecificPreference(context: Context, prefName: String) {
        try {
            val prefs = context.getSharedPreferences(prefName, Context.MODE_PRIVATE)
            prefs.edit().clear().apply()
            Log.d(TAG, "✓ Cleared SharedPreferences: $prefName")
        } catch (e: Exception) {
            Log.e(TAG, "Error clearing specific preference: ${e.message}")
        }
    }
}

