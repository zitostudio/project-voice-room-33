package com.voice33.app.ui.room

import androidx.lifecycle.ViewModel
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import com.voice33.app.data.model.Participant
import com.voice33.app.data.model.Room
import com.voice33.app.data.service.UserManagementService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import android.util.Log

class RoomViewModel : ViewModel() {
    private val db      = FirebaseDatabase.getInstance().getReference("rooms")
    private val usersDb = FirebaseDatabase.getInstance().getReference("users")
    private val auth    = FirebaseAuth.getInstance()

    private val _isMuted      = MutableStateFlow(true)
    val isMuted = _isMuted.asStateFlow()

    private val _participants = MutableStateFlow<List<Participant>>(emptyList())
    val participants = _participants.asStateFlow()

    private val _speakingAgoraUids = MutableStateFlow<Set<Int>>(emptySet())
    val speakingAgoraUids = _speakingAgoraUids.asStateFlow()

    private val _room = MutableStateFlow<Room?>(null)
    val room = _room.asStateFlow()

    private val _hasAgoraJoined = MutableStateFlow(false)
    val hasAgoraJoined = _hasAgoraJoined.asStateFlow()

    private val _agoraJoinError = MutableStateFlow<String?>(null)
    val agoraJoinError = _agoraJoinError.asStateFlow()

    private val _isNetworkLost = MutableStateFlow(false)
    val isNetworkLost = _isNetworkLost.asStateFlow()

    private val _isReconnecting = MutableStateFlow(false)
    val isReconnecting = _isReconnecting.asStateFlow()

    /** Ping/latency Agora dalam milidetik. -1 = belum ada data. */
    private val _agoraPingMs = MutableStateFlow(-1)
    val agoraPingMs = _agoraPingMs.asStateFlow()

    fun updateAgoraPing(ms: Int) {
        if (ms > 0) _agoraPingMs.value = ms
    }

    fun onAgoraJoined() {
        _hasAgoraJoined.value = true
        _agoraJoinError.value = null
        _isReconnecting.value = false
        _isNetworkLost.value = false
    }

    fun onAgoraJoinFailed(message: String) {
        _hasAgoraJoined.value = false
        _agoraJoinError.value = message
        Log.e("ROOM_VM", "❌ Agora join failed: $message")
    }

    fun onAgoraLeft() {
        _hasAgoraJoined.value = false
    }

    fun clearAgoraJoinError() {
        _agoraJoinError.value = null
    }

    fun onNetworkLost() {
        _isNetworkLost.value = true
        _isReconnecting.value = false
    }

    fun onNetworkRestored() {
        _isNetworkLost.value = false
        _isReconnecting.value = true
    }

    fun onAgoraReconnecting() {
        _isReconnecting.value = true
    }

    fun onAgoraReconnected() {
        _isReconnecting.value = false
        _isNetworkLost.value = false
    }

    private var activeRoomId: String? = null
    private var roomListener: ValueEventListener? = null
    private var participantsListener: ValueEventListener? = null
    private val participantStoredRoles = mutableMapOf<String, String>()

    private fun normalizeRoomRole(role: String?): String {
        return UserManagementService.normalizeRoomRole(role)
    }

    private fun normalizeGlobalRole(role: String?, email: String = "", isAdmin: Boolean = false): String {
        return UserManagementService.normalizeGlobalRole(role = role, email = email, isAdmin = isAdmin)
    }

    private fun syncUserRoleWithParticipantRole(userId: String, participantRole: String) {
        val nextGlobalRole = when (normalizeRoomRole(participantRole)) {
            UserManagementService.ROOM_ROLE_HOST -> UserManagementService.ROLE_HOST
            UserManagementService.ROLE_ADMIN     -> UserManagementService.ROLE_ADMIN
            else                                 -> UserManagementService.ROLE_LISTENER
        }

        usersDb.child(userId).get()
            .addOnSuccessListener { snapshot ->
                val currentRole = snapshot.child("role").getValue(String::class.java)
                val currentIsAdmin = snapshot.child("isAdmin").getValue(Boolean::class.java) ?: false
                val nextIsAdmin = nextGlobalRole == UserManagementService.ROLE_ADMIN
                if (currentRole == nextGlobalRole && currentIsAdmin == nextIsAdmin) {
                    return@addOnSuccessListener
                }

                usersDb.child(userId).updateChildren(
                    mapOf(
                        "role" to nextGlobalRole,
                        "isAdmin" to nextIsAdmin
                    )
                ).addOnFailureListener { e ->
                    Log.e("ROOM_VM", "❌ Failed to sync global role for uid=$userId: ${e.message}")
                }
            }
            .addOnFailureListener { e ->
                Log.e("ROOM_VM", "❌ Failed reading current user role for uid=$userId: ${e.message}")
            }
    }

    // Global role (/users/{uid}) is managed by login/admin policy only.
    // Room role (/rooms/{roomId}) must never rewrite global user identity.

    private fun resolveRoleAfterHostRemoved(userId: String, roomId: String, onResolved: (String) -> Unit) {
        db.child(roomId).child("memberRoles").child(userId).get()
            .addOnSuccessListener { roomRoleSnapshot ->
                if (roomRoleSnapshot.exists()) {
                    val memberRole = normalizeRoomRole(roomRoleSnapshot.getValue(String::class.java))
                    onResolved(
                        if (memberRole == UserManagementService.ROLE_ADMIN) {
                            UserManagementService.ROLE_ADMIN
                        } else {
                            UserManagementService.ROLE_LISTENER
                        }
                    )
                    return@addOnSuccessListener
                }

                usersDb.child(userId).get()
                    .addOnSuccessListener { userSnapshot ->
                        val email = userSnapshot.child("email").getValue(String::class.java).orEmpty()
                        val globalRole = normalizeGlobalRole(
                            role = userSnapshot.child("role").getValue(String::class.java),
                            email = email,
                            isAdmin = userSnapshot.child("isAdmin").getValue(Boolean::class.java) ?: false
                        )
                        onResolved(if (globalRole == UserManagementService.ROLE_ADMIN) UserManagementService.ROLE_ADMIN else UserManagementService.ROLE_LISTENER)
                    }
                    .addOnFailureListener {
                        onResolved(UserManagementService.ROLE_LISTENER)
                    }
            }
            .addOnFailureListener {
                onResolved(UserManagementService.ROLE_LISTENER)
            }
    }

    private fun clearRoomListeners() {
        val roomId = activeRoomId ?: return
        roomListener?.let { db.child(roomId).removeEventListener(it) }
        participantsListener?.let { db.child(roomId).child("participants").removeEventListener(it) }
        roomListener = null
        participantsListener = null
        participantStoredRoles.clear()
    }

    private fun remapParticipantRolesByHost(hostId: String) {
        val current = _participants.value
        if (current.isEmpty()) return
        val remapped = current.map { participant ->
            val storedRole = participantStoredRoles[participant.uid] ?: participant.role
            val nextRole = resolveEffectiveRoomRole(hostId, participant.uid, storedRole)
            if (participant.role == nextRole) participant else participant.copy(role = nextRole)
        }
        if (remapped != current) {
            _participants.value = remapped
        }
    }

    fun loadRoomData(roomId: String) {
        if (activeRoomId != null && activeRoomId != roomId) clearRoomListeners()
        activeRoomId = roomId
        if (roomListener != null) return
        roomListener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val nextRoom = snapshot.getValue(Room::class.java)
                _room.value = nextRoom
                remapParticipantRolesByHost(nextRoom?.hostId.orEmpty())
            }
            override fun onCancelled(error: DatabaseError) {
                Log.e("ROOM_VM", "❌ loadRoomData cancelled: ${error.message}")
            }
        }
        db.child(roomId).addValueEventListener(roomListener!!)
    }

    fun loadParticipants(roomId: String) {
        if (activeRoomId != null && activeRoomId != roomId) clearRoomListeners()
        activeRoomId = roomId
        if (participantsListener != null) return
        participantsListener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                try {
                    val currentHostId = _room.value?.hostId.orEmpty()
                    val staleRoleFixes = mutableMapOf<String, Any>()
                    participantStoredRoles.clear()
                    val list = snapshot.children.mapNotNull { childSnapshot ->
                        val uid = childSnapshot.child("uid").getValue(String::class.java)
                            ?: childSnapshot.key ?: return@mapNotNull null
                        val name    = childSnapshot.child("name").getValue(String::class.java) ?: "Anonymous"
                        val storedRole = childSnapshot.child("role").getValue(String::class.java)
                        val normalizedStoredRole = normalizeRoomRole(storedRole)
                        participantStoredRoles[uid] = normalizedStoredRole
                        val role    = resolveEffectiveRoomRole(currentHostId, uid, normalizedStoredRole)
                        val muted   = childSnapshot.child("isMuted").getValue(Boolean::class.java)
                            ?: childSnapshot.child("muted").getValue(Boolean::class.java) ?: true
                        val photoUrl = childSnapshot.child("photoUrl").getValue(String::class.java) ?: ""

                        if (
                            currentHostId.isNotBlank() &&
                            storedRole.equals(UserManagementService.ROOM_ROLE_HOST, ignoreCase = true) &&
                            currentHostId != uid
                        ) {
                            staleRoleFixes["$uid/role"] = role
                        }

                        Participant(uid = uid, name = name, role = role, isMuted = muted, photoUrl = photoUrl)
                    }
                    _participants.value = list
                    val currentUid = auth.currentUser?.uid
                    _isMuted.value = list.find { it.uid == currentUid }?.isMuted ?: true

                    val currentParticipantRole = list.find { it.uid == currentUid }?.role
                    if (currentUid != null && !currentParticipantRole.isNullOrBlank()) {
                        syncUserRoleWithParticipantRole(currentUid, currentParticipantRole)
                    }

                    if (staleRoleFixes.isNotEmpty()) {
                        db.child(roomId).child("participants").updateChildren(staleRoleFixes)
                            .addOnFailureListener { e ->
                                Log.w("ROOM_VM", "⚠️ Failed to heal stale participant roles: ${e.message}")
                            }
                    }

                } catch (e: Exception) {
                    Log.e("ROOM_VM", "❌ Error processing participants: ${e.message}", e)
                }
            }
            override fun onCancelled(error: DatabaseError) {
                Log.e("ROOM_VM", "❌ loadParticipants cancelled: ${error.message}")
            }
        }
        db.child(roomId).child("participants").addValueEventListener(participantsListener!!)
    }

    private fun mapToRoomRole(hostId: String, userId: String, userRole: String): String {
        val normalized = normalizeRoomRole(userRole)
        return when {
            normalized == "admin"      -> "admin"
            hostId == userId           -> "host"
            else                       -> "listener"
        }
    }

    private fun resolveEffectiveRoomRole(hostId: String, userId: String, storedRole: String?): String {
        if (hostId.isBlank()) {
            // While room payload is still loading, keep stored role to avoid temporary wrong demotion.
            return normalizeRoomRole(storedRole)
        }
        return mapToRoomRole(hostId = hostId, userId = userId, userRole = normalizeRoomRole(storedRole))
    }

    // ─────────────────────────────────────────────────────────────────────────
    // ROLE PERMANEN: Simpan di /rooms/{roomId}/memberRoles/{userId}
    //
    // Pendekatan ini lebih andal daripada menulis ke /users/{uid}/role karena:
    //   • Admin punya akses tulis ke node room yang dikelolanya.
    //   • /users/{uid} milik user lain sering diblokir Firebase Security Rules.
    //   • Role bersifat per-room, tidak mencemari data user global.
    // ─────────────────────────────────────────────────────────────────────────

    private fun memberRoleNodeValue(roomRole: String): Any? {
        return when (normalizeRoomRole(roomRole)) {
            UserManagementService.ROLE_ADMIN -> UserManagementService.ROLE_ADMIN
            UserManagementService.ROLE_LISTENER -> UserManagementService.ROLE_LISTENER
            else -> null
        }
    }

    /**
     * Join room dengan urutan prioritas role:
     *   1. host        → hostId == userId (selalu override)
     *   2. memberRoles → role yang ditetapkan admin di room ini (permanen)
     *   3. global role → /users/{uid}/role (fallback; admin/listener)
     *   4. listener    → default akhir
     */
    fun joinRoomWithSyncedRole(
        roomId: String,
        hostId: String,
        userId: String,
        name: String,
        onRoleResolved: (Boolean, String) -> Unit
    ) {
        // Prioritas 1: cek memberRoles — role yang ditetapkan admin
        db.child(roomId).child("memberRoles").child(userId).get()
            .addOnSuccessListener { snapshot ->
                if (snapshot.exists()) {
                    val savedRoleRaw = snapshot.getValue(String::class.java)
                    val savedRole = normalizeRoomRole(savedRoleRaw)
                    val resolvedRole = mapToRoomRole(hostId, userId, savedRole)
                    Log.d("ROOM_VM", "✅ joinRoom: uid=$userId → memberRole='$savedRole'")
                    joinRoom(roomId, userId, name, resolvedRole, onRoleResolved)
                } else {
                    // Prioritas 2: fallback ke global user role
                    readGlobalRoleAndJoin(roomId, hostId, userId, name, onRoleResolved)
                }
            }
            .addOnFailureListener { e ->
                Log.w("ROOM_VM", "⚠️ memberRoles lookup failed, fallback global: ${e.message}")
                readGlobalRoleAndJoin(roomId, hostId, userId, name, onRoleResolved)
            }
    }

    private fun readGlobalRoleAndJoin(
        roomId: String,
        hostId: String,
        userId: String,
        name: String,
        onRoleResolved: (Boolean, String) -> Unit
    ) {
        usersDb.child(userId).get()
            .addOnSuccessListener { snapshot ->
                val email = snapshot.child("email").getValue(String::class.java).orEmpty()
                val userRole = normalizeGlobalRole(
                    role = snapshot.child("role").getValue(String::class.java),
                    email = email,
                    isAdmin = snapshot.child("isAdmin").getValue(Boolean::class.java) ?: false
                )
                val resolvedRole = mapToRoomRole(hostId, userId, userRole)
                joinRoom(roomId, userId, name, resolvedRole, onRoleResolved)
            }
            .addOnFailureListener { e ->
                val fallback = mapToRoomRole(hostId, userId, UserManagementService.ROLE_LISTENER)
                joinRoom(roomId, userId, name, fallback, onRoleResolved)
                Log.e("ROOM_VM", "❌ Failed to read global role, fallback='$fallback': ${e.message}")
            }
    }

    fun joinRoom(
        roomId: String,
        userId: String,
        name: String,
        role: String,
        onComplete: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        val normalizedRole = normalizeRoomRole(role)
        val safeName = name.ifBlank { "Anonymous" }
        val photoUrl    = auth.currentUser?.photoUrl?.toString() ?: ""
        // Hanya host yang langsung unmute saat join; admin & listener tetap muted.
        val initialMuted = normalizedRole != UserManagementService.ROOM_ROLE_HOST
        val participantData = mapOf(
            "uid" to userId,
            "name" to safeName,
            "photoUrl" to photoUrl,
            "isMuted" to initialMuted,
            "role" to normalizedRole
        )
        db.child(roomId).child("participants").child(userId).setValue(participantData)
            .addOnSuccessListener {
                syncUserRoleWithParticipantRole(userId, normalizedRole)
                onComplete(true, normalizedRole)
            }
            .addOnFailureListener {
                Log.e("ROOM_VM", "❌ joinRoom FAILED: ${it.message}")
                onComplete(false, normalizedRole)
            }
    }

    fun leaveRoom(roomId: String, userId: String) {
        db.child(roomId).child("participants").child(userId).removeValue()
        // memberRoles TIDAK dihapus saat leave — role harus tetap untuk re-join
    }

    fun kickUser(roomId: String, targetUserId: String) {
        db.child(roomId).child("participants").child(targetUserId).removeValue()
        // Hapus memberRoles saat di-kick agar role direset ke default
        db.child(roomId).child("memberRoles").child(targetUserId).removeValue()
        syncUserRoleWithParticipantRole(targetUserId, UserManagementService.ROLE_LISTENER)
    }

    fun changeParticipantRole(
        userId: String,
        newRole: String,
        roomId: String,
        currentHostId: String?
    ) {
        if (userId.isBlank() || newRole.isBlank() || roomId.isBlank()) {
            Log.e("ROOM_VM", "❌ changeParticipantRole invalid params: userId=$userId, newRole=$newRole, roomId=$roomId")
            return
        }

        try {
            val normalizedRole = normalizeRoomRole(newRole)
            val roomRef = db.child(roomId)

            if (normalizedRole == UserManagementService.ROOM_ROLE_HOST) {
                if (currentHostId.isNullOrBlank() || currentHostId == userId) {
                    roomRef.updateChildren(
                        mapOf(
                            "hostId"                       to userId,
                            "participants/$userId/role"    to "host",
                            "participants/$userId/isMuted" to false,
                            "memberRoles/$userId"          to null
                        )
                    ).addOnSuccessListener {
                        syncUserRoleWithParticipantRole(userId, UserManagementService.ROOM_ROLE_HOST)
                    }.addOnFailureListener { e ->
                        Log.e("ROOM_VM", "❌ Failed to assign host: ${e.message}")
                    }
                    return
                }

                // Transfer host
                resolveRoleAfterHostRemoved(currentHostId, roomId) { previousHostRole ->
                    roomRef.child("participants").child(currentHostId).get()
                        .addOnSuccessListener { snapshot ->
                        val updates = mutableMapOf<String, Any?>(
                            "hostId"                       to userId,
                            "participants/$userId/role"    to "host",
                            "participants/$userId/isMuted" to true
                        )
                        if (snapshot.exists()) {
                            updates["participants/$currentHostId/role"]    = previousHostRole
                            updates["participants/$currentHostId/isMuted"] = true
                            updates["memberRoles/$currentHostId"]          = memberRoleNodeValue(previousHostRole)
                        }
                        updates["memberRoles/$userId"] = null
                        roomRef.updateChildren(updates)
                            .addOnSuccessListener {
                                syncUserRoleWithParticipantRole(userId, UserManagementService.ROOM_ROLE_HOST)
                                if (snapshot.exists()) {
                                    syncUserRoleWithParticipantRole(currentHostId, previousHostRole)
                                }
                            }
                            .addOnFailureListener { e ->
                                Log.e("ROOM_VM", "❌ Failed to transfer host: ${e.message}")
                            }
                        }
                        .addOnFailureListener { e ->
                            Log.e("ROOM_VM", "❌ Failed to check old host: ${e.message}")
                        }
                }
                return
            }

            // Role selain host (admin, listener)
            if (!currentHostId.isNullOrBlank() && currentHostId == userId) {
                // Demote host
                val roomUpdates = mutableMapOf<String, Any?>(
                    "hostId"                    to "",
                    "participants/$userId/role" to normalizedRole,
                    "memberRoles/$userId"       to memberRoleNodeValue(normalizedRole)
                )
                if (normalizedRole == UserManagementService.ROLE_LISTENER) roomUpdates["participants/$userId/isMuted"] = true
                roomRef.updateChildren(roomUpdates)
                    .addOnSuccessListener {
                        syncUserRoleWithParticipantRole(userId, normalizedRole)
                    }
                    .addOnFailureListener { e ->
                        Log.e("ROOM_VM", "❌ changeRole FAILED – uid=$userId: ${e.message}")
                    }
            } else {
                // Role change biasa
                val roleUpdates = mutableMapOf<String, Any?>(
                    "participants/$userId/role" to normalizedRole,
                    "memberRoles/$userId"       to memberRoleNodeValue(normalizedRole)
                )
                if (normalizedRole == UserManagementService.ROLE_LISTENER) roleUpdates["participants/$userId/isMuted"] = true
                roomRef.updateChildren(roleUpdates)
                    .addOnSuccessListener {
                        syncUserRoleWithParticipantRole(userId, normalizedRole)
                    }
                    .addOnFailureListener { e ->
                        Log.e("ROOM_VM", "❌ changeRole FAILED – uid=$userId: ${e.message}")
                    }
            }
        } catch (e: Exception) {
            Log.e("ROOM_VM", "❌ changeParticipantRole exception: ${e.message}", e)
        }
    }

    fun updateParticipantMuteByAgoraUid(agoraUid: Int, muted: Boolean) {
        _participants.value = _participants.value.map { participant ->
            if (participant.uid.hashCode() == agoraUid) {
                if (participant.role == "listener") participant.copy(isMuted = true)
                else participant.copy(isMuted = muted)
            } else participant
        }
        if (auth.currentUser?.uid?.hashCode() == agoraUid) {
            _isMuted.value = _participants.value.find { it.uid.hashCode() == agoraUid }?.isMuted ?: true
        }
    }

    fun updateSpeakingAgoraUids(uids: Set<Int>) {
        val listenerUids = _participants.value
            .filter { normalizeRoomRole(it.role) == UserManagementService.ROLE_LISTENER }
            .map { it.uid.hashCode() }
            .toSet()
        _speakingAgoraUids.value = uids - listenerUids
    }

    fun removeSpeakingAgoraUid(uid: Int) {
        _speakingAgoraUids.value = _speakingAgoraUids.value - uid
    }

    fun setMuted(roomId: String, userId: String, muted: Boolean, onDone: (Boolean) -> Unit = {}) {
        _isMuted.value = muted
        db.child(roomId).child("participants").child(userId).child("isMuted")
            .setValue(muted)
            .addOnSuccessListener { onDone(true) }
            .addOnFailureListener {
                Log.e("ROOM_VM", "❌ setMuted failed: ${it.message}")
                onDone(false)
            }
    }

    override fun onCleared() {
        super.onCleared()
        clearRoomListeners()
        activeRoomId = null
        _speakingAgoraUids.value = emptySet()
        _isNetworkLost.value = false
        _isReconnecting.value = false
        _agoraPingMs.value = -1
    }
}
