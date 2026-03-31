package com.voice33.app.utils

import android.content.Context
import android.util.Log
import io.agora.rtc2.ChannelMediaOptions
import io.agora.rtc2.Constants
import io.agora.rtc2.IRtcEngineEventHandler
import io.agora.rtc2.RtcEngine
import io.agora.rtc2.RtcEngineConfig

class AgoraManager(
    context: Context?,
    private val appId: String,
    private val eventHandler: IRtcEngineEventHandler
) {
    var rtcEngine: RtcEngine? = null
        private set

    private var pendingIsSpeaker: Boolean = false
    private var currentChannelName: String? = null
    private var isBackgroundMode: Boolean = false

    // Stores the most recent join parameters for auto-reconnect
    private data class JoinParams(
        val token: String?,
        val channelName: String,
        val uid: Int,
        val isSpeaker: Boolean
    )
    private var lastJoinParams: JoinParams? = null

    // Simpan reference context aplikasi agar tidak bergantung lifecycle Activity.
    private val appContext: Context? = context?.applicationContext

    private fun ensureEngineReady(forceRecreate: Boolean): Boolean {
        if (!forceRecreate && rtcEngine != null) return true

        val normalizedAppId = appId.trim().trim('"')
        if (!isValidAppId(normalizedAppId)) {
            Log.e(
                TAG,
                "❌ Agora App ID invalid. length=${normalizedAppId.length}, source should be BuildConfig.AGORA_APP_ID"
            )
            rtcEngine = null
            return false
        }

        if (forceRecreate) {
            safelyDestroyEngine()
        }

        if (rtcEngine == null) {
            val created = createEngine(normalizedAppId)
            if (created == null) {
                rtcEngine = null
                return false
            }
            rtcEngine = created
            configureEngine(created)
        }
        return true
    }

    private fun createEngine(normalizedAppId: String): RtcEngine? {
        val safeContext = appContext
        if (safeContext == null) {
            Log.e(TAG, "❌ Cannot create Agora engine: application context is null")
            return null
        }

        return try {
            val config = RtcEngineConfig().apply {
                mContext = safeContext
                mAppId = normalizedAppId
                mEventHandler = eventHandler
                // AREA_CODE_AS = 0x00000008 – Asia (exclude Mainland China)
                // Koneksi Agora diarahkan ke server Asia untuk latensi lebih rendah.
                mAreaCode = 0x00000008
            }
            RtcEngine.create(config)
        } catch (e: IllegalArgumentException) {
            val message = e.message.orEmpty()
            if (message.contains("error=101")) {
                Log.e(
                    TAG,
                    "❌ Agora init failed (ERR_INVALID_APP_ID). Pastikan App ID dari Agora Console (bukan App Certificate)."
                )
            }
            Log.e(TAG, "❌ Error creating Agora engine: ${e.message}", e)
            null
        } catch (e: Throwable) {
            Log.e(TAG, "❌ Error creating Agora engine: ${e.message}", e)
            null
        }
    }

    private fun configureEngine(engine: RtcEngine) {
        engine.setChannelProfile(Constants.CHANNEL_PROFILE_LIVE_BROADCASTING)
        engine.enableAudio()
        engine.setAudioProfile(
            Constants.AUDIO_PROFILE_SPEECH_STANDARD,
            Constants.AUDIO_SCENARIO_CHATROOM
        )
        engine.setDefaultAudioRoutetoSpeakerphone(true)
        engine.setEnableSpeakerphone(true)
        engine.enableAudioVolumeIndication(200, 3, true)
        engine.adjustRecordingSignalVolume(100)
        engine.adjustPlaybackSignalVolume(400)
    }

    /**
     * Background mode menurunkan frekuensi callback indikator volume
     * agar CPU/network wakeups lebih hemat saat aplikasi tidak di foreground.
     */
    fun setBackgroundMode(enabled: Boolean) {
        if (isBackgroundMode == enabled) return
        isBackgroundMode = enabled
        try {
            val intervalMs = if (enabled) 700 else 200
            rtcEngine?.enableAudioVolumeIndication(intervalMs, 3, true)
        } catch (e: Throwable) {
            Log.e(TAG, "❌ Error setBackgroundMode: ${e.message}", e)
        }
    }

    fun joinChannel(
        token: String?,
        channelName: String,
        uid: Int,
        isSpeaker: Boolean
    ): Int {
        if (channelName.isBlank()) {
            Log.e(TAG, "❌ joinChannel dibatalkan: channelName kosong")
            return -2
        }

        if (!ensureEngineReady(forceRecreate = false) && !ensureEngineReady(forceRecreate = true)) {
            Log.e(TAG, "❌ joinChannel dibatalkan: engine belum siap")
            return -7
        }

        val engine = rtcEngine ?: return -7

        return try {
            // Jika channel berubah, keluar dulu agar join berikutnya bersih.
            val activeChannel = currentChannelName
            if (!activeChannel.isNullOrBlank() && activeChannel != channelName) {
                engine.leaveChannel()
                currentChannelName = null
            }

            pendingIsSpeaker = isSpeaker
            val joinUid = if (uid <= 0) 1 else uid
            val options = ChannelMediaOptions().apply {
                channelProfile = Constants.CHANNEL_PROFILE_LIVE_BROADCASTING
                clientRoleType = if (isSpeaker) {
                    Constants.CLIENT_ROLE_BROADCASTER
                } else {
                    Constants.CLIENT_ROLE_AUDIENCE
                }
                publishMicrophoneTrack = isSpeaker
                autoSubscribeAudio = true
                autoSubscribeVideo = false
                enableAudioRecordingOrPlayout = true
            }

            val code = engine.joinChannel(token, channelName, joinUid, options)
            if (code == 0) {
                currentChannelName = channelName
                lastJoinParams = JoinParams(token, channelName, uid, isSpeaker)
            } else {
                Log.e(TAG, "❌ joinChannel failed code=$code")
            }
            code
        } catch (e: Throwable) {
            Log.e(TAG, "❌ Error joinChannel: ${e.message}", e)
            -1
        }
    }

    /**
     * Reconnects to the last joined channel using the stored [JoinParams].
     * Returns the join result code (0 = success), or -99 if no previous join params exist.
     */
    fun reconnect(): Int {
        val params = lastJoinParams
        if (params == null) {
            Log.w(TAG, "⚠️ reconnect: no lastJoinParams – cannot reconnect")
            return -99
        }
        Log.d(TAG, "🔄 reconnect to channel=${params.channelName} uid=${params.uid}")
        return joinChannel(params.token, params.channelName, params.uid, params.isSpeaker)
    }

    /** Returns true if there are stored join params available for reconnect. */
    fun hasLastJoinParams(): Boolean = lastJoinParams != null

    fun onChannelJoined() {
        try {
            rtcEngine?.setEnableSpeakerphone(true)
            rtcEngine?.muteAllRemoteAudioStreams(false)
            // Broadcaster starts muted by default until user taps mic.
            if (pendingIsSpeaker) {
                rtcEngine?.muteLocalAudioStream(true)
            }
        } catch (e: Throwable) {
            Log.e(TAG, "❌ Error onChannelJoined: ${e.message}", e)
        }
    }

    fun muteMic(mute: Boolean) {
        try {
            rtcEngine?.muteLocalAudioStream(mute)
            if (!mute) rtcEngine?.setEnableSpeakerphone(true)
        } catch (e: Throwable) {
            Log.e(TAG, "❌ Error muteMic: ${e.message}", e)
        }
    }

    fun switchToSpeaker() {
        updateRole(isSpeaker = true)
    }

    fun switchToAudience() {
        updateRole(isSpeaker = false)
    }

    private fun updateRole(isSpeaker: Boolean) {
        try {
            pendingIsSpeaker = isSpeaker
            val options = ChannelMediaOptions().apply {
                clientRoleType = if (isSpeaker) {
                    Constants.CLIENT_ROLE_BROADCASTER
                } else {
                    Constants.CLIENT_ROLE_AUDIENCE
                }
                publishMicrophoneTrack = isSpeaker
                autoSubscribeAudio = true
                enableAudioRecordingOrPlayout = true
            }
            rtcEngine?.updateChannelMediaOptions(options)
            rtcEngine?.muteAllRemoteAudioStreams(false)
            rtcEngine?.setEnableSpeakerphone(true)
        } catch (e: Throwable) {
            Log.e(TAG, "❌ Error updateRole: ${e.message}", e)
        }
    }

    fun leaveChannel() {
        try {
            rtcEngine?.leaveChannel()
            currentChannelName = null
        } catch (e: Throwable) {
            Log.e(TAG, "❌ Error leaveChannel: ${e.message}", e)
        }
    }

    fun destroy() {
        safelyDestroyEngine()
    }

    private fun safelyDestroyEngine() {
        try {
            rtcEngine?.leaveChannel()
        } catch (_: Throwable) {
        }
        try {
            RtcEngine.destroy()
        } catch (_: Throwable) {
        }
        rtcEngine = null
        currentChannelName = null
        lastJoinParams = null
    }

    private fun isValidAppId(value: String): Boolean {
        if (value.isBlank()) return false
        if (value.equals("YOUR_AGORA_APP_ID", ignoreCase = true)) return false
        return value.length == 32 && value.matches(Regex("^[0-9a-fA-F]{32}$"))
    }

    private companion object {
        const val TAG = "AGORA_DEBUG"
    }
}
