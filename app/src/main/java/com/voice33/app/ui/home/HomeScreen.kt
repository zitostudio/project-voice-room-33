package com.voice33.app.ui.home

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.viewmodel.compose.viewModel
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase
import com.voice33.app.data.model.Room
import com.voice33.app.ui.theme.*
import com.voice33.app.utils.LogoutManager
import android.util.Log
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch

@Composable
fun HomeScreen(
    onRoomClick: (String) -> Unit,
    onLogout: () -> Unit,
    minimizedRoomId: String? = null,
    onResumeRoom: (String) -> Unit = {}
) {
    val viewModel: HomeViewModel = viewModel()
    val rooms by viewModel.rooms.collectAsState()
    val roomParticipantCounts by viewModel.roomParticipantCounts.collectAsState()
    val isAdmin by viewModel.isAdmin.collectAsState()
    val currentUserEmail by viewModel.currentUserEmail.collectAsState()
    val currentUser = FirebaseAuth.getInstance().currentUser
    val currentUserId = currentUser?.uid
    val context = LocalContext.current
    val screenWidthDp = LocalConfiguration.current.screenWidthDp
    val isCompact = screenWidthDp < 360
    val isTablet = screenWidthDp >= 600
    val horizontalPadding = when {
        screenWidthDp >= 840 -> 24.dp
        isTablet -> 20.dp
        else -> 16.dp
    }
    // Target UX: tampil dua kartu sejajar horizontal, dengan fallback 1 kolom untuk layar sangat kecil.
    val roomsGridColumns = if (isCompact) 1 else 2
    val roomGridSpacing = when {
        isTablet -> 14.dp
        isCompact -> 8.dp
        else -> 10.dp
    }
    val roomCardHeight = when {
        isTablet -> 184.dp
        isCompact -> 164.dp
        else -> 170.dp
    }
    val coroutineScope = rememberCoroutineScope()

    // While a room is minimized, prevent leaving Home with system back.
    BackHandler(enabled = minimizedRoomId != null) {
        // Keep dialog visible; user must return to room first.
    }

    // Snackbar state
    val snackbarHostState = remember { SnackbarHostState() }

    // Dialog state
    var showCreateRoomDialog by remember { mutableStateOf(false) }
    var showEditRoomDialog by remember { mutableStateOf(false) }
    var showDeleteConfirmDialog by remember { mutableStateOf(false) }
    var roomName by remember { mutableStateOf("") }
    var roomDescription by remember { mutableStateOf("") }
    var roomPassword by remember { mutableStateOf("") }
    var editingRoom by remember { mutableStateOf<Room?>(null) }
    var deletingRoom by remember { mutableStateOf<Room?>(null) }
    var isLoading by remember { mutableStateOf(false) }

    // Join password gate state
    var showJoinPasswordDialog by remember { mutableStateOf(false) }
    var joinPasswordInput by remember { mutableStateOf("") }
    var joinPasswordError by remember { mutableStateOf<String?>(null) }
    var pendingJoinRoom by remember { mutableStateOf<Room?>(null) }

    // Global admin keeps room management rights even if in-room participant role changes.
    fun canManageRoom(room: Room): Boolean {
        val uid = currentUserId ?: return false
        val ownerId = if (room.creatorId.isNotBlank()) room.creatorId else room.hostId
        return isAdmin || ownerId == uid
    }

    // Function to create room
    fun createRoom() {
        if (!isAdmin) {
            coroutineScope.launch {
                snackbarHostState.showSnackbar("Akses ditolak: hanya admin yang bisa membuat room.")
            }
            return
        }

        if (roomName.isBlank()) return
        
        isLoading = true
        
        // Generate unique room ID
        val roomId = FirebaseAuth.getInstance().currentUser?.uid?.let { uid ->
            "${uid}_${System.currentTimeMillis()}"
        } ?: "room_${System.currentTimeMillis()}"
        
        // Generate Agora channel info
        val channelName = "room_$roomId"
        
        // Create room object
        val newRoom = Room(
            id = roomId,
            name = roomName.trim(),
            description = roomDescription.trim(),
            password = roomPassword.trim(),
            hostId = FirebaseAuth.getInstance().currentUser?.uid ?: "",
            creatorId = FirebaseAuth.getInstance().currentUser?.uid ?: "",
            channelName = channelName,
            channelToken = null
        )
        
        // Save to Firebase
        val db = FirebaseDatabase.getInstance().getReference("rooms")
        db.child(roomId).setValue(newRoom)
            .addOnSuccessListener {
                // Reset form and close dialog
                roomName = ""
                roomDescription = ""
                roomPassword = ""
                showCreateRoomDialog = false
                isLoading = false
            }
            .addOnFailureListener {
                // Handle error
                isLoading = false
                coroutineScope.launch {
                    snackbarHostState.showSnackbar("Error creating room. Please try again.")
                }
            }
    }

    // Function to edit room
    fun editRoom(room: Room) {
        if (!canManageRoom(room)) {
            coroutineScope.launch {
                snackbarHostState.showSnackbar("Akses ditolak: Anda tidak bisa edit room ini.")
            }
            return
        }

        editingRoom = room
        roomName = room.name
        roomDescription = room.description
        roomPassword = room.password
        showEditRoomDialog = true
    }

    // Function to update room
    fun updateRoom() {
        val targetRoom = editingRoom ?: return
        if (roomName.isBlank()) return
        if (!canManageRoom(targetRoom)) {
            coroutineScope.launch {
                snackbarHostState.showSnackbar("Akses ditolak: Anda tidak bisa update room ini.")
            }
            return
        }
        
        isLoading = true

        val roomId = targetRoom.id
        // Hindari overwrite seluruh node room agar participants/memberRoles tidak hilang.
        val roomUpdates = mapOf<String, Any>(
            "name" to roomName.trim(),
            "description" to roomDescription.trim(),
            "password" to roomPassword.trim()
        )

        // Update in Firebase (partial fields only)
        val db = FirebaseDatabase.getInstance().getReference("rooms")
        db.child(roomId).updateChildren(roomUpdates)
            .addOnSuccessListener {
                // Reset form and close dialog
                roomName = ""
                roomDescription = ""
                roomPassword = ""
                editingRoom = null
                showEditRoomDialog = false
                isLoading = false
            }
            .addOnFailureListener {
                // Handle error
                isLoading = false
                coroutineScope.launch {
                    snackbarHostState.showSnackbar("Error updating room. Please try again.")
                }
            }
    }

    // Function to delete room
    fun deleteRoom(room: Room) {
        if (!canManageRoom(room)) {
            coroutineScope.launch {
                snackbarHostState.showSnackbar("Akses ditolak: Anda tidak bisa hapus room ini.")
            }
            return
        }

        deletingRoom = room
        showDeleteConfirmDialog = true
    }

    // Function to confirm delete
    fun confirmDelete() {
        val roomToDelete = deletingRoom ?: return
        if (!canManageRoom(roomToDelete)) {
            coroutineScope.launch {
                snackbarHostState.showSnackbar("Akses ditolak: Anda tidak bisa hapus room ini.")
            }
            return
        }
        
        isLoading = true
        
        // Delete from Firebase
        val db = FirebaseDatabase.getInstance().getReference("rooms")
        db.child(roomToDelete.id).removeValue()
            .addOnSuccessListener {
                // Close dialog
                deletingRoom = null
                showDeleteConfirmDialog = false
                isLoading = false
            }
            .addOnFailureListener {
                // Handle error
                isLoading = false
                coroutineScope.launch {
                    snackbarHostState.showSnackbar("Error deleting room. Please try again.")
                }
            }
    }

    val gradient = Brush.verticalGradient(
        colors = listOf(
            Color(0xFF0F0F1E),
            Color(0xFF1A1A2E),
            Color(0xFF16213E)
        )
    )

    Surface(modifier = Modifier
        .fillMaxSize()
        .background(gradient)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(horizontal = horizontalPadding)
        ) {
            // Header
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 14.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF242438).copy(alpha = 0.92f)),
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, Color(0xFF3E3E5D).copy(alpha = 0.45f))
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Voice Room 33",
                                style = if (isCompact) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.headlineLarge,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Welcome back, ${currentUser?.displayName?.split(" ")?.firstOrNull() ?: "User"}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color(0xFFB8B8C7)
                            )
                            if (isAdmin) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Surface(
                                    color = Color(0xFF6366F1).copy(alpha = 0.22f),
                                    shape = RoundedCornerShape(18.dp)
                                ) {
                                    Text(
                                        text = "👑 Admin",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color(0xFFAEB2FF),
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }

                        IconButton(
                            onClick = {
                                LogoutManager.logout(context)
                                onLogout()
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .background(
                                    color = Color(0xFF2A2A3E),
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .border(
                                    width = 1.dp,
                                    color = Color(0xFF4A4A5E),
                                    shape = RoundedCornerShape(12.dp)
                                )
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Logout,
                                contentDescription = "Logout",
                                tint = Color(0xFFFF6B6B),
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }

                    if (isAdmin && currentUserEmail.isNotEmpty()) {
                        Text(
                            text = "Email: $currentUserEmail",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF8E93F7),
                            fontSize = 11.sp
                        )
                    }
                }
            }

            // Available Rooms Section
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Available Rooms",
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
                Surface(
                    color = Color(0xFF6366F1).copy(alpha = 0.18f),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(
                        text = "${rooms.size} rooms",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFFA5B4FC),
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            // Rooms List
            if (rooms.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Mic,
                            contentDescription = "No Rooms",
                            tint = Color(0xFF6366F1),
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            "No rooms available",
                            color = Color(0xFF8B8B8B),
                            style = MaterialTheme.typography.bodyLarge
                        )
                        Text(
                            "Create one to get started",
                            color = Color(0xFF5A5A5A),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(roomsGridColumns),
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(roomGridSpacing),
                    horizontalArrangement = Arrangement.spacedBy(roomGridSpacing),
                    contentPadding = PaddingValues(bottom = 8.dp)
                ) {
                    items(rooms) { room ->
                        val canManageThisRoom = canManageRoom(room)
                        RoomCard(
                            room = room,
                            cardHeight = roomCardHeight,
                            activeParticipantCount = roomParticipantCounts[room.id] ?: 0,
                            onClick = {
                                val uid = currentUser?.uid
                                val isHostOfRoom = uid != null && room.hostId == uid
                                val canBypassPassword = isAdmin || isHostOfRoom
                                val roomHasPassword = room.password.isNotBlank()

                                if (!roomHasPassword || canBypassPassword) {
                                    onRoomClick(room.id)
                                } else {
                                    // listener (dan role non-privileged lain) wajib isi password
                                    pendingJoinRoom = room
                                    joinPasswordInput = ""
                                    joinPasswordError = null
                                    showJoinPasswordDialog = true
                                }
                            },
                            canManageRoom = canManageThisRoom,
                            onEdit = { editRoom(it) },
                            onDelete = { deleteRoom(it) }
                        )
                    }
                }
            }

            // Create Room Button (Admin Only) - Moved to bottom
            if (isAdmin) {
                Button(
                    onClick = { showCreateRoomDialog = true },
                    modifier = Modifier
                        .navigationBarsPadding()
                        .fillMaxWidth()
                        .height(if (isTablet) 60.dp else 56.dp)
                        .padding(bottom = 0.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF6366F1)
                    ),
                    shape = RoundedCornerShape(12.dp),
                    elevation = ButtonDefaults.buttonElevation(
                        defaultElevation = 8.dp,
                        pressedElevation = 12.dp
                    )
                ) {
                    Row(
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = "Create Room",
                            tint = Color.White,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            "Create New Room",
                            color = Color.White,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }

    // Create Room Dialog
    if (showCreateRoomDialog) {
        AlertDialog(
            onDismissRequest = { showCreateRoomDialog = false },
            title = {
                Text(
                    text = "Create a New Room",
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Room Name
                    OutlinedTextField(
                        value = roomName,
                        onValueChange = { roomName = it },
                        label = {
                            Text(
                                text = "Room Name",
                                color = Color(0xFF6366F1),
                                style = MaterialTheme.typography.bodyMedium
                            )},
                        placeholder = {
                            Text(
                                text = "Enter room name",
                                color = Color(0xFF9B9B9B),
                                style = MaterialTheme.typography.bodyMedium
                            )},
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedLabelColor = Color(0xFF6366F1),
                            unfocusedLabelColor = Color(0xFF6366F1),
                            cursorColor = Color(0xFF6366F1)
                        ),
                        shape = RoundedCornerShape(12.dp)
                    )

                    // Room Description
                    OutlinedTextField(
                        value = roomDescription,
                        onValueChange = { roomDescription = it },
                        label = {
                            Text(
                                text = "Room Description",
                                color = Color(0xFF6366F1),
                                style = MaterialTheme.typography.bodyMedium
                            )},
                        placeholder = {
                            Text(
                                text = "Enter room description",
                                color = Color(0xFF9B9B9B),
                                style = MaterialTheme.typography.bodyMedium
                            )},
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedLabelColor = Color(0xFF6366F1),
                            unfocusedLabelColor = Color(0xFF6366F1),
                            cursorColor = Color(0xFF6366F1)
                        ),
                        shape = RoundedCornerShape(12.dp)
                    )

                    // Room Password (Optional)
                    OutlinedTextField(
                        value = roomPassword,
                        onValueChange = { roomPassword = it },
                        label = {
                            Text(
                                text = "Room Password (Optional)",
                                color = Color(0xFF6366F1),
                                style = MaterialTheme.typography.bodyMedium
                            )},
                        placeholder = {
                            Text(
                                text = "Enter room password",
                                color = Color(0xFF9B9B9B),
                                style = MaterialTheme.typography.bodyMedium
                            )},
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedLabelColor = Color(0xFF6366F1),
                            unfocusedLabelColor = Color(0xFF6366F1),
                            cursorColor = Color(0xFF6366F1)
                        ),
                        shape = RoundedCornerShape(12.dp)
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        createRoom()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF6366F1)
                    ),
                    shape = RoundedCornerShape(12.dp),
                    elevation = ButtonDefaults.buttonElevation(
                        defaultElevation = 8.dp,
                        pressedElevation = 12.dp
                    )
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            color = Color.White,
                            modifier = Modifier.size(24.dp)
                        )
                    } else {
                        Text(
                            "Create Room",
                            color = Color.White,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showCreateRoomDialog = false },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = Color(0xFF6366F1)
                    )
                ) {
                    Text(
                        text = "Cancel",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .wrapContentHeight()
                .background(Color(0xFF2A2A3E), RoundedCornerShape(12.dp))
                .border(
                    width = 1.dp,
                    color = Color(0xFF4A4A5E),
                    shape = RoundedCornerShape(12.dp)
                )
        )
    }

    // Edit Room Dialog
    if (showEditRoomDialog && editingRoom != null) {

        AlertDialog(
            onDismissRequest = { showEditRoomDialog = false },
            title = {
                Text(
                    text = "Edit Room",
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Room Name
                    OutlinedTextField(
                        value = roomName,
                        onValueChange = { roomName = it },
                        label = {
                            Text(
                                text = "Room Name",
                                color = Color(0xFF6366F1),
                                style = MaterialTheme.typography.bodyMedium
                            )},
                        placeholder = {
                            Text(
                                text = "Enter room name",
                                color = Color(0xFF9B9B9B),
                                style = MaterialTheme.typography.bodyMedium
                            )},
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedLabelColor = Color(0xFF6366F1),
                            unfocusedLabelColor = Color(0xFF6366F1),
                            cursorColor = Color(0xFF6366F1)
                        ),
                        shape = RoundedCornerShape(12.dp)
                    )

                    // Room Description
                    OutlinedTextField(
                        value = roomDescription,
                        onValueChange = { roomDescription = it },
                        label = {
                            Text(
                                text = "Room Description",
                                color = Color(0xFF6366F1),
                                style = MaterialTheme.typography.bodyMedium
                            )},
                        placeholder = {
                            Text(
                                text = "Enter room description",
                                color = Color(0xFF9B9B9B),
                                style = MaterialTheme.typography.bodyMedium
                            )},
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedLabelColor = Color(0xFF6366F1),
                            unfocusedLabelColor = Color(0xFF6366F1),
                            cursorColor = Color(0xFF6366F1)
                        ),
                        shape = RoundedCornerShape(12.dp)
                    )

                    // Room Password (Optional)
                    OutlinedTextField(
                        value = roomPassword,
                        onValueChange = { roomPassword = it },
                        label = {
                            Text(
                                text = "Room Password (Optional)",
                                color = Color(0xFF6366F1),
                                style = MaterialTheme.typography.bodyMedium
                            )},
                        placeholder = {
                            Text(
                                text = "Enter room password",
                                color = Color(0xFF9B9B9B),
                                style = MaterialTheme.typography.bodyMedium
                            )},
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedLabelColor = Color(0xFF6366F1),
                            unfocusedLabelColor = Color(0xFF6366F1),
                            cursorColor = Color(0xFF6366F1)
                        ),
                        shape = RoundedCornerShape(12.dp)
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        updateRoom()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF6366F1)
                    ),
                    shape = RoundedCornerShape(12.dp),
                    elevation = ButtonDefaults.buttonElevation(
                        defaultElevation = 8.dp,
                        pressedElevation = 12.dp
                    )
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            color = Color.White,
                            modifier = Modifier.size(24.dp)
                        )
                    } else {
                        Text(
                            "Update Room",
                            color = Color.White,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showEditRoomDialog = false },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = Color(0xFF6366F1)
                    )
                ) {
                    Text(
                        text = "Cancel",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .wrapContentHeight()
                .background(Color(0xFF2A2A3E), RoundedCornerShape(12.dp))
                .border(
                    width = 1.dp,
                    color = Color(0xFF4A4A5E),
                    shape = RoundedCornerShape(12.dp)
                )
        )
    }

    // Delete Confirmation Dialog
    if (showDeleteConfirmDialog && deletingRoom != null) {
        val roomToDelete = deletingRoom!!

        AlertDialog(
            onDismissRequest = { showDeleteConfirmDialog = false },
            title = {
                Text(
                    text = "Delete Room",
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            text = {
                Text(
                    text = "Are you sure you want to delete the room '${roomToDelete.name}'? This action cannot be undone.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFFB0B0B0)
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        confirmDelete()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFFF6B6B)
                    ),
                    shape = RoundedCornerShape(12.dp),
                    elevation = ButtonDefaults.buttonElevation(
                        defaultElevation = 8.dp,
                        pressedElevation = 12.dp
                    )
                ) {
                    Text(
                        "Delete Room",
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showDeleteConfirmDialog = false },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = Color(0xFF6366F1)
                    )
                ) {
                    Text(
                        text = "Cancel",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .wrapContentHeight()
                .background(Color(0xFF2A2A3E), RoundedCornerShape(12.dp))
                .border(
                    width = 1.dp,
                    color = Color(0xFF4A4A5E),
                    shape = RoundedCornerShape(12.dp)
                )
        )
    }

    // Minimized Room Dialog - Forces user back to room
    if (minimizedRoomId != null) {
        AlertDialog(
            onDismissRequest = { /* Cannot dismiss - user must choose */ },
            text = {
                Text(
                    text = "Kamu masih terhubung ke room, jadi kembali ke room untuk lanjut atau keluar lewat tombol Leave Room di sana.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFFD0D0D0)
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onResumeRoom(minimizedRoomId)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF6366F1)
                    ),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        "Kembali ke Room",
                        color = Color.White,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            },
            containerColor = Color(0xFF1E1E2E),
            shape = RoundedCornerShape(16.dp),
            tonalElevation = 0.dp,
            properties = DialogProperties(
                dismissOnBackPress = false,
                dismissOnClickOutside = false
            )
        )
    }

    // Dialog password saat join room (untuk non-admin/non-host)
    if (showJoinPasswordDialog && pendingJoinRoom != null) {
        val joinRoom = pendingJoinRoom!!

        AlertDialog(
            onDismissRequest = {
                showJoinPasswordDialog = false
                pendingJoinRoom = null
                joinPasswordInput = ""
                joinPasswordError = null
            },
            title = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = null,
                        tint = Color(0xFFFFD166),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Masukan Password",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = joinPasswordInput,
                        onValueChange = {
                            joinPasswordInput = it
                            joinPasswordError = null
                        },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        isError = joinPasswordError != null,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedLabelColor = Color(0xFF6366F1),
                            unfocusedLabelColor = Color(0xFF8B8B8B),
                            cursorColor = Color(0xFF6366F1)
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    joinPasswordError?.let {
                        Text(
                            text = it,
                            color = Color(0xFFFF7A7A),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            },
            confirmButton = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = {
                            showJoinPasswordDialog = false
                            pendingJoinRoom = null
                            joinPasswordInput = ""
                            joinPasswordError = null
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF2A2A3E),
                            contentColor = Color(0xFFA7ACB8)
                        ),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Cancel")
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            if (joinPasswordInput == joinRoom.password) {
                                val roomId = joinRoom.id
                                showJoinPasswordDialog = false
                                pendingJoinRoom = null
                                joinPasswordInput = ""
                                joinPasswordError = null
                                onRoomClick(roomId)
                            } else {
                                joinPasswordError = "Password salah"
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF6366F1)),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Masuk")
                    }
                }
            },
            dismissButton = {},
            containerColor = Color(0xFF1E1E2E),
            shape = RoundedCornerShape(16.dp),
            tonalElevation = 0.dp
        )
    }

    // Snackbar
    SnackbarHost(hostState = snackbarHostState)
}

@Composable
fun RoomCard(
    room: Room,
    cardHeight: Dp = 172.dp,
    activeParticipantCount: Int = 0,
    onClick: () -> Unit,
    canManageRoom: Boolean = false,
    onEdit: (Room) -> Unit = {},
    onDelete: (Room) -> Unit = {}
) {
    var showMenu by remember { mutableStateOf(false) }
    val isLockedRoom = room.password.isNotBlank()

    val cardGradient = Brush.linearGradient(
        colorStops = arrayOf(
            0.0f to Color(0xFF4C1D95),
            0.5f to Color(0xFF3730A3),
            1.0f to Color(0xFF1E1040)
        )
    )

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .height(cardHeight)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        border = androidx.compose.foundation.BorderStroke(
            width = 1.dp,
            color = Color(0xFF7C3AED).copy(alpha = 0.45f)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(cardGradient)
                .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top row: ikon + menu admin
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .background(
                            brush = Brush.radialGradient(
                                listOf(
                                    Color(0xFF6366F1).copy(alpha = 0.35f),
                                    Color(0xFF6366F1).copy(alpha = 0.08f)
                                )
                            ),
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    AnimatedSpectrumIcon(
                        modifier = Modifier
                            .width(20.dp)
                            .height(16.dp)
                    )
                }

                if (canManageRoom) {
                    Box {
                        IconButton(
                            onClick = { showMenu = true },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.MoreVert,
                                contentDescription = "Menu",
                                tint = Color(0xFF6B6B8A),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        DropdownMenu(
                            expanded = showMenu,
                            onDismissRequest = { showMenu = false },
                            modifier = Modifier.background(Color(0xFF2A2A3E))
                        ) {
                            DropdownMenuItem(
                                text = { Text("Edit Room", color = Color.White, style = MaterialTheme.typography.bodySmall) },
                                onClick = { showMenu = false; onEdit(room) },
                                leadingIcon = {
                                    Icon(Icons.Default.Edit, contentDescription = null, tint = Color(0xFF6366F1), modifier = Modifier.size(16.dp))
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Hapus", color = Color(0xFFFF6B6B), style = MaterialTheme.typography.bodySmall) },
                                onClick = { showMenu = false; onDelete(room) },
                                leadingIcon = {
                                    Icon(Icons.Default.Delete, contentDescription = null, tint = Color(0xFFFF6B6B), modifier = Modifier.size(16.dp))
                                }
                            )
                        }
                    }
                }
            }

            // Middle: nama + deskripsi
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = room.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                )
                if (room.description.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = room.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF8B8B9E),
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                    )
                }
            }

            // Bottom: badge status + join hint
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .background(Color(0xFF4ADE80), CircleShape)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "Live",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF4ADE80),
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (isLockedRoom) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = "Room is locked",
                            tint = Color(0xFFFFD166),
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    Surface(
                        color = Color(0xFF6366F1).copy(alpha = 0.18f),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = "$activeParticipantCount online",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFA5B4FC),
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AnimatedSpectrumIcon(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "roomCardSpectrum")

    val b1 by transition.animateFloat(
        initialValue = 0.2f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 420, delayMillis = 0),
            repeatMode = RepeatMode.Reverse
        ),
        label = "bar1"
    )
    val b2 by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 520, delayMillis = 80),
            repeatMode = RepeatMode.Reverse
        ),
        label = "bar2"
    )
    val b3 by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 460, delayMillis = 140),
            repeatMode = RepeatMode.Reverse
        ),
        label = "bar3"
    )
    val b4 by transition.animateFloat(
        initialValue = 0.3f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 560, delayMillis = 40),
            repeatMode = RepeatMode.Reverse
        ),
        label = "bar4"
    )

    val barColor = Color(0xFF818CF8)

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        SpectrumBar(height = (4f + 10f * b1).dp, color = barColor)
        SpectrumBar(height = (4f + 10f * b2).dp, color = barColor)
        SpectrumBar(height = (4f + 10f * b3).dp, color = barColor)
        SpectrumBar(height = (4f + 10f * b4).dp, color = barColor)
    }
}

@Composable
private fun SpectrumBar(height: androidx.compose.ui.unit.Dp, color: Color) {
    Box(
        modifier = Modifier
            .width(3.dp)
            .height(height)
            .clip(RoundedCornerShape(2.dp))
            .background(color)
    )
}

