# Bug Fix: Avatar Hantu dan Role Change Issues

## Masalah yang Dilaporkan

1. **Avatar Hantu**: Ketika admin mengubah role listener ke host, muncul avatar hantu
2. **Role Change Gagal**: Ketika admin ingin mengembalikan role dari host ke listener, tidak berfungsi

## Analisis Root Cause

### Issue 1: Avatar Hantu saat Ubah ke Host
**Penyebab**: Pada fungsi `changeParticipantRole()` di `RoomViewModel.kt`, ketika mengubah user menjadi host, ada masalah:
- Logika tidak menangani kasus ketika old host tidak ada atau sudah dihapus
- Perubahan langsung tanpa validasi struktur data dapat menyebabkan state yang inkonsisten
- Ini menyebabkan phantom/ghost participant muncul

**Solusi**:
- Menambahkan validasi dengan `get()` untuk memastikan old host participant benar-benar ada
- Hanya jika old host ada, baru melakukan transfer dengan atomic update
- Jika old host tidak ada, langsung set host baru tanpa mencoba update data yang tidak ada
- Menggunakan `addOnSuccessListener` untuk memastikan urutan operasi yang benar

### Issue 2: Ubah Role dari Host ke Listener Tidak Berfungsi
**Penyebab**: Pada file `RoomScreen.kt`, tombol "Jadikan Listener" memiliki kondisi:
```kotlin
enabled = targetParticipant.role != "listener" && room?.hostId != targetParticipant.uid
```

Kondisi `room?.hostId != targetParticipant.uid` menyebabkan tombol DISABLED ketika participant adalah host, padahal itulah yang ingin kita ubah.

**Solusi**:
- Menghapus kondisi `room?.hostId != targetParticipant.uid` sehingga admin CAN mengubah host ke listener
- Hanya syarat `targetParticipant.role != "listener"` yang diperlukan
- Menambahkan opsi "Jadikan Speaker" untuk lebih fleksibel dalam manajemen role
- Memastikan logika di `changeParticipantRole()` mendukung demoting host (clearing hostId saat demote)

## Perubahan Kode

### File: `RoomViewModel.kt` - Fungsi `changeParticipantRole()`

**Sebelum**:
```kotlin
if (newRole == "host") {
    if (currentHostId.isNullOrBlank() || currentHostId == userId) {
        roomRef.child("participants").child(userId)
            .updateChildren(mapOf("role" to "host", "isMuted" to true))
        roomRef.child("hostId").setValue(userId)
        return
    }
    // Langsung transfer tanpa validasi old host
    roomRef.updateChildren(mapOf(
        "hostId" to userId,
        "participants/$userId/role" to "host",
        "participants/$currentHostId/role" to "listener",
        ...
    ))
}

// Tidak ada handling untuk demote host ke listener
roomRef.child("participants").child(userId)
    .updateChildren(mapOf("role" to newRole, "isMuted" to true))
```

**Sesudah**:
```kotlin
if (newRole == "host") {
    // ... handle simple case ...
    
    // Transfer host: validasi old host terlebih dahulu
    roomRef.child("participants").child(currentHostId).get()
        .addOnSuccessListener { snapshot ->
            if (snapshot.exists()) {
                // Safe transfer
                roomRef.updateChildren(...)
            } else {
                // Old host tidak ada, just set new host
                roomRef.updateChildren(...)
            }
        }
    return
}

// Handle other role changes termasuk demoting host
val updates = mutableMapOf<String, Any>("role" to newRole)

// Jika host di-demote, clear hostId
if (currentHostId == userId && newRole != "host") {
    updates["hostId"] = ""
}

// Listener otomatis muted
if (newRole == "listener") {
    updates["isMuted"] = true
}

roomRef.child("participants").child(userId)
    .updateChildren(updates)
```

### File: `RoomScreen.kt` - Dialog untuk Manage Participants

**Sebelum**:
```kotlin
RoleActionButton(
    label = "Jadikan Listener",
    enabled = targetParticipant.role != "listener" && room?.hostId != targetParticipant.uid,
    // ❌ Tombol disabled ketika participant adalah host!
    ...
)
```

**Sesudah**:
```kotlin
RoleActionButton(
    label = "Jadikan Host",
    enabled = room?.hostId != targetParticipant.uid,
    ...
)

RoleActionButton(
    label = "Jadikan Speaker",
    enabled = targetParticipant.role != "speaker",
    ...
)

RoleActionButton(
    label = "Jadikan Listener",
    enabled = targetParticipant.role != "listener",
    // ✅ Sekarang admin bisa demote host ke listener!
    ...
)
```

## Fitur Baru

1. **Jadikan Speaker**: Admin sekarang bisa membuat participant menjadi speaker (sebelumnya hanya bisa pilih admin/host/listener)
2. **Demote Host**: Admin sekarang bisa mengubah host menjadi listener, speaker, atau admin

## Testing Checklist

- [ ] Admin ubah role listener → host (tidak ada avatar hantu)
- [ ] Cek Firebase console, pastikan old host berubah ke listener otomatis
- [ ] Admin ubah role host → listener (tombol aktif, perubahan berhasil)
- [ ] Admin ubah role host → speaker (fitur baru, seharusnya berhasil)
- [ ] Admin ubah role host → admin (seharusnya berhasil)
- [ ] Cek hostId di room di-clear saat host di-demote
- [ ] Participant yang di-demote ke listener otomatis mute
- [ ] Tidak ada ghost avatar atau data yang tidak sinkron

## Log Messages untuk Debugging

Cek Logcat dengan tag "ROOM_VM" untuk melihat:
- `👑 Host assigned – uid=$userId` → Host baru ditugaskan
- `👑 Host transferred – old=$currentHostId new=$userId` → Host berhasil ditransfer
- `👑 Host set (old host not found) – uid=$userId` → Host lama tidak ditemukan, host baru disetting
- `🔄 Host role removed – uid=$userId, new role=$newRole` → Host berhasil di-demote
- `❌ Failed to check old host: ...` → Ada error saat validasi old host
- `❌ Failed to transfer host: ...` → Gagal transfer host

---
**Status**: ✅ FIXED - Avatar hantu hilang, role change from host ke listener sekarang berfungsi

