# Firebase Rules + Role Logic (Reset)

Dokumen ini mengikuti logika baru agar role tidak "berantakan".

## Source of Truth

1. Global role user: `users/{uid}`
   - Hanya `admin` atau `listener`.
   - Tidak boleh diubah oleh alur room.
2. Host room: `rooms/{roomId}/hostId`
   - Satu-satunya sumber role `host`.
3. Role permanen per-room: `rooms/{roomId}/memberRoles/{uid}`
   - Hanya simpan `admin`.
   - Jika listener, entry dihapus.
4. `rooms/{roomId}/participants/{uid}/role`
   - Cache role aktif untuk UI/agora.
   - Nilai efektif tetap diturunkan dari `hostId + memberRoles + global role`.

## File Rules Siap Pakai

Gunakan isi dari file:

- `database.rules.json`

Lalu paste ke Firebase Console -> Realtime Database -> Rules.

## Kenapa error `Invalid escape: '\; '` bisa muncul?

- Rules JSON tidak mengenal escape `\;`.
- Jangan pakai karakter `;` yang di-escape dalam string rules.
- Ambil rules langsung dari `database.rules.json` agar valid.

## Catatan Implementasi App

- `RoomViewModel` sudah diubah agar alur room tidak menulis balik global role user.
- Transfer host dan perubahan role participant ditulis atomik ke node `rooms/{roomId}`.
- Stale participant role `host` otomatis dibersihkan jika `uid != hostId`.

