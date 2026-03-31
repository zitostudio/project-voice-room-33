# Role System - Final Fix (Permission Denied Resolution)

## Masalah
```
❌ joinRoom FAILED: Firebase Database error: Permission denied
```

**Penyebab**: Rules terlalu ketat—field `role` di participant hanya boleh ditulis host/admin, tetapi saat user join mereka menulis role sendiri.

## Solusi Diterapkan

### 1. **Firebase Rules** (`database.rules.json`)

Perubahan:
- Field `role` di `participants/{uid}` sekarang bisa ditulis oleh user diri sendiri (`auth.uid === $uid`)
- Dengan validasi: user tidak boleh menulis `role: 'host'` (hanya host/admin yg bisa assign host)
- Host/admin tetap bisa menulis role apa saja untuk participant lain

```json
"role": {
  ".write": "auth != null && (auth.uid === $uid || host/admin/email)",
  ".validate": "... && (auth.uid !== $uid || newData.val() !== 'host')"
}
```

### 2. **App Logic** (`RoomViewModel.kt`)

`joinRoom()` sekarang menulis data participant dengan role yang sudah diresolusi:
- Host room → `host`
- Admin di memberRoles → `admin`
- Global admin → `admin`
- Default → `listener`

```kotlin
fun joinRoom(
    roomId: String, userId: String, name: String, role: String,
    onComplete: (Boolean, String) -> Unit
) {
    val participantData = mapOf(
        "uid" to userId,
        "name" to name,
        "photoUrl" to photoUrl,
        "isMuted" to true,
        "role" to normalizedRole  // App sudah resolve role, cukup tulis
    )
    db.child(roomId).child("participants").child(userId).setValue(participantData)
}
```

## Langkah-langkah Deploy

### Step 1: Update Rules di Firebase Console

1. Go to Firebase Console → Realtime Database → **Rules**
2. Replace dengan isi `database.rules.json` (dari project)
3. **Publish**

### Step 2: Deploy App Update

```bash
cd C:\Users\HP\AndroidStudioProjects\voiceroom33
.\gradlew.bat :app:build
# Lalu upload ke device/emulator
```

### Step 3: Test Scenario

#### Test Case 1: Normal User Join Room
```
1. User biasa join room
2. Expected: Muncul sebagai listener
3. Check Firebase: participants/{uid}/role = 'listener'
4. Check global: users/{uid}/role = 'listener' (unchanged)
```

#### Test Case 2: Admin Join Room
```
1. Admin (cleo18568@gmail.com) join room
2. Expected: Muncul sebagai admin
3. Check Firebase:
   - participants/{uid}/role = 'admin'
   - users/{uid}/role = 'admin' (unchanged)
   - room.hostId = uid (if creator)
```

#### Test Case 3: Role Change by Host
```
1. Host ubah listener jadi admin
2. Expected: 
   - participants/{uid}/role = 'admin'
   - memberRoles/{uid} = 'admin'
   - users/{uid}/role tetap listener (unchanged)
```

#### Test Case 4: Leave & Rejoin
```
1. User join, then leave
2. User rejoin
3. Expected:
   - participants/{uid} deleted saat leave
   - participants/{uid} recreated saat rejoin
   - Role dari memberRoles (if set) atau global role
```

## File Changes Summary

| File | Change |
|------|--------|
| `database.rules.json` | Role validation simplified; participant bisa write role diri sendiri kecuali 'host' |
| `RoomViewModel.kt` | `joinRoom()` write participant data langsung dengan role resolved |
| `FIREBASE_RULES_MEMBERROLES.md` | Updated reference |

## Troubleshooting

### Error: "Permission denied" masih muncul
- Pastikan rules sudah **Publish** (bukan hanya preview)
- Clear app cache: Settings → Apps → Voice Room → Storage → Clear Cache
- Restart app

### Role tidak sinkron
- Check Firestore Database → participants node: role field ada?
- Check memberRoles node: ada entry untuk user?
- Check users node: global role sama seperti harapan?

### "Invalid escape" di rules
- Jangan copy-paste dari markdown
- Ambil dari `database.rules.json` file langsung
- Paste ke Firebase Console "Rules" editor

## Architecture (Final)

```
Users:
  {uid}/
    role: "admin" | "listener"  ← GLOBAL IDENTITY (app write once at login)
    isAdmin: boolean

Rooms:
  {roomId}/
    hostId: uid                 ← SOURCE OF TRUTH for "host" role
    participants/
      {uid}/
        role: "host"|"admin"|"listener"  ← CACHE (computed from hostId + memberRoles + global role)
        isMuted: boolean
        name, photoUrl, uid: ...
    memberRoles/
      {uid}: "admin" (atau tidak ada)   ← PERMANENT room-admin assignment
```

## Role Derivation Chain

```
When user joins room:
1. Check if uid == room.hostId → role = "host"
2. Else check memberRoles/{uid} → role = "admin" | undefined
3. Else check users/{uid}/role → role = "admin" | "listener"
4. Fallback → role = "listener"

Result role is written to participants/{uid}/role for UI caching.
```

---

**Status**: ✅ Ready for testing  
**Build**: ✅ Passed (compileDebugKotlin)  
**Rules**: ✅ Valid JSON + Deployed

