package com.voice33.app.ui.home

import androidx.lifecycle.ViewModel
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import com.voice33.app.data.model.Room
import com.voice33.app.data.service.UserManagementService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

class HomeViewModel : ViewModel() {
    private val db = FirebaseDatabase.getInstance().getReference("rooms")
    private val userRef = FirebaseDatabase.getInstance().getReference("users")
    private val auth = FirebaseAuth.getInstance()

    private val _rooms = MutableStateFlow<List<Room>>(emptyList())
    val rooms = _rooms.asStateFlow()

    private val _roomParticipantCounts = MutableStateFlow<Map<String, Int>>(emptyMap())
    val roomParticipantCounts = _roomParticipantCounts.asStateFlow()

    private val _userRole = MutableStateFlow("listener")
    val userRole = _userRole.asStateFlow()
    
    private val _isAdmin = MutableStateFlow(false)
    val isAdmin = _isAdmin.asStateFlow()

    private val _isHost = MutableStateFlow(false)
    val isHost = _isHost.asStateFlow()
    
    private val _currentUserEmail = MutableStateFlow("")
    val currentUserEmail = _currentUserEmail.asStateFlow()
    
    // Store listener reference for cleanup
    private var roomsListener: ValueEventListener? = null
    private var userListener: ValueEventListener? = null

    init {
        loadUserRole()
        loadRooms()
    }

    private fun loadUserRole() {
        val uid = auth.currentUser?.uid ?: return
        val email = auth.currentUser?.email ?: ""
        _currentUserEmail.value = email

        userListener?.let { userRef.child(uid).removeEventListener(it) }
        userListener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val storedEmail = snapshot.child("email").getValue(String::class.java).orEmpty().ifBlank { email }
                val storedRole = snapshot.child("role").getValue(String::class.java)
                val isAdminFromDb = snapshot.child("isAdmin").getValue(Boolean::class.java) ?: false
                val normalizedRole = UserManagementService.normalizeGlobalRole(
                    role = storedRole,
                    email = storedEmail,
                    isAdmin = isAdminFromDb
                )

                _currentUserEmail.value = storedEmail
                _userRole.value = normalizedRole
                _isAdmin.value = normalizedRole == UserManagementService.ROLE_ADMIN
                _isHost.value  = normalizedRole == UserManagementService.ROLE_HOST
            }

            override fun onCancelled(error: DatabaseError) {}
        }

        userListener?.let { userRef.child(uid).addValueEventListener(it) }
    }

    private fun loadRooms() {
        // Create listener object
        roomsListener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val list = mutableListOf<Room>()
                val counts = mutableMapOf<String, Int>()
                for (roomSnapshot in snapshot.children) {
                    roomSnapshot.getValue(Room::class.java)?.let { room ->
                        list.add(room)

                        // Hitung participant aktif dari node participants.
                        val activeCount = roomSnapshot.child("participants").children.count { participant ->
                            participant.exists() && (participant.hasChild("uid") || participant.hasChild("name"))
                        }
                        counts[room.id] = activeCount
                    }
                }
                _rooms.value = list
                _roomParticipantCounts.value = counts
            }
            override fun onCancelled(error: DatabaseError) {}
        }
        
        // Add listener
        roomsListener?.let { db.addValueEventListener(it) }
    }

    fun createRoom(name: String, desc: String, pass: String) {
        val id = db.push().key ?: return
        val currentUid = auth.currentUser?.uid ?: ""
        val newRoom = Room(
            id = id,
            name = name,
            description = desc,
            password = pass,
            hostId = currentUid,
            creatorId = currentUid
        )
        db.child(id).setValue(newRoom)
    }

    fun logout() {
        // Logout is now handled in HomeScreen to include Google Sign-In sign-out
        // This function is kept for potential future use or API consistency
    }
    
    /**
     * Remove Firebase listeners when ViewModel is destroyed
     */
    override fun onCleared() {
        super.onCleared()
        // Remove stored listener
        roomsListener?.let { db.removeEventListener(it) }
        roomsListener = null
        auth.currentUser?.uid?.let { uid ->
            userListener?.let { userRef.child(uid).removeEventListener(it) }
        }
        userListener = null
    }
    
    /**
     * Cek apakah email user adalah admin primary
     */
    fun getAdminEmail(): String = UserManagementService.getAdminPrimaryEmail()
}
