# Admin Role System - Visual Architecture Diagram

## System Overview Diagram

```
╔════════════════════════════════════════════════════════════════════════════╗
║                      VOICE ROOM 33 ADMIN SYSTEM                           ║
╚════════════════════════════════════════════════════════════════════════════╝

┌─────────────────────────────────────────────────────────────────────────────┐
│                           USER LOGIN FLOW                                   │
├─────────────────────────────────────────────────────────────────────────────┤
│                                                                              │
│  ┌──────────────────┐                                                       │
│  │  Google Sign-In  │                                                       │
│  └────────┬─────────┘                                                       │
│           │                                                                 │
│           ▼                                                                 │
│  ┌──────────────────────────────┐                                           │
│  │ Extract User Information:    │                                           │
│  │ - UID: abc123def456          │                                           │
│  │ - Name: Cleo                 │                                           │
│  │ - Email: cleo18568@gmail.com │                                           │
│  │ - PhotoUrl: https://...      │                                           │
│  └────────┬─────────────────────┘                                           │
│           │                                                                 │
│           ▼                                                                 │
│  ┌──────────────────────────────────────────────────────────┐               │
│  │  LoginViewModel.handleSignInResult()                     │               │
│  │  └─→ saveUserToDatabase(uid, name, photoUrl, email)     │               │
│  └────────┬───────────────────────────────────────────────┬─┘               │
│           │                                               │                  │
│           ▼                                               │                  │
│  ┌────────────────────────────────────────────────────┐   │                  │
│  │ UserManagementService.saveUserWithRole()           │   │                  │
│  │ ┌─────────────────────────────────────────────────┐│   │                  │
│  │ │ Check Email Against:                            ││   │                  │
│  │ │ ADMIN_PRIMARY_EMAIL = "cleo18568@gmail.com"     ││   │                  │
│  │ └─────────────────────────────────────────────────┘│   │                  │
│  │                                                     │   │                  │
│  │ ┌──────────────────┬──────────────────────────────┐│   │                  │
│  │ │ Match?           │ Yes → Role = "admin"        ││   │                  │
│  │ │                  │        isAdmin = true       ││   │                  │
│  │ │ No Match?        │        ↓                    ││   │                  │
│  │ │                  │ Create User object          ││   │                  │
│  │ └──────────────────┴──────────────────────────────┘│   │                  │
│  └────────┬───────────────────────────────────────────┘   │                  │
│           │                                               │                  │
│           ▼                                               │                  │
│  ┌────────────────────────────────────────────────────┐   │                  │
│  │ Firebase Realtime Database                         │   │                  │
│  │ ┌─────────────────────────────────────────────────┐│   │                  │
│  │ │ /users/abc123def456:                            ││   │                  │
│  │ │ {                                               ││   │                  │
│  │ │   "uid": "abc123def456",                        ││   │                  │
│  │ │   "name": "Cleo",                               ││   │                  │
│  │ │   "email": "cleo18568@gmail.com",               ││   │                  │
│  │ │   "photoUrl": "https://...",                    ││   │                  │
│  │ │   "role": "admin",                              ││   │                  │
│  │ │   "isAdmin": true                               ││   │                  │
│  │ │ }                                               ││   │                  │
│  │ └─────────────────────────────────────────────────┘│   │                  │
│  └────────┬───────────────────────────────────────────┘   │                  │
│           │                                               │                  │
│           ▼                                               │                  │
│  ┌────────────────────────────────────┐                   │                  │
│  │ LoginState.Success                 │◄──────────────────┘                  │
│  └────────┬─────────────────────────────┘                                    │
│           │                                                                 │
│           ▼                                                                 │
│  ┌────────────────────────────┐                                             │
│  │ Navigate to HomeScreen     │                                             │
│  └────────┬───────────────────┘                                             │
│           │                                                                 │
│           ▼                                                                 │
│  ┌────────────────────────────────────────────────────┐                     │
│  │ HomeViewModel.loadUserRole()                       │                     │
│  │ └─→ Fetch from Firebase /users/{uid}              │                     │
│  │     ├─→ role = "admin"                            │                     │
│  │     ├─→ isAdmin = true                            │                     │
│  │     └─→ Update StateFlows                         │                     │
│  └────────┬───────────────────────────────────────────┘                     │
│           │                                                                 │
│           ▼                                                                 │
│  ┌────────────────────────────────────────────────────┐                     │
│  │ HomeScreen UI Rendering                           │                     │
│  │ ┌────────────────────────────────────────────────┐│                     │
│  │ │ if (isAdmin) {                                 ││                     │
│  │ │   Show "👑 Admin" Badge                        ││                     │
│  │ │   Show Email: "cleo18568@gmail.com"            ││                     │
│  │ │   Show "Create New Room" Button                ││                     │
│  │ │ }                                              ││                     │
│  │ └────────────────────────────────────────────────┘│                     │
│  └────────────────────────────────────────────────────┘                     │
│                                                                              │
└─────────────────────────────────────────────────────────────────────────────┘
```

---

## Component Interaction Diagram

```
┌───────────────────────────────────────────────────────────────────────┐
│                    USER AUTHENTICATION LAYER                          │
├───────────────────────────────────────────────────────────────────────┤
│                                                                       │
│         ┌─────────────────────────────────────────────┐             │
│         │  Google Sign-In (Firebase Auth)             │             │
│         │  - Provides: idToken, email, name, photo   │             │
│         └─────────────────┬───────────────────────────┘             │
│                           │                                         │
│                           ▼                                         │
│         ┌─────────────────────────────────────────────┐             │
│         │  LoginScreen                                │             │
│         │  - Handles sign-in flow                    │             │
│         │  - Launches Google Sign-In                 │             │
│         └─────────────────┬───────────────────────────┘             │
│                           │                                         │
│                           ▼                                         │
│         ┌─────────────────────────────────────────────┐             │
│         │  LoginViewModel                            │             │
│         │  - handleSignInResult(idToken)             │             │
│         │  - saveUserToDatabase()                    │             │
│         └─────────────────┬───────────────────────────┘             │
│                           │                                         │
└───────────────────────────┼─────────────────────────────────────────┘
                            │
                            ▼
┌───────────────────────────────────────────────────────────────────────┐
│                     ROLE MANAGEMENT LAYER                             │
├───────────────────────────────────────────────────────────────────────┤
│                                                                       │
│         ┌─────────────────────────────────────────────┐             │
│         │  UserManagementService (Singleton)          │             │
│         │  ┌───────────────────────────────────────┐│             │
│         │  │ ADMIN_PRIMARY_EMAIL =                 ││             │
│         │  │ "cleo18568@gmail.com"                 ││             │
│         │  └───────────────────────────────────────┘│             │
│         │  ┌───────────────────────────────────────┐│             │
│         │  │ getRoleForEmail(email): String        ││             │
│         │  │ saveUserWithRole(...)                 ││             │
│         │  │ updateUserRole(...)                   ││             │
│         │  │ isAdminEmail(email): Boolean          ││             │
│         │  │ getAdminPrimaryEmail(): String        ││             │
│         │  └───────────────────────────────────────┘│             │
│         └─────────────────┬───────────────────────────┘             │
│                           │                                         │
└───────────────────────────┼─────────────────────────────────────────┘
                            │
                            ▼
┌───────────────────────────────────────────────────────────────────────┐
│                     DATA PERSISTENCE LAYER                            │
├───────────────────────────────────────────────────────────────────────┤
│                                                                       │
│         ┌─────────────────────────────────────────────┐             │
│         │  Firebase Realtime Database                │             │
│         │  ┌───────────────────────────────────────┐│             │
│         │  │ /users/{uid}:                         ││             │
│         │  │ - uid: String                         ││             │
│         │  │ - name: String                        ││             │
│         │  │ - email: String                       ││             │
│         │  │ - photoUrl: String                    ││             │
│         │  │ - role: String (admin/listener)       ││             │
│         │  │ - isAdmin: Boolean                    ││             │
│         │  └───────────────────────────────────────┘│             │
│         └─────────────────┬───────────────────────────┘             │
│                           │                                         │
└───────────────────────────┼─────────────────────────────────────────┘
                            │
                            ▼
┌───────────────────────────────────────────────────────────────────────┐
│                    VIEW MODEL LAYER                                   │
├───────────────────────────────────────────────────────────────────────┤
│                                                                       │
│         ┌─────────────────────────────────────────────┐             │
│         │  HomeViewModel                             │             │
│         │  ┌───────────────────────────────────────┐│             │
│         │  │ _isAdmin: MutableStateFlow<Boolean>  ││             │
│         │  │ _userRole: MutableStateFlow<String>  ││             │
│         │  │ _currentUserEmail: MutableStateFlow  ││             │
│         │  │                                       ││             │
│         │  │ loadUserRole(): Unit                 ││             │
│         │  │ loadRooms(): Unit                    ││             │
│         │  │ createRoom(): Unit                   ││             │
│         │  └───────────────────────────────────────┘│             │
│         └─────────────────┬───────────────────────────┘             │
│                           │                                         │
└───────────────────────────┼─────────────────────────────────────────┘
                            │
                            ▼
┌───────────────────────────────────────────────────────────────────────┐
│                     UI PRESENTATION LAYER                             │
├───────────────────────────────────────────────────────────────────────┤
│                                                                       │
│         ┌─────────────────────────────────────────────┐             │
│         │  HomeScreen (Composable)                    │             │
│         │  ┌───────────────────────────────────────┐│             │
│         │  │ Header Section:                       ││             │
│         │  │ - App Title: "Voice Room 33"          ││             │
│         │  │ - Greeting: Welcome message           ││             │
│         │  │ - Admin Badge (if isAdmin)            ││             │
│         │  │ - Email Display (if isAdmin)          ││             │
│         │  └───────────────────────────────────────┘│             │
│         │  ┌───────────────────────────────────────┐│             │
│         │  │ Action Section:                       ││             │
│         │  │ - Create Room Button (Admin only)     ││             │
│         │  │ - Logout Button                       ││             │
│         │  └───────────────────────────────────────┘│             │
│         │  ┌───────────────────────────────────────┐│             │
│         │  │ Content Section:                      ││             │
│         │  │ - Available Rooms List                ││             │
│         │  │ - Empty State Message                 ││             │
│         │  └───────────────────────────────────────┘│             │
│         └─────────────────────────────────────────────┘             │
│                                                                       │
└───────────────────────────────────────────────────────────────────────┘
```

---

## State Management Flow

```
┌──────────────────────────────────────────────────────────────────┐
│                  STATE MANAGEMENT FLOW                           │
└──────────────────────────────────────────────────────────────────┘

LoginViewModel
├─ _uiState: MutableStateFlow<LoginState>
│  ├─ Idle (initial)
│  ├─ Loading (during sign-in)
│  ├─ Success (sign-in complete)
│  └─ Error (sign-in failed)
│
└─ Triggers: saveUserToDatabase()
   └─ Calls: UserManagementService.saveUserWithRole(uid, name, photoUrl, email)
      └─ Saves to Firebase: /users/{uid}
         └─ Triggers: HomeScreen Navigation

HomeViewModel
├─ _rooms: MutableStateFlow<List<Room>>
│  └─ Loaded from: Firebase /rooms
│     └─ Real-time listener updates UI
│
├─ _userRole: MutableStateFlow<String>
│  └─ Value: "admin" or "listener"
│     └─ From: Firebase /users/{uid}/role
│
├─ _isAdmin: MutableStateFlow<Boolean>
│  └─ Value: true/false
│     └─ From: Firebase /users/{uid}/isAdmin
│
├─ _currentUserEmail: MutableStateFlow<String>
│  └─ Value: "cleo18568@gmail.com" (for admin)
│     └─ From: FirebaseAuth.currentUser?.email
│
└─ Triggers:
   ├─ UI Rendering in HomeScreen
   ├─ Admin Badge Display (if isAdmin = true)
   ├─ Create Room Button Visibility (if isAdmin = true)
   └─ Email Display in Header (if isAdmin = true)

HomeScreen
├─ Collects StateFlow values
├─ Renders UI based on state
└─ Triggers actions:
   ├─ onCreateRoom (if admin)
   ├─ onRoomClick (all users)
   └─ onLogout (all users)
```

---

## Role Determination Logic

```
┌─────────────────────────────────────────────────────────────────┐
│           ROLE DETERMINATION ALGORITHM                          │
└─────────────────────────────────────────────────────────────────┘

INPUT: User Email from Google Sign-In
  │
  ▼
┌─────────────────────────────────────────────────────────────────┐
│ UserManagementService.getRoleForEmail(email: String)            │
└─────────────────────────────────────────────────────────────────┘
  │
  ├─ ADMIN_PRIMARY_EMAIL = "cleo18568@gmail.com"
  │
  ▼
  ┌─────────────────────────────────────────────┐
  │ Check: email.equals(ADMIN_PRIMARY_EMAIL,    │
  │         ignoreCase = true)                  │
  └─────────────────────────────────────────────┘
  │
  ├─ YES ──────────────────────────────┐
  │                                    │
  ▼                                    ▼
┌─────────────┐                   ┌──────────────┐
│ role =      │                   │ role =       │
│ "admin"     │                   │ "listener"   │
│ isAdmin =   │                   │ isAdmin =    │
│ true        │                   │ false        │
└─────────────┘                   └──────────────┘
  │                                    │
  │ Email matches?                     │ Email doesn't match?
  │ "cleo18568@gmail.com"              │ "john@gmail.com"
  │ "CLEO18568@GMAIL.COM"              │ "user123@gmail.com"
  │ "Cleo18568@Gmail.Com"              │ "admin@other.com"
  │ (case-insensitive)                 │
  │
  └────────────────────┬───────────────┘
                       │
                       ▼
            ┌─────────────────────┐
            │ Save User to        │
            │ Firebase /users/{uid}
            │ with role & isAdmin │
            └─────────────────────┘
```

---

## Admin Feature Visibility

```
┌────────────────────────────────────────────────────────────┐
│           ADMIN FEATURE VISIBILITY LOGIC                   │
└────────────────────────────────────────────────────────────┘

UI Component          │ Admin (isAdmin=true) │ User (isAdmin=false)
──────────────────────┼──────────────────────┼────────────────────
👑 Admin Badge        │ ✓ VISIBLE            │ ✗ HIDDEN
Email in Header       │ ✓ VISIBLE            │ ✗ HIDDEN
Create Room Button    │ ✓ VISIBLE            │ ✗ HIDDEN
Room List             │ ✓ VISIBLE            │ ✓ VISIBLE
Available Rooms Text  │ ✓ VISIBLE            │ ✓ VISIBLE
Logout Button         │ ✓ VISIBLE            │ ✓ VISIBLE
Room Cards            │ ✓ VISIBLE            │ ✓ VISIBLE
Empty State Message   │ ✓ VISIBLE (if empty) │ ✓ VISIBLE (if empty)

┌─────────────────────────────────────────────────────────────┐
│ if (isAdmin) {                                              │
│   ┌───────────────────────────────────────────────────────┐ │
│   │ Surface {                                             │ │
│   │   Text("👑 Admin")  // Admin Badge                   │ │
│   │ }                                                     │ │
│   │ Text("Email: cleo18568@gmail.com")  // Email Display │ │
│   │ Button(onClick = onCreateRoom) {  // Create Button   │ │
│   │   Icon(Icons.Filled.Add)                             │ │
│   │   Text("Create New Room")                            │ │
│   │ }                                                     │ │
│   └───────────────────────────────────────────────────────┘ │
│ } else {                                                    │
│   ┌───────────────────────────────────────────────────────┐ │
│   │ // No admin features shown                           │ │
│   │ // Regular user UI only                              │ │
│   └───────────────────────────────────────────────────────┘ │
│ }                                                           │
└─────────────────────────────────────────────────────────────┘
```

---

## Firebase Database Synchronization

```
┌──────────────────────────────────────────────────────────────────┐
│         FIREBASE REALTIME DATABASE SYNC FLOW                     │
└──────────────────────────────────────────────────────────────────┘

┌─────────────────────────────────────────────────────────────────┐
│ App (Client Side)                                               │
├─────────────────────────────────────────────────────────────────┤
│                                                                 │
│ 1. LoginViewModel                                               │
│    saveUserToDatabase(uid, name, photoUrl, email)              │
│    └─ Create User object                                        │
│       ├─ role = "admin"                                         │
│       └─ isAdmin = true                                         │
│                                                                 │
│ 2. Firebase SDK                                                 │
│    db.child(uid).setValue(user)                                │
│    └─ Upload to server                                          │
│                                                                 │
└────────────────────────┬────────────────────────────────────────┘
                         │ Network Request
                         │ (HTTPS)
                         ▼
┌─────────────────────────────────────────────────────────────────┐
│ Firebase Realtime Database (Server Side)                        │
├─────────────────────────────────────────────────────────────────┤
│                                                                 │
│ /users/abc123def456                                             │
│ {                                                               │
│   "uid": "abc123def456",                                        │
│   "name": "Cleo",                                               │
│   "email": "cleo18568@gmail.com",                              │
│   "photoUrl": "https://...",                                   │
│   "role": "admin",                                              │
│   "isAdmin": true                                               │
│ }                                                               │
│                                                                 │
│ [Data persisted & listeners triggered]                          │
│                                                                 │
└────────────────────────┬────────────────────────────────────────┘
                         │ Real-time Event
                         │
                         ▼
┌─────────────────────────────────────────────────────────────────┐
│ App (Listener Side)                                             │
├─────────────────────────────────────────────────────────────────┤
│                                                                 │
│ 3. HomeViewModel                                                │
│    loadUserRole()                                               │
│    └─ Firebase listener triggered                               │
│       ├─ Load role = "admin"                                    │
│       ├─ Load isAdmin = true                                    │
│       └─ Update StateFlows                                      │
│                                                                 │
│ 4. HomeScreen                                                   │
│    Collect StateFlow values                                     │
│    └─ Recompose UI                                              │
│       ├─ Show "👑 Admin" Badge                                  │
│       ├─ Show Email                                             │
│       ├─ Show Create Room Button                                │
│       └─ All features visible                                   │
│                                                                 │
└─────────────────────────────────────────────────────────────────┘
```

---

## Summary

This architecture ensures:
- ✅ Clean separation of concerns
- ✅ Real-time synchronization with Firebase
- ✅ Reactive UI updates via StateFlow
- ✅ Single source of truth (Firebase)
- ✅ Easy maintenance and scalability
- ✅ Type-safe Kotlin implementation

