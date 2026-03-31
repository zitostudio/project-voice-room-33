# 🎙️ AGORA VOICE IMPLEMENTATION - VISUAL GUIDE

## System Architecture

```
┌─────────────────────────────────────────────────────────────────┐
│                        ANDROID APP                              │
├─────────────────────────────────────────────────────────────────┤
│                                                                  │
│  ┌──────────────────────────────────────────────────────────┐  │
│  │                    RoomScreen (UI)                       │  │
│  │  ┌─────────────────────────────────────────────────┐   │  │
│  │  │ Room Header: Name, Description, Participants    │   │  │
│  │  └─────────────────────────────────────────────────┘   │  │
│  │  ┌─────────────────────────────────────────────────┐   │  │
│  │  │ Participant List (Avatars + Role Badges)        │   │  │
│  │  └─────────────────────────────────────────────────┘   │  │
│  │  ┌──────────────────┬──────────────────────────────┐   │  │
│  │  │  Leave Button    │  🎤 Mic Button (Green/Red)  │   │  │
│  │  │  (Red Border)    │  (Only for Broadcasters)    │   │  │
│  │  └──────────────────┴──────────────────────────────┘   │  │
│  └──────────────────────────────────────────────────────────┘  │
│                            ↕ State Management                   │
│  ┌──────────────────────────────────────────────────────────┐  │
│  │           RoomViewModel (Business Logic)                 │  │
│  │  • isMuted: StateFlow<Boolean>                          │  │
│  │  • participants: StateFlow<List<Participant>>           │  │
│  │  • room: StateFlow<Room?>                               │  │
│  │  • toggleMute(agoraManager)                             │  │
│  │  • joinRoom/leaveRoom                                   │  │
│  │  • changeParticipantRole                                │  │
│  └──────────────────────────────────────────────────────────┘  │
│                            ↕ Voice Control                      │
│  ┌──────────────────────────────────────────────────────────┐  │
│  │           AgoraManager (Voice Engine)                    │  │
│  │  • initialize() → RtcEngine creation                     │  │
│  │  • joinChannel() → Agora channel join                    │  │
│  │  • switchToSpeaker/Audience() → Role management          │  │
│  │  • muteMic() → Audio control                             │  │
│  │  • leaveChannel() → Proper cleanup                       │  │
│  │  • Error handling & Logging                              │  │
│  └──────────────────────────────────────────────────────────┘  │
│                                                                  │
└─────────────────────────────────────────────────────────────────┘
         ↓                              ↓
    ┌─────────────┐            ┌──────────────────┐
    │  Firebase   │            │  Agora RTC SDK   │
    │  Realtime   │            │  (Voice Engine)  │
    │  Database   │            │                  │
    │             │            │  • Audio I/O     │
    │ • Rooms     │            │  • Channel Mgmt  │
    │ • Users     │            │  • Audio Codec   │
    │ • Messages  │            │  • Mute/Unmute   │
    └─────────────┘            │  • Event Handle  │
                               │  • Error Mgmt    │
                               └──────────────────┘
```

---

## User Role Flow

```
┌─────────────────────────────────────────────────────────┐
│              USER JOINS ROOM                            │
│  Username + FirebaseAuth                                │
└─────────────┬───────────────────────────────────────────┘
              │
              ↓
    ┌─────────────────────┐
    │ Check User Role     │
    │ (from Firebase)     │
    └────┬────────┬───┬───┘
         │        │   │
    ┌────▼──┐ ┌──▼─┐ ┌─▼─────┐ ┌────────┐
    │ HOST  │ │ADMIN│ │SPEAKER│ │LISTENER│
    └────┬──┘ └──┬──┘ └─┬─────┘ └────┬───┘
         │       │      │           │
         └───────┴──────┴───────────┴──────┬────────────────┐
                                           │                │
                    ┌──────────────────────┤                │
                    │                      │                │
         ┌──────────▼──────────┐  ┌────────▼──────────────┐
         │ BROADCASTER ROLE    │  │  AUDIENCE ROLE       │
         │  ├─ joinChannel()   │  │  ├─ joinChannel()    │
         │  │   isSpeaker=true │  │  │   isSpeaker=false │
         │  │                  │  │  │                    │
         │  ├─ Mic Button: ON  │  │  ├─ Mic Button: OFF  │
         │  │   (🟢 Green)     │  │  │   (🔘 Hidden)     │
         │  │                  │  │  │                    │
         │  ├─ Can Unmute      │  │  ├─ Cannot Unmute    │
         │  │   Sends Audio    │  │  │   Receives Only    │
         │  │                  │  │  │                    │
         │  ├─ publishMic: ON  │  │  ├─ publishMic: OFF  │
         │  │   autoSub: ON    │  │  │   autoSub: ON     │
         │  │                  │  │  │                    │
         │  └──────────────────┘  └────────────────────────┘
         │                              │
         │  ┌─────────────┬────────────┘
         │  │             │
         ↓  ↓             ↓
    ┌──────────────┐  ┌──────────────┐
    │ BROADCAST    │  │   LISTEN     │
    │ Speaks →     │  │ Hears →      │
    │ Others hear  │  │ From others  │
    └──────────────┘  └──────────────┘
```

---

## Voice Data Flow

```
User A Speaks:
┌─────────────┐
│   Mic On    │ → Android Mic Input
└──────┬──────┘
       │
       ↓
┌──────────────────┐
│ Agora SDK        │
│ - Capture Audio  │ → Encode
│ - Compress       │
│ - Encrypt        │
└──────┬───────────┘
       │
       ↓
┌──────────────────────────┐
│ Network (WiFi/4G/5G)     │
│ Send to Agora Servers    │
└──────┬───────────────────┘
       │
       ↓ (Broadcast to all in room)
       │
       ├──────────────────────────────────┐
       │                                  │
       ↓                                  ↓
   User B Device                     User C Device
   ┌──────────────┐                  ┌──────────────┐
   │ Receive Audio│                  │ Receive Audio│
   │ - Decrypt    │                  │ - Decrypt    │
   │ - Decompress │                  │ - Decompress │
   │ - Decode     │                  │ - Decode     │
   └──────┬───────┘                  └──────┬───────┘
          │                                 │
          ↓                                 ↓
   ┌──────────────┐                  ┌──────────────┐
   │ Speaker Out  │                  │ Speaker Out  │
   │ 🔊 Hears B   │                  │ 🔊 Hears B   │
   └──────────────┘                  └──────────────┘

When User B Mutes:
┌──────────┐
│ Mic Muted│ → Audio stream stops
└──────┬───┘
       │
       ↓
   User A & C
   Stop hearing B
   (Audio stream empty)
```

---

## State Diagram

```
                    START
                     │
                     ↓
        ┌────────────────────────┐
        │  Room Permission       │
        │  Requested             │
        └────┬─────────────────┬──┘
             │ Denied          │ Granted
             │                 │
             ↓                 ↓
        ┌─────────┐     ┌──────────────────┐
        │ Show    │     │ Request Complete │
        │ Error   │     │ Agora Init       │
        │ Screen  │     └────┬─────────────┘
        │ Return  │          │
        │ Home    │          ↓
        └─────────┘    ┌──────────────────┐
                       │ Load Room Data   │
                       │ from Firebase    │
                       └────┬─────────────┘
                            │
                            ↓
                    ┌──────────────────┐
                    │ Join Agora       │
                    │ Channel          │
                    └────┬──────────┬───┘
                         │ Success  │ Failed
                         │          │
                         ↓          ↓
                    ┌────────┐  ┌──────────┐
                    │ READY  │  │ Log Error│
                    │        │  │ Retry    │
                    │ VOICE  │  └──────────┘
                    │ ACTIVE │
                    └────┬───┘
                         │
              ┌──────────┴──────────┐
              │                     │
         ┌──���─▼─────┐          ┌────▼──────┐
         │ User Mute│          │ Role      │
         │ Toggle   │          │ Change    │
         └────┬─────┘          └────┬──────┘
              │ Muted/Unmuted       │ Host→Listener
              │                     │
              └──────────┬──────────┘
                         │
                         ↓
                    ┌──────────────┐
                    │ State Update │
                    │ & Sync       │
                    └────┬─────────┘
                         │
              ┌──────────┴──────────┐
              │                     │
         ┌────▼─────┐          ┌────▼──────┐
         │ Firebase  │          │ Agora     │
         │ Update    │          │ Update    │
         └───────────┘          └───────────┘
                         │
              ┌──────────┴──────────┐
              │                     │
              └─────┬──────────┬────┘
                    │ Tap      │ Tap
                    │ Mute     │ Leave
                    │          │
              ┌─────▼──┐  ┌────▼──────────┐
              │ Update │  │ Leave Channel │
              │ UI     │  │ Leave Room    │
              └────────┘  │ Go to Home    │
                          └───────────────┘
```

---

## Mic Button States

```
┌─────────────────────────────────────────────────────────┐
│              MIC BUTTON STATE MACHINE                   │
└─────────────────────────────────────────────────────────┘

USER ROLE: BROADCASTER
    │
    ├─── Unmuted (Default) ──→ 🟢 GREEN BUTTON
    │    ├─ User is speaking
    │    ├─ Audio sent to all
    │    └─ Tap to mute
    │
    └─── Muted ─────────────→ 🔴 RED BUTTON
         ├─ User is silent
         ├─ No audio sent
         └─ Tap to unmute

USER ROLE: AUDIENCE/LISTENER
    │
    └─── Always Hidden ──────→ 🔘 NO BUTTON
         ├─ Cannot broadcast
         ├─ Can only listen
         └─ See other's buttons only

TRANSITIONS:
    🟢 GREEN ──[TAP]──→ 🔴 RED
    🔴 RED ───[TAP]──→ 🟢 GREEN
    
EFFECTS:
    When 🟢 → 🔴 (Tap to mute):
        • Local audio stops
        • Other users don't hear
        • UI changes to red
        • Log: "🔇 Mic MUTED"
    
    When 🔴 → 🟢 (Tap to unmute):
        • Local audio resumes
        • Other users hear again
        • UI changes to green
        • Log: "🔊 Mic UNMUTED"
```

---

## Message Flow Diagram

```
┌──────────────┐                          ┌──────────────┐
│  Device A    │                          │  Device B    │
│  (Broadcaster)                          │  (Any Role)  │
└──────┬───────┘                          └──────┬───────┘
       │                                         │
       │ User Joins Room                         │
       ├─────────────────────────────────────────┤
       │                                         │
       │ 1. Request Mic Permission               │
       │ ◄─────────────────────────────────────────
       │                                         │
       │ 2. Grant Permission                     │
       │ ────────────────────────────────────────►
       │                                         │
       │ 3. Init Agora                           │
       │ ────────────────────────────────────────►
       │                                         │
       │ 4. Join Channel                         │
       │ ────────────────────────────────────────►
       │                                         │
       │ 5. Channel Joined ✅                    │
       │ ◄─────────────────────────────────────────
       │                                         │
       │ 6. Load Participants                    │
       │ ────────────────────────────────────────►
       │                                         │
       │ 7. Participants List                    │
       │ ◄─────────────────────────────────────────
       │                                         │
       │ 8. User B Joins                         │
       │ ◄─────────────────────────────────────────
       │                                         │ (Joins same channel)
       │                                         │─────────────────────►
       │                                         │
       │ 9. Device A Speaks (Audio Stream)       │
       │ ────────────────────────────────────────→ 10. Device B Hears
       │                                         │    (Speaker Output)
       │                                         │
       │ 11. Device A Mutes (Tap Button)         │
       │ ────────────────────────────────────────→ 12. Device B Silence
       │                                         │     (No Audio)
       │                                         │
       │ 13. Leave Room (Tap Leave Button)       │
       │ ────────────────────────────────────────→ 14. Device B Sees
       │     (Leave Channel)                     │     One Less User
       │                                         │
       └─────────────────────────────────────────┘
```

---

## Agora Event Timeline

```
TIME      EVENT                           LOG OUTPUT
────────────────────────────────────────────────────────────
T0        Initialize RtcEngine            ✅ Agora initialized successfully
  │
  ├─ setChannelProfile()
  │
  ├─ enableAudio()
  │
  ├─ setAudioProfile()
  │
  └─ setDefaultAudioRoutetoSpeaker()
  
T1        Request Join Channel            🔵 Joining channel - name=room_123
          setClientRole(BROADCASTER)
          joinChannel(token=null, ...)
  │
  ├─ (Network delay)
  │
  └─ onJoinChannelSuccess()             ✅ joinChannel success
                                        ✅ Joined channel: room_123
  
T2        User B Joins Same Channel        👤 User joined: uid=XXXXX
  
T3        User A Speaks (Audio)            🔊 Mic toggled - muted=false
          Audio stream flows to B
  
T4        User A Mutes (Taps Button)       🔇 Mic toggled - muted=true
          Audio stream stops
  
T5        User B Leaves Channel            👤 User offline: uid=XXXXX
  
T6        User A Leaves Channel            🔴 Leaving channel
                                          ✅ Left channel successfully
  
T7        Cleanup                          🏁 Destroying Agora
                                          ✅ Agora destroyed
```

---

## Debug Log Color Legend

```
✅ GREEN CHECKMARK = Success / OK Status
   Example: ✅ Agora initialized successfully
   Meaning: Good, operation completed as expected
   Action: None needed, continue normal operation

🔵 BLUE CIRCLE = Information / Status Update  
   Example: 🔵 Joining channel - name=room_123
   Meaning: Informational, tracking progress
   Action: Note the details, wait for response

❌ RED X = Error / Problem Detected
   Example: ❌ Error initializing Agora: XXXXX
   Meaning: Something went wrong
   Action: Check error message, investigate cause

🔴 RED CIRCLE = Warning / Attention Needed
   Example: 🔴 Leaving channel
   Meaning: Important state change happening
   Action: Monitor for completion

👤 PERSON = User-Related Event
   Example: 👤 User joined: uid=XXXXX
   Meaning: Another user has joined or left
   Action: Update participant list

🎤 MICROPHONE = Broadcasting / Audio Send
   Example: 🎤 Switched to BROADCASTER role
   Meaning: User can now send audio
   Action: Show enabled mic button

👂 EAR = Listening / Audience Mode
   Example: 👂 Switched to AUDIENCE role
   Meaning: User can only listen
   Action: Hide mic button

🔊 SPEAKER = Volume / Audio Transmit
   Example: 🔊 Mic toggled - muted=false
   Meaning: Microphone is active/transmitting
   Action: Other users should hear

🔇 MUTED SPEAKER = Muted / Silent
   Example: 🔇 Mic toggled - muted=true
   Meaning: Microphone is muted/silent
   Action: Other users won't hear

🏁 FLAG = End / Completion
   Example: 🏁 Destroying Agora
   Meaning: Final shutdown operation
   Action: App cleanup complete
```

---

**Visual Guide Complete**
- ✅ System Architecture shown
- ✅ User flow documented
- ✅ Voice data path illustrated
- ✅ State machine explained
- ✅ Button states visualized
- ✅ Message flow charted
- ✅ Event timeline mapped
- ✅ Log legend provided

Ready for comprehensive testing! 🎉

