package com.voice33.app.ui.room

import android.Manifest
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Headset
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.google.firebase.auth.FirebaseAuth
import com.voice33.app.data.model.Participant
import com.voice33.app.data.service.UserManagementService
import com.voice33.app.utils.AgoraManager
import com.voice33.app.utils.NetworkConnectivityObserver
import com.voice33.app.utils.NetworkStatus

private fun normalizeParticipantRole(role: String?): String {
    return UserManagementService.normalizeRoomRole(role)
}

@Composable
fun RoomScreen(
    roomId: String,
    viewModel: RoomViewModel,
    agoraManager: AgoraManager,
    onLeave: () -> Unit,
    onMinimize: () -> Unit
) {
    val isMuted by viewModel.isMuted.collectAsState()
    val participants by viewModel.participants.collectAsState()
    val speakingAgoraUids by viewModel.speakingAgoraUids.collectAsState()
    val room by viewModel.room.collectAsState()
    val hasAgoraJoined by viewModel.hasAgoraJoined.collectAsState()
    val agoraJoinError by viewModel.agoraJoinError.collectAsState()
    val isNetworkLost by viewModel.isNetworkLost.collectAsState()
    val isReconnecting by viewModel.isReconnecting.collectAsState()
    val agoraPingMs by viewModel.agoraPingMs.collectAsState()
    val screenWidthDp = LocalConfiguration.current.screenWidthDp
    val contentHorizontalPadding = when {
        screenWidthDp >= 840 -> 24.dp
        screenWidthDp >= 600 -> 20.dp
        else -> 16.dp
    }
    val contentBottomPadding = if (screenWidthDp >= 600) 168.dp else 148.dp
    val gradient = Brush.verticalGradient(
        colors = listOf(
            Color(0xFF0F0F1E),
            Color(0xFF1A1A2E),
            Color(0xFF16213E)
        )
    )

    val currentUser = FirebaseAuth.getInstance().currentUser
    val currentUserId = currentUser?.uid
    val currentParticipant = participants.find { it.uid == currentUser?.uid }
    // UI override agar tombol terasa langsung responsif sambil menunggu update Firebase.
    var localMuteOverride by remember(roomId, currentUserId) { mutableStateOf<Boolean?>(null) }
    val firebaseMutedState = currentParticipant?.isMuted ?: isMuted
    val effectiveIsMuted = localMuteOverride ?: firebaseMutedState
    // PENTING: pakai role participant yang sudah ternormalisasi agar alur admin/host/listener konsisten.
    val currentUserRole = normalizeParticipantRole(currentParticipant?.role)
    val canSpeak = currentUserRole in listOf(UserManagementService.ROOM_ROLE_HOST, UserManagementService.ROLE_ADMIN)
    val canModerateParticipants = currentUserRole == UserManagementService.ROLE_ADMIN
    val canChangeRoles = currentUserRole == "admin"
    val participantUiSpec = rememberParticipantUiSpec()
    var selectedParticipantForAction by remember(roomId) { mutableStateOf<Participant?>(null) }
    var hasAppearedInParticipants by remember(roomId, currentUserId) { mutableStateOf(false) }

    var hasPermission by remember { mutableStateOf(false) }
    var hasJoinedChannel by remember { mutableStateOf(false) }
    var hasJoinedParticipant by remember(roomId) { mutableStateOf(false) }
    var joinRetryNonce by remember(roomId) { mutableStateOf(0) }

    val context = LocalContext.current

    // ── Network connectivity observer ─────────────────────────────────────
    val networkObserver = remember { NetworkConnectivityObserver(context) }
    val networkStatus by networkObserver.observe().collectAsState(initial = NetworkStatus.Available)
    // Track whether the network was previously lost so we know when it "comes back".
    var networkWasLost by remember(roomId) { mutableStateOf(false) }


    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasPermission = granted
    }

    // Handle back button - minimize room instead of leaving
    BackHandler {
        onMinimize()
    }

    // ── Setup awal: minta permission + load data Firebase ──────────────────
    LaunchedEffect(Unit) {
        launcher.launch(Manifest.permission.RECORD_AUDIO)
        viewModel.loadRoomData(roomId)
        viewModel.loadParticipants(roomId)
    }

    // ── Auto-reconnect saat koneksi internet pulih ─────────────────────────
    LaunchedEffect(networkStatus) {
        when (networkStatus) {
            NetworkStatus.Unavailable -> {
                networkWasLost = true
                viewModel.onNetworkLost()
                Log.w("ROOM_SCREEN", "⚠️ Network lost – menunggu koneksi pulih...")
            }
            NetworkStatus.Available -> {
                if (networkWasLost) {
                    Log.d("ROOM_SCREEN", "✅ Network restored – memulai auto-reconnect...")
                    networkWasLost = false
                    // Jika sedang di room, lakukan reconnect
                    if (hasJoinedParticipant || hasJoinedChannel) {
                        // Putuskan koneksi Agora yang lama agar bisa rejoin bersih
                        agoraManager.leaveChannel()
                        viewModel.onAgoraLeft()
                        hasJoinedChannel = false
                        hasJoinedParticipant = false
                        viewModel.onNetworkRestored()
                        // Increment nonce untuk trigger LaunchedEffect join kembali
                        joinRetryNonce++
                    } else {
                        viewModel.onNetworkRestored()
                    }
                }
            }
        }
    }

    // Saat Agora CONNECTION_STATE_FAILED → coba reconnect manual menggunakan lastJoinParams
    // Guard: isReconnecting harus true agar tidak trigger saat user sengaja keluar room.
    LaunchedEffect(hasAgoraJoined, isReconnecting) {
        if (!hasAgoraJoined && isReconnecting && !hasJoinedChannel && hasJoinedParticipant && agoraManager.hasLastJoinParams()) {
            // Reconnect otomatis menggunakan parameter join terakhir (tanpa harus rejoin Firebase lagi)
            val code = agoraManager.reconnect()
            if (code == 0) {
                hasJoinedChannel = true
                Log.d("ROOM_SCREEN", "🔄 Agora reconnect triggered (code=0)")
            } else {
                Log.w("ROOM_SCREEN", "⚠️ Agora reconnect failed code=$code – akan coba full rejoin")
                hasJoinedParticipant = false
                joinRetryNonce++
            }
        }
    }

    // ── Join Firebase + Agora saat room data tersedia ──────────────────────
    // Role participant disinkronkan dari role permanen user + assignment room.
    LaunchedEffect(room, joinRetryNonce) {
        val roomData = room ?: return@LaunchedEffect
        val user = currentUser ?: return@LaunchedEffect
        val userName = user.displayName ?: user.email ?: "Anonymous"

        if (!hasJoinedParticipant) {
            hasJoinedParticipant = true
            viewModel.joinRoomWithSyncedRole(
                roomId = roomId,
                hostId = roomData.hostId,
                userId = user.uid,
                name = userName
            ) { joinSuccess, resolvedRole ->
                if (!joinSuccess) {
                    hasJoinedParticipant = false
                    viewModel.onAgoraJoinFailed("Gagal sinkron participant ke room")
                    return@joinRoomWithSyncedRole
                }

                val isSpeaker = resolvedRole in listOf(UserManagementService.ROOM_ROLE_HOST, UserManagementService.ROLE_ADMIN)
                if (!hasJoinedChannel && !hasAgoraJoined) {
                    val joinCode = agoraManager.joinChannel(
                        token = null,
                        channelName = roomData.channelName,
                        uid = user.uid.hashCode().and(0x7FFFFFFF),
                        isSpeaker = isSpeaker
                    )
                    if (joinCode == 0) {
                        hasJoinedChannel = true
                        viewModel.clearAgoraJoinError()
                    } else {
                        hasJoinedChannel = false
                        viewModel.onAgoraJoinFailed("Join channel gagal (code=$joinCode)")
                    }
                }
            }
        }
    }

    // Jika join gagal/disconnect, buka guard agar bisa retry.
    LaunchedEffect(hasAgoraJoined) {
        if (!hasAgoraJoined) {
            hasJoinedChannel = false
        }
    }

    // Tampilkan pesan error Agora hanya ketika ada error baru.
    LaunchedEffect(agoraJoinError) {
        val msg = agoraJoinError ?: return@LaunchedEffect
        android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_SHORT).show()
        // Setelah ditampilkan sebagai toast, bersihkan error agar tidak berulang.
        viewModel.clearAgoraJoinError()
    }

    // Saat Firebase sudah mengirim nilai terbaru, hentikan override lokal.
    LaunchedEffect(firebaseMutedState) {
        if (localMuteOverride == firebaseMutedState) {
            localMuteOverride = null
        }
    }

    // Jika user saat ini pernah ada di participants lalu hilang, anggap di-kick/removed.
    LaunchedEffect(currentParticipant?.uid, participants.size, hasJoinedParticipant) {
        if (currentParticipant != null) {
            hasAppearedInParticipants = true
        }

        if (hasJoinedParticipant && hasAppearedInParticipants && currentUserId != null && currentParticipant == null) {
            agoraManager.leaveChannel()
            onLeave()
        }
    }

    // Listener hanya bisa mendengar: paksa muted=true dan hapus override lokal jika perlu.
    LaunchedEffect(currentUserRole, currentUserId, firebaseMutedState) {
        if (currentUserRole == "listener") {
            localMuteOverride = null
            if (currentUserId != null && !firebaseMutedState) {
                viewModel.setMuted(roomId, currentUserId, true)
            }
        }
    }

    // ── AUDIO STATE SYNC ──────────────────────────────────────────────────
    // PENTING: Gunakan currentParticipant?.role sebagai key, BUKAN currentUserRole.
    // currentUserRole default ke "listener" sebelum Firebase sync → race condition!
    // currentParticipant?.role = null jika Firebase belum load → efek tidak dijalankan.
    // Ini mencegah host/admin salah di-switch ke AUDIENCE karena data Firebase terlambat.
    val currentParticipantRole = currentParticipant?.role
    LaunchedEffect(hasAgoraJoined, currentParticipantRole, effectiveIsMuted) {
        if (!hasAgoraJoined) return@LaunchedEffect
        // Tunggu sampai data participant Firebase tersedia.
        // Jika null, effect ini akan re-fire saat currentParticipant?.role berubah dari null ke role yang sebenarnya.
        val role = currentParticipantRole ?: return@LaunchedEffect
        val isSpeaker = normalizeParticipantRole(role) in listOf(UserManagementService.ROOM_ROLE_HOST, UserManagementService.ROLE_ADMIN)

        agoraManager.rtcEngine?.setEnableSpeakerphone(true)
        agoraManager.rtcEngine?.muteAllRemoteAudioStreams(false)

        if (!isSpeaker) {
            agoraManager.switchToAudience()
        } else if (effectiveIsMuted) {
            agoraManager.switchToSpeaker()
            agoraManager.muteMic(true)
        } else {
            agoraManager.switchToSpeaker()
            agoraManager.muteMic(false)
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .background(gradient)
    ) {
        if (hasPermission) {
            Box(modifier = Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .padding(horizontal = contentHorizontalPadding)
                        .padding(bottom = contentBottomPadding),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // ── Network / Reconnect banner ─────────────────────
                    if (isNetworkLost || isReconnecting) {
                        NetworkStatusBanner(
                            isNetworkLost = isNetworkLost,
                            isReconnecting = isReconnecting,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp)
                        )
                    }

                    // Room Header
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 2.dp, bottom = 14.dp),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF242438).copy(alpha = 0.92f)),
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(1.dp, Color(0xFF3E3E5D).copy(alpha = 0.45f))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = room?.name ?: "Voice Room",
                                color = Color.White,
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = room?.description ?: "No description available",
                                color = Color(0xFFB8B8C7),
                                style = MaterialTheme.typography.bodySmall,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    color = Color(0xFFEAB308).copy(alpha = 0.2f),
                                    shape = RoundedCornerShape(20.dp)
                                ) {
                                    Text(
                                        text = "${participants.size} Online",
                                        color = Color(0xFFFDE047),
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                        textAlign = TextAlign.Center
                                    )
                                }

                                // ── Indikator sinyal Agora ──────────────────
                                AgoraSignalIndicator(pingMs = agoraPingMs)
                            }
                        }
                    }

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF1F1F32).copy(alpha = 0.82f)),
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, Color(0xFF363653).copy(alpha = 0.45f))
                    ) {
                        Column(modifier = Modifier.fillMaxSize()) {
                            Text(
                                text = "Participants",
                                color = Color.White,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 12.dp)
                            )
                            Spacer(modifier = Modifier.height(2.dp))

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                                contentAlignment = Alignment.TopStart
                            ) {
                                if (participants.isEmpty()) {
                                    Text(
                                        text = "Waiting for participants...",
                                        color = Color(0xFF9B9BAA),
                                        style = MaterialTheme.typography.bodyLarge,
                                        modifier = Modifier.align(Alignment.Center)
                                    )
                                } else {
                                    LazyRow(
                                        horizontalArrangement = Arrangement.spacedBy(participantUiSpec.itemSpacing),
                                        contentPadding = PaddingValues(
                                            horizontal = participantUiSpec.listHorizontalPadding,
                                            vertical = 10.dp
                                        )
                                    ) {
                                        items(items = participants, key = { it.uid }) { participant ->
                                            ParticipantItem(
                                                participant = if (participant.uid == currentUserId && localMuteOverride != null) {
                                                    participant.copy(isMuted = localMuteOverride!!)
                                                } else {
                                                    participant
                                                },
                                                currentUserRole = currentUserRole,
                                                uiSpec = participantUiSpec,
                                                isSpeaking = normalizeParticipantRole(participant.role) != UserManagementService.ROLE_LISTENER && participant.uid.hashCode() in speakingAgoraUids,
                                                onParticipantClick = {
                                                    val target = if (participant.uid == currentUserId) null
                                                    else if (!canModerateParticipants) null
                                                    else participant
                                                    selectedParticipantForAction = target
                                                },
                                                onRoleChange = { newRole ->
                                                    try {
                                                        viewModel.changeParticipantRole(
                                                            userId = participant.uid,
                                                            newRole = newRole,
                                                            roomId = roomId,
                                                            currentHostId = room?.hostId
                                                        )
                                                    } catch (e: Exception) {
                                                        Log.e("ROOM_SCREEN", "❌ Error changing role: ${e.message}", e)
                                                    }
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = contentHorizontalPadding)
                        .padding(top = 10.dp, bottom = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {

                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        color = Color(0xFF181829).copy(alpha = 0.97f),
                        border = BorderStroke(1.dp, Color(0xFF33334D).copy(alpha = 0.45f)),
                        tonalElevation = 0.dp,
                        shadowElevation = 10.dp
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = {
                                    currentUser?.let { viewModel.leaveRoom(roomId, it.uid) }
                                    agoraManager.leaveChannel()
                                    onLeave()
                                },
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = Color.Transparent,
                                    contentColor = Color(0xFFFF6B6B)
                                ),
                                border = BorderStroke(2.dp, Color(0xFFFF6B6B)),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(56.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                                    contentDescription = "Leave Room",
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    "Leave",
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }

                            Spacer(modifier = Modifier.width(16.dp))

                            if (canSpeak) {
                                FloatingActionButton(
                                    onClick = {
                                        currentUser?.let { user ->
                                            val nextMuted = !effectiveIsMuted
                                            localMuteOverride = nextMuted
                                            viewModel.setMuted(roomId, user.uid, nextMuted) { success ->
                                                if (!success) {
                                                    localMuteOverride = firebaseMutedState
                                                }
                                            }
                                        }
                                    },
                                    containerColor = if (effectiveIsMuted) Color(0xFFFF6B6B) else Color(0xFF4ECDC4),
                                    modifier = Modifier.size(72.dp)
                                ) {
                                    Icon(
                                        imageVector = if (effectiveIsMuted) Icons.Filled.MicOff else Icons.Filled.Mic,
                                        contentDescription = if (effectiveIsMuted) "Tap to unmute" else "Tap to mute",
                                        tint = Color.White,
                                        modifier = Modifier.size(32.dp)
                                    )
                                }
                            } else {
                                Surface(
                                    modifier = Modifier.size(72.dp),
                                    shape = CircleShape,
                                    color = Color(0xFF2A2A3E),
                                    tonalElevation = 0.dp
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Filled.Headset,
                                            contentDescription = "Listening only",
                                            tint = Color(0xFFB0B0B0),
                                            modifier = Modifier.size(30.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF2A2A3E)),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Default.Mic,
                            contentDescription = "Microphone",
                            tint = Color(0xFF6366F1),
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            "Audio Permission Required",
                            color = Color.White,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            "Please grant microphone permission to join the voice room",
                            color = Color.Gray,
                            style = MaterialTheme.typography.bodyMedium,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }

    selectedParticipantForAction?.let { targetParticipant ->
        AlertDialog(
            onDismissRequest = { selectedParticipantForAction = null },
            title = {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Kelola Participant",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.align(Alignment.CenterStart)
                    )

                    AsyncImage(
                        model = targetParticipant.photoUrl,
                        contentDescription = "Participant avatar",
                        modifier = Modifier
                            .size(36.dp)
                            .align(Alignment.TopEnd)
                            .clip(CircleShape)
                            .background(Color(0xFF3A3A48)),
                        contentScale = ContentScale.Crop
                    )
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = targetParticipant.name,
                        color = Color.White,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Role saat ini: ${normalizeParticipantRole(targetParticipant.role)}",
                        color = Color(0xFFB0B0B0),
                        style = MaterialTheme.typography.bodySmall
                    )

                    // Tombol ubah role hanya muncul untuk admin
                    if (canChangeRoles) {
                        RoleActionButton(
                            label = "Jadikan Admin",
                            enabled = targetParticipant.role != "admin",
                            color = Color(0xFFFF6B6B),
                            onClick = {
                                viewModel.changeParticipantRole(
                                    userId = targetParticipant.uid,
                                    newRole = "admin",
                                    roomId = roomId,
                                    currentHostId = room?.hostId
                                )
                                selectedParticipantForAction = null
                            }
                        )

                        RoleActionButton(
                            label = "Jadikan Host",
                            enabled = room?.hostId != targetParticipant.uid,
                            color = Color(0xFFFFD700),
                            onClick = {
                                viewModel.changeParticipantRole(
                                    userId = targetParticipant.uid,
                                    newRole = "host",
                                    roomId = roomId,
                                    currentHostId = room?.hostId
                                )
                                selectedParticipantForAction = null
                            }
                        )

                        RoleActionButton(
                            label = "Jadikan Listener",
                            enabled = normalizeParticipantRole(targetParticipant.role) != "listener",
                            color = Color(0xFF6366F1),
                            onClick = {
                                viewModel.changeParticipantRole(
                                    userId = targetParticipant.uid,
                                    newRole = "listener",
                                    roomId = roomId,
                                    currentHostId = room?.hostId
                                )
                                selectedParticipantForAction = null
                            }
                        )
                    }

                    // Tombol kick hanya tersedia untuk admin
                    OutlinedButton(
                        onClick = {
                            viewModel.kickUser(roomId, targetParticipant.uid)
                            selectedParticipantForAction = null
                        },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFFF6B6B)),
                        border = BorderStroke(1.dp, Color(0xFFFF6B6B)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Kick Participant")
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedParticipantForAction = null }) {
                    Text("Tutup")
                }
            },
            containerColor = Color(0xFF1E1E2E)
        )
    }
}

private data class ParticipantUiSpec(
    val tilePadding: androidx.compose.ui.unit.Dp,
    val frameSize: androidx.compose.ui.unit.Dp,
    val avatarSize: androidx.compose.ui.unit.Dp,
    val ringSize: androidx.compose.ui.unit.Dp,
    val pulseSize: androidx.compose.ui.unit.Dp,
    val badgeSize: androidx.compose.ui.unit.Dp,
    val itemSpacing: androidx.compose.ui.unit.Dp,
    val listHorizontalPadding: androidx.compose.ui.unit.Dp
)

@Composable
private fun rememberParticipantUiSpec(): ParticipantUiSpec {
    val screenWidthDp = LocalConfiguration.current.screenWidthDp
    return when {
        screenWidthDp >= 840 -> ParticipantUiSpec(
            tilePadding = 10.dp,
            frameSize = 94.dp,
            avatarSize = 74.dp,
            ringSize = 86.dp,
            pulseSize = 68.dp,
            badgeSize = 26.dp,
            itemSpacing = 14.dp,
            listHorizontalPadding = 14.dp
        )

        screenWidthDp >= 600 -> ParticipantUiSpec(
            tilePadding = 9.dp,
            frameSize = 88.dp,
            avatarSize = 68.dp,
            ringSize = 80.dp,
            pulseSize = 64.dp,
            badgeSize = 24.dp,
            itemSpacing = 12.dp,
            listHorizontalPadding = 12.dp
        )

        else -> ParticipantUiSpec(
            tilePadding = 8.dp,
            frameSize = 82.dp,
            avatarSize = 64.dp,
            ringSize = 74.dp,
            pulseSize = 60.dp,
            badgeSize = 24.dp,
            itemSpacing = 10.dp,
            listHorizontalPadding = 10.dp
        )
    }
}

@Composable
private fun ParticipantItem(
    participant: Participant,
    currentUserRole: String,
    uiSpec: ParticipantUiSpec,
    isSpeaking: Boolean = false,
    onParticipantClick: () -> Unit = {},
    onRoleChange: (String) -> Unit
) {
    val displayRole = remember(participant.role) { normalizeParticipantRole(participant.role) }
    val canModifyRole = currentUserRole == "admin" // hanya admin bisa ubah role via badge
    val hasLiveMic = !participant.isMuted
    val pulseTransition = rememberInfiniteTransition(label = "micGlow")
    val pulseScaleOuter by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.3f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 750),
            repeatMode = RepeatMode.Reverse
        ),
        label = "micGlowScaleOuter"
    )
    val pulseScaleInner by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.16f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 750),
            repeatMode = RepeatMode.Reverse
        ),
        label = "micGlowScaleInner"
    )
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.9f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 750),
            repeatMode = RepeatMode.Reverse
        ),
        label = "micGlowAlpha"
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.padding(uiSpec.tilePadding)
    ) {
        Box(modifier = Modifier.size(uiSpec.frameSize)) {
            if (hasLiveMic) {
                // Solid ring: menandakan mic sedang unmute.
                Box(
                    modifier = Modifier
                        .size(uiSpec.ringSize)
                        .align(Alignment.Center)
                        .background(Color(0xFF22D3EE).copy(alpha = 0.18f), CircleShape)
                        .border(
                            width = 2.5.dp,
                            color = Color(0xFF22D3EE),
                            shape = CircleShape
                        )
                )
            }

            if (isSpeaking) {
                // Pulse ring: efek animasi saat benar-benar terdeteksi berbicara via Agora.
                Box(
                    modifier = Modifier
                        .size(uiSpec.pulseSize)
                        .align(Alignment.Center)
                        .graphicsLayer {
                            scaleX = pulseScaleOuter
                            scaleY = pulseScaleOuter
                            alpha = pulseAlpha
                        }
                        .background(Color(0xFF22D3EE).copy(alpha = 0.35f), CircleShape)
                        .border(
                            width = 3.5.dp,
                            color = Color(0xFF22D3EE),
                            shape = CircleShape
                        )
                )
                Box(
                    modifier = Modifier
                        .size(uiSpec.pulseSize)
                        .align(Alignment.Center)
                        .graphicsLayer {
                            scaleX = pulseScaleInner
                            scaleY = pulseScaleInner
                            alpha = pulseAlpha * 0.7f
                        }
                        .border(
                            width = 2.dp,
                            color = Color(0xFF67E8F9),
                            shape = CircleShape
                        )
                )
            }

            Box(
                modifier = Modifier
                    .size(uiSpec.avatarSize)
                    .clickable(onClick = onParticipantClick)
                    .clip(CircleShape)
                    .border(
                        width = if (hasLiveMic) 2.5.dp else 0.dp,
                        color = Color(0xFFB2FFF3),
                        shape = CircleShape
                    )
                    .padding(2.dp)
                    .align(Alignment.Center)
            ) {
                AsyncImage(
                    model = participant.photoUrl,
                    contentDescription = "Profile Picture",
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                        .background(Color.Gray),
                    contentScale = ContentScale.Crop
                )
            }
            // Role badge
            val badgeColor = when (displayRole) {
                "host" -> Color(0xFFFFD700) // Gold
                "admin" -> Color(0xFFFF6B6B) // Red
                else -> Color(0xFF6366F1) // Purple for listener
            }
            Box(
                modifier = Modifier
                    .size(uiSpec.badgeSize)
                    .align(Alignment.BottomEnd)
                    .offset(x = (-4).dp, y = 1.dp)
                    .clip(CircleShape)
                    .background(badgeColor)
                    .border(1.5.dp, Color(0xFF111111), CircleShape)
                    .then(
                        if (canModifyRole && displayRole != "host") {
                            Modifier.clickable {
                                try {
                                    val newRole = when (displayRole) {
                                        "listener" -> "admin"
                                        "admin" -> "listener"
                                        else -> "listener"
                                    }
                                    onRoleChange(newRole)
                                } catch (e: Exception) {
                                    Log.e("PARTICIPANT_ITEM", "❌ Error in role change: ${e.message}", e)
                                }
                            }
                        } else Modifier
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = displayRole.first().uppercase(),
                    color = Color.White,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.ExtraBold
                )
            }

        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            participant.name,
            color = Color.White,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = displayRole.replaceFirstChar { it.uppercase() },
            color = Color(0xFFA8A8BD),
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun RoleActionButton(
    label: String,
    enabled: Boolean,
    color: Color,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        colors = ButtonDefaults.buttonColors(
            containerColor = if (enabled) color.copy(alpha = 0.9f) else Color(0xFF3A3A48),
            contentColor = Color.White,
            disabledContainerColor = Color(0xFF3A3A48),
            disabledContentColor = Color(0xFF9B9B9B)
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(label)
    }
}

/**
 * Indikator kualitas sinyal Agora berdasarkan ping/latency (ms).
 *
 * Klasifikasi:
 *  • < 0 (belum ada data)  → 4 bar abu-abu (tidak diketahui)
 *  • 1–100 ms              → 4 bar hijau   (Excellent)
 *  • 101–200 ms            → 3 bar hijau-kuning (Good)
 *  • 201–400 ms            → 2 bar kuning  (Fair)
 *  • > 400 ms              → 1 bar merah   (Poor)
 */
@Composable
private fun AgoraSignalIndicator(pingMs: Int, modifier: Modifier = Modifier) {
    // Tentukan level (0–4) dan warna berdasarkan ping
    val (level, barColor, labelText) = when {
        pingMs <= 0     -> Triple(4, Color(0xFF6B7280), "—")
        pingMs <= 100   -> Triple(4, Color(0xFF22C55E), "${pingMs}ms")
        pingMs <= 200   -> Triple(3, Color(0xFF84CC16), "${pingMs}ms")
        pingMs <= 400   -> Triple(2, Color(0xFFF59E0B), "${pingMs}ms")
        else            -> Triple(1, Color(0xFFEF4444), "${pingMs}ms")
    }
    val unknownGray = Color(0xFF4B5563)

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = barColor.copy(alpha = 0.15f),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            // 4 batang sinyal dengan tinggi progresif
            val barHeights = listOf(5.dp, 8.dp, 11.dp, 14.dp)
            barHeights.forEachIndexed { index, height ->
                val barIndex = index + 1 // 1-based
                val isActive = barIndex <= level
                Box(
                    modifier = Modifier
                        .width(4.dp)
                        .height(height)
                        .clip(RoundedCornerShape(2.dp))
                        .background(if (isActive) barColor else unknownGray.copy(alpha = 0.4f))
                )
            }
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = labelText,
                color = barColor,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

/**
 * Banner yang tampil di bagian atas room saat koneksi internet terputus atau sedang reconnecting.
 * - Merah  → tidak ada koneksi internet
 * - Kuning → sedang menyambungkan kembali (reconnecting)
 */
@Composable
private fun NetworkStatusBanner(
    isNetworkLost: Boolean,
    isReconnecting: Boolean,
    modifier: Modifier = Modifier
) {
    val isOffline = isNetworkLost && !isReconnecting
    val backgroundColor = if (isOffline) Color(0xFFDC2626) else Color(0xFFD97706)

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = backgroundColor.copy(alpha = 0.93f)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isOffline) {
                Icon(
                    imageVector = Icons.Default.WifiOff,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Tidak ada koneksi internet",
                    color = Color.White,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold
                )
            } else {
                CircularProgressIndicator(
                    modifier = Modifier.size(15.dp),
                    color = Color.White,
                    strokeWidth = 2.dp
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Menyambungkan kembali...",
                    color = Color.White,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

