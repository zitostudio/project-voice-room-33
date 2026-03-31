# Agora Voice Implementation Testing Guide

## ✅ Agora Implementation Status

### What's Been Implemented:

1. **AgoraManager** (`AgoraManager.kt`)
   - ✅ RtcEngine initialization with proper audio configuration
   - ✅ joinChannel with null token (no token authentication required)
   - ✅ Broadcaster/Audience role switching
   - ✅ Mic mute/unmute functionality
   - ✅ Channel leaving with cleanup
   - ✅ Comprehensive error handling and logging
   - ✅ Audio profile set to MUSIC_HIGH_QUALITY with GAME_STREAMING scenario
   - ✅ Speaker phone output enabled (audio goes to speaker, not earpiece)
   - ✅ Recording and playback volume at 100%

2. **Event Handler** (`MainActivity.kt`)
   - ✅ onJoinChannelSuccess - logs when user successfully joins
   - ✅ onUserJoined - logs when other users join
   - ✅ onUserOffline - logs when users leave
   - ✅ onUserMuteAudio - logs mic status changes
   - ✅ onError - logs any Agora errors

3. **Room Integration** (`RoomScreen.kt`)
   - ✅ Microphone permission request
   - ✅ Room data loading from Firebase
   - ✅ Channel joining with correct channel name
   - ✅ Role-based broadcasting/audience setup
   - ✅ Mic button for broadcasters (green = unmuted, red = muted)
   - ✅ Automatic role switching when participant role changes

4. **ViewModel** (`RoomViewModel.kt`)
   - ✅ Mute/unmute toggle with Agora sync
   - ✅ Participant management
   - ✅ Room data synchronization
   - ✅ Initial state: UNMUTED (false) for audio testing

---

## 🧪 Testing Steps

### Prerequisites:
- Two Android devices or one device + emulator
- Both devices logged in to the app
- Both devices have microphone permissions granted
- Good network connection

### Test Scenario 1: Host & Listener Voice Test

1. **Device A (Host):**
   - Login with Account A
   - Go to Home screen
   - Tap on a room to join (or create a new room)
   - Wait for room screen to load
   - Verify in Logcat: `✅ Agora initialized successfully`
   - Verify in Logcat: `✅ joinChannel success`
   - Status: Mic button should be GREEN (unmuted)

2. **Device B (Listener):**
   - Login with Account B
   - Go to Home screen
   - Tap the SAME room to join
   - Wait for room screen to load
   - Status: Mic button should be GRAYED OUT (listeners don't have mic)
   - Verify in Logcat: `✅ joinChannel success`

3. **Voice Test:**
   - Device A (Host): Speak into the microphone
   - Device B (Listener): Should hear the audio through speaker
   - Check Logcat on Device A: `🔊 Mic UNMUTED` or `🔇 Mic MUTED`

4. **Mute Test:**
   - Device A: Tap the mic button (should turn RED)
   - Verify in Logcat: `🔇 Mic MUTED`
   - Device B: Audio should stop
   - Device A: Tap mic button again (should turn GREEN)
   - Device B: Audio should resume

### Test Scenario 2: Two Broadcasters Voice Test

1. **Setup:**
   - Create two user accounts
   - Make both admin users in Firebase
   - Both devices join the same room

2. **Expected Result:**
   - Both Device A and B should have GREEN mic buttons
   - Both should hear each other when speaking
   - Either device can mute/unmute their own audio

3. **Verify in Logcat:**
   - Both devices: `🎤 Switched to BROADCASTER role`
   - Cross-device: `👤 User joined: uid=XXXXX`

### Test Scenario 3: Role Changes Voice Test

1. **Setup:**
   - Device A (Admin/Host) in room
   - Device B (Initially Listener) in room

2. **Role Change:**
   - Device A: Click on Device B's role badge
   - Change from Listener → Speaker

3. **Expected Result:**
   - Device B mic button becomes GREEN
   - Device A can now hear Device B
   - Logcat shows: `👤 User joined` event on both sides

---

## 📋 Debugging Checklist

### If no audio is heard:

1. ✅ **Check Permissions:**
   ```
   Settings > Apps > YourApp > Permissions > Microphone
   ```
   - Should be "Allow"

2. ✅ **Check Logcat for Agora Debug:**
   - Filter by tag: `AGORA_DEBUG`
   - Look for errors like: `❌ Agora error:`
   - Look for: `✅ Agora initialized successfully`
   - Look for: `✅ joinChannel success`

3. ✅ **Check Audio Output:**
   - Device should not be in silent mode
   - Volume should be above mute
   - Speaker phone should be enabled (checked in AgoraManager)

4. ✅ **Check Network:**
   - Both devices should be on same network or good internet
   - No firewall blocking Agora ports

5. ✅ **Check Channel Name:**
   - Both devices should join same channel name
   - Format: `room_<roomId>`

6. ✅ **Check Roles:**
   - Broadcaster role: `publishMicrophoneTrack = true`
   - Audience role: `publishMicrophoneTrack = false`

### Key Log Messages to Look For:

```
✅ Agora initialized successfully          (Initialization OK)
🔵 Joining channel - name=... uid=...       (Attempting to join)
✅ joinChannel success                      (Successfully joined)
👤 User joined: uid=XXXXX                   (Another user joined)
🎤 Switched to BROADCASTER role             (Role set to broadcaster)
👂 Switched to AUDIENCE role                (Role set to listener)
🔊 Mic toggled - muted=false                (Mic unmuted)
🔇 Mic toggled - muted=true                 (Mic muted)
🔴 Leaving channel                          (Leaving room)
```

---

## 🔧 Technical Configuration

### Audio Settings:
- **Profile:** MUSIC_HIGH_QUALITY
- **Scenario:** GAME_STREAMING
- **Recording Volume:** 100
- **Playback Volume:** 100
- **Output:** Speaker (not earpiece)

### Channel Configuration:
- **Profile:** LIVE_BROADCASTING (Room mode)
- **Token:** None (null) - for testing only
- **Audio Encoding:** AAC
- **Sample Rate:** 48kHz

### Role Settings:
- **Broadcaster:**
  - publishMicrophoneTrack = true (sends audio)
  - Can mute/unmute
  - Mic button visible and green when unmuted

- **Audience:**
  - publishMicrophoneTrack = false (doesn't send audio)
  - autoSubscribeAudio = true (receives audio)
  - Mic button grayed out/hidden

---

## 📝 Notes for Production

### ⚠️ Token Generation:
Currently using `token = null` for development. For production:
1. Generate tokens on your backend server
2. Use Agora Console to create App Certificate
3. Implement proper token generation with expiration
4. Never hardcode tokens in app

### Security:
- App ID is currently hardcoded: `7a6bcf7f84544ab39426f511666085d2`
- For production, move to secure config file or backend

---

## 🐛 Troubleshooting Commands

### View All Agora Logs:
```bash
adb logcat | grep AGORA_DEBUG
```

### View Only Errors:
```bash
adb logcat | grep "❌"
```

### View Full Device Logs:
```bash
adb logcat -v threadtime
```

---

## ✨ Expected Final Behavior

1. User creates/joins room → logs `✅ Agora initialized successfully`
2. Other user joins same channel → logs `👤 User joined`
3. Both users hear each other when unmuted
4. Mic button toggles between green (unmuted) and red (muted)
5. When muted, no audio transmitted
6. When unmuted, audio transmits clearly
7. Leaving room → logs `🔴 Leaving channel`

---

**Status:** ✅ Ready for Testing

Last Updated: March 29, 2026

