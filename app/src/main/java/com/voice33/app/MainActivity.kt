package com.voice33.app

import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.activity.compose.LocalActivity
import androidx.compose.ui.platform.LocalLifecycleOwner
import com.voice33.app.ui.home.HomeScreen
import com.voice33.app.ui.login.LoginScreen
import com.voice33.app.ui.room.RoomScreen
import com.voice33.app.service.RoomForegroundService
import com.voice33.app.ui.theme.VoiceRoom33Theme
import android.util.Log
import androidx.compose.material3.Text
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.viewmodel.compose.viewModel
import com.voice33.app.ui.room.RoomViewModel
import com.voice33.app.utils.AgoraManager
import io.agora.rtc2.IRtcEngineEventHandler

sealed class Screen {
    object Login : Screen()
    object Home : Screen()
    data class Room(val roomId: String) : Screen()
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Pastikan tidak ada contrast enforcement agar nav bar tetap transparan.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }

        setContent {
            VoiceRoom33Theme {
                val appId = BuildConfig.AGORA_APP_ID.trim().trim('"')
                val looksLikeHex32 = appId.length == 32 && appId.matches(Regex("^[0-9a-fA-F]{32}$"))
                if (!looksLikeHex32) {
                    Log.e(
                        "AGORA_DEBUG",
                        "❌ AGORA_APP_ID format tidak valid. Isi AGORA_APP_ID di local.properties atau gradle.properties dengan App ID 32-char dari Agora Console."
                    )
                }
                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    contentWindowInsets = WindowInsets(0, 0, 0, 0)
                ) { innerPadding ->
                    Box(modifier = Modifier.padding(innerPadding)) {

                        var currentScreen by remember { mutableStateOf<Screen>(Screen.Login) }
                        var minimizedRoomId by remember { mutableStateOf<String?>(null) }
                        val activity = LocalActivity.current
                        val roomViewModel: RoomViewModel = viewModel()
                        val hasAgoraJoined by roomViewModel.hasAgoraJoined.collectAsState()
                        val currentRoom by roomViewModel.room.collectAsState()
                        val lifecycleOwner = LocalLifecycleOwner.current
                        var isAppInForeground by remember { mutableStateOf(true) }

                        val agoraManager = remember {
                            // Forward reference agar onChannelJoined() bisa dipanggil dari callback.
                            var self: AgoraManager? = null
                            val eventHandler = object : IRtcEngineEventHandler() {
                                override fun onJoinChannelSuccess(channel: String?, uid: Int, elapsed: Int) {
                                    self?.onChannelJoined()       // setup audio state langsung
                                    roomViewModel.onAgoraJoined() // trigger LaunchedEffect di RoomScreen
                                }

                                override fun onConnectionStateChanged(state: Int, reason: Int) {
                                    when (state) {
                                        io.agora.rtc2.Constants.CONNECTION_STATE_CONNECTED -> {
                                            // Fallback jika onJoinChannelSuccess tidak terpanggil di device tertentu.
                                            self?.onChannelJoined()
                                            roomViewModel.onAgoraJoined()
                                            roomViewModel.onAgoraReconnected()
                                        }
                                        io.agora.rtc2.Constants.CONNECTION_STATE_RECONNECTING -> {
                                            // Agora sedang mencoba reconnect secara otomatis
                                            roomViewModel.onAgoraReconnecting()
                                            Log.d("AGORA_DEBUG", "🔄 Agora reconnecting... reason=$reason")
                                        }
                                        io.agora.rtc2.Constants.CONNECTION_STATE_FAILED -> {
                                            // Agora gagal reconnect otomatis – biarkan RoomScreen menangani rejoin manual
                                            Log.w("AGORA_DEBUG", "⚠️ Agora connection FAILED reason=$reason")
                                            roomViewModel.onAgoraJoinFailed("Koneksi terputus, mencoba sambung ulang...")
                                        }
                                        io.agora.rtc2.Constants.CONNECTION_STATE_DISCONNECTED -> {
                                            Log.d("AGORA_DEBUG", "ℹ️ Agora disconnected reason=$reason")
                                        }
                                        else -> Unit
                                    }
                                }

                                override fun onLeaveChannel(stats: RtcStats?) {
                                    roomViewModel.onAgoraLeft()
                                }
                                override fun onUserOffline(uid: Int, reason: Int) {
                                    roomViewModel.removeSpeakingAgoraUid(uid)
                                }
                                override fun onUserMuteAudio(uid: Int, muted: Boolean) {
                                    roomViewModel.updateParticipantMuteByAgoraUid(uid, muted)
                                }
                                override fun onRtcStats(stats: RtcStats?) {
                                    val delay = stats?.lastmileDelay ?: -1
                                    roomViewModel.updateAgoraPing(delay)
                                }

                                override fun onAudioVolumeIndication(
                                    speakers: Array<out AudioVolumeInfo>?,
                                    totalVolume: Int
                                ) {
                                    val speakingUids = speakers
                                        ?.filter { it.uid != 0 && it.volume > 5 }
                                        ?.map { it.uid }
                                        ?.toSet()
                                        ?: emptySet()
                                    roomViewModel.updateSpeakingAgoraUids(speakingUids)
                                }
                                override fun onError(err: Int) {
                                    Log.e("AGORA_DEBUG", "❌ Agora error: $err")
                                    roomViewModel.onAgoraJoinFailed("Terjadi kesalahan pada koneksi audio. Silakan coba lagi.")
                                }
                            }
                            AgoraManager(applicationContext, BuildConfig.AGORA_APP_ID, eventHandler)
                                .also { manager ->
                                    self = manager
                                }
                        }

                        DisposableEffect(agoraManager) {
                            onDispose {
                                agoraManager.destroy()
                            }
                        }

                        DisposableEffect(lifecycleOwner) {
                            val observer = LifecycleEventObserver { _, event ->
                                when (event) {
                                    Lifecycle.Event.ON_START -> isAppInForeground = true
                                    Lifecycle.Event.ON_STOP -> isAppInForeground = false
                                    else -> Unit
                                }
                            }
                            lifecycleOwner.lifecycle.addObserver(observer)
                            onDispose {
                                lifecycleOwner.lifecycle.removeObserver(observer)
                            }
                        }

                        LaunchedEffect(isAppInForeground, hasAgoraJoined, currentScreen, minimizedRoomId, currentRoom?.name) {
                            val activeRoomId = when (val screen = currentScreen) {
                                is Screen.Room -> screen.roomId
                                else -> minimizedRoomId
                            }
                            val hasActiveSession = hasAgoraJoined && !activeRoomId.isNullOrBlank()
                            val activeRoomName = currentRoom?.name?.trim().orEmpty().ifBlank { null }

                            if (!isAppInForeground && hasActiveSession) {
                                RoomForegroundService.start(applicationContext, activeRoomName)
                                agoraManager.setBackgroundMode(enabled = true)
                            } else {
                                RoomForegroundService.stop(applicationContext)
                                agoraManager.setBackgroundMode(enabled = false)
                            }
                        }

                        when (currentScreen) {
                            is Screen.Login -> LoginScreen(
                                onLoginSuccess = { currentScreen = Screen.Home }
                            )
                            is Screen.Home -> HomeScreen(
                                onRoomClick = { roomId ->
                                    val targetRoom = minimizedRoomId ?: roomId
                                    currentScreen = Screen.Room(targetRoom)
                                },
                                onLogout = {
                                    RoomForegroundService.stop(applicationContext)
                                    activity?.finishAffinity()
                                },
                                minimizedRoomId = minimizedRoomId,
                                onResumeRoom = { roomId ->
                                    currentScreen = Screen.Room(roomId)
                                    minimizedRoomId = null
                                }
                            )
                            is Screen.Room -> {
                                val roomId = (currentScreen as Screen.Room).roomId
                                RoomScreen(
                                    roomId = roomId,
                                    viewModel = roomViewModel,
                                    agoraManager = agoraManager,
                                    onLeave = {
                                        currentScreen = Screen.Home
                                        minimizedRoomId = null
                                    },
                                    onMinimize = {
                                        minimizedRoomId = roomId
                                        currentScreen = Screen.Home
                                    }
                                )
                            }
                        }

                    } // end Box
                } // end Scaffold
            } // end VoiceRoom33Theme
        } // end setContent
    } // end onCreate

    override fun onDestroy() {
        RoomForegroundService.stop(applicationContext)
        super.onDestroy()
    }
} // end MainActivity

@Composable
fun Greeting(name: String, modifier: Modifier = Modifier) {
    Text(text = "Hello $name!", modifier = modifier)
}

@Preview(showBackground = true)
@Composable
fun GreetingPreview() {
    VoiceRoom33Theme { Greeting("Android") }
}