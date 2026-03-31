# 📋 ROLE SYSTEM - TECHNICAL DOCUMENTATION

**Date:** March 29, 2026  
**Version:** 1.0  
**Status:** ✅ Production Ready

---

## 📚 TABLE OF CONTENTS

1. [Role Overview](#role-overview)
2. [Role Constants](#role-constants)
3. [Helper Functions](#helper-functions)
4. [User Model](#user-model)
5. [Firebase Structure](#firebase-structure)
6. [Usage Examples](#usage-examples)
7. [Permission Matrix](#permission-matrix)

---

## 🎯 Role Overview

### Role Types

| Role | Description | Use Case | Admin? |
|------|-------------|----------|--------|
| **admin** | Full administrative access | Account: cleo18568@gmail.com | Yes |
| **user** | Regular user with basic access | Default for non-admin users | No |
| **participan** | User-equivalent with basic access | Same as user | No |
| **listener** | Legacy role, same as user | Backward compatibility | No |

### Role Hierarchy

```
ADMIN (Full Control)
│
├─ Create/Edit/Delete Rooms
├─ Manage Users
├─ Full Dashboard Access
│
└─ USER, PARTICIPAN, LISTENER (Limited Access)
   │
   ├─ Join Rooms
   ├─ Listen
   └─ No Management Features
```

---

## 🔑 Role Constants

### Location: UserManagementService.kt

```kotlin
object UserManagementService {
    const val ROLE_ADMIN = "admin"
    const val ROLE_USER = "user"
    const val ROLE_LISTENER = "listener"
    const val ROLE_PARTICIPAN = "participan"
}
```

### How to Use Constants

```kotlin
// Instead of hardcoded strings:
if (role == "admin") { }  // ❌ Not recommended

// Use constants:
if (role == UserManagementService.ROLE_ADMIN) { }  // ✅ Better
```

---

## 🛠️ Helper Functions

### 1. getRoleForEmail(email: String): String

**Purpose:** Determine role based on email address

```kotlin
fun getRoleForEmail(email: String): String {
    return if (email.equals(ADMIN_PRIMARY_EMAIL, ignoreCase = true)) {
        ROLE_ADMIN
    } else {
        ROLE_USER
    }
}
```

**Usage:**
```kotlin
val email = "user@example.com"
val role = UserManagementService.getRoleForEmail(email)
// Returns: "user"

val adminEmail = "cleo18568@gmail.com"
val adminRole = UserManagementService.getRoleForEmail(adminEmail)
// Returns: "admin"
```

### 2. isUserRole(role: String?): Boolean

**Purpose:** Check if role is user-level (not admin)

```kotlin
fun isUserRole(role: String?): Boolean {
    return role == ROLE_USER || 
           role == ROLE_LISTENER || 
           role == ROLE_PARTICIPAN
}
```

**Usage:**
```kotlin
if (UserManagementService.isUserRole(role)) {
    // Show user interface (not admin panel)
}

// Equivalent to:
if (role != ROLE_ADMIN) {
    // Same thing, but more expressive
}
```

### 3. getRoleDisplayName(role: String?): String

**Purpose:** Get human-readable role name

```kotlin
fun getRoleDisplayName(role: String?): String {
    return when (role) {
        ROLE_ADMIN -> "Admin"
        ROLE_USER -> "User"
        ROLE_LISTENER -> "Listener"
        ROLE_PARTICIPAN -> "Participan"
        else -> "User"
    }
}
```

**Usage:**
```kotlin
val role = "participan"
val displayName = UserManagementService.getRoleDisplayName(role)
println(displayName)  // Prints: "Participan"

// Perfect for UI labels
Text("Role: ${getRoleDisplayName(userRole)}")
```

### 4. updateUserRole(uid: String, newRole: String)

**Purpose:** Update user role in Firebase

```kotlin
fun updateUserRole(uid: String, newRole: String) {
    db.child(uid).child("role").setValue(newRole)
    db.child(uid).child("isAdmin").setValue(newRole == ROLE_ADMIN)
}
```

**Usage:**
```kotlin
// Change user to participan
UserManagementService.updateUserRole("user123", 
    UserManagementService.ROLE_PARTICIPAN
)

// Or to admin
UserManagementService.updateUserRole("user123", 
    UserManagementService.ROLE_ADMIN
)
```

---

## 👤 User Model

### Location: User.kt

```kotlin
data class User(
    val uid: String = "",
    val name: String = "",
    val photoUrl: String = "",
    val email: String = "",
    val role: String = "user",  // user, participan, or admin
    val isAdmin: Boolean = false
)
```

### Field Descriptions

| Field | Type | Purpose |
|-------|------|---------|
| uid | String | Firebase Auth UID |
| name | String | User's display name |
| photoUrl | String | Profile picture URL |
| email | String | User's email address |
| role | String | One of: admin, user, participan, listener |
| isAdmin | Boolean | Quick check: is user admin? |

### Creating User Objects

```kotlin
// Standard user
val user = User(
    uid = "abc123",
    name = "John Doe",
    email = "john@example.com",
    role = "user",
    isAdmin = false
)

// Participan user
val participan = User(
    uid = "def456",
    name = "Jane Doe",
    email = "jane@example.com",
    role = "participan",
    isAdmin = false
)

// Admin user
val admin = User(
    uid = "ghi789",
    name = "Admin User",
    email = "cleo18568@gmail.com",
    role = "admin",
    isAdmin = true
)
```

---

## 🔥 Firebase Structure

### users Collection

```json
users/
├── user123/
│   ├── uid: "user123"
│   ├── name: "John Doe"
│   ├── email: "john@example.com"
│   ├── photoUrl: "https://..."
│   ├── role: "user"
│   └── isAdmin: false
│
├── user456/
│   ├── uid: "user456"
│   ├── name: "Jane Smith"
│   ├── email: "jane@example.com"
│   ├── photoUrl: "https://..."
│   ├── role: "participan"
│   └── isAdmin: false
│
└── admin001/
    ├── uid: "admin001"
    ├── name: "Admin"
    ├── email: "cleo18568@gmail.com"
    ├── photoUrl: "https://..."
    ├── role: "admin"
    └── isAdmin: true
```

---

## 💡 Usage Examples

### Example 1: Determine User Type After Login

```kotlin
val email = firebaseUser.email!!
val role = UserManagementService.getRoleForEmail(email)

when (role) {
    UserManagementService.ROLE_ADMIN -> {
        // Show admin dashboard
        navigateToAdminScreen()
    }
    UserManagementService.ROLE_PARTICIPAN -> {
        // Show regular user interface
        navigateToUserScreen()
    }
    else -> {
        // Default user interface
        navigateToUserScreen()
    }
}
```

### Example 2: Display Role in UI

```kotlin
@Composable
fun UserProfileHeader(role: String?) {
    val displayName = UserManagementService.getRoleDisplayName(role)
    
    Row {
        Text("Profile")
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            displayName,
            modifier = Modifier.background(Color.Blue),
            color = Color.White
        )
    }
}

// Output: "Profile Admin" or "Profile Participan"
```

### Example 3: Conditional Features Based on Role

```kotlin
@Composable
fun HomeContent(role: String?) {
    Column {
        if (UserManagementService.isUserRole(role)) {
            // Show regular user content
            JoinRoomsSection()
        }
        
        if (role == UserManagementService.ROLE_ADMIN) {
            // Show admin-only features
            CreateRoomButton()
            ManageUsersSection()
            AnalyticsDashboard()
        }
    }
}
```

### Example 4: Update User Role

```kotlin
fun promoteUserToAdmin(uid: String) {
    UserManagementService.updateUserRole(
        uid, 
        UserManagementService.ROLE_ADMIN
    )
}

fun changeToParticipan(uid: String) {
    UserManagementService.updateUserRole(
        uid,
        UserManagementService.ROLE_PARTICIPAN
    )
}
```

---

## 📊 Permission Matrix

### Feature Access by Role

```
Feature                    | Admin | User | Participan | Listener
───────────────────────────┼───────┼──────┼────────────┼──────────
Login                      |  ✅   |  ✅  |     ✅     |    ✅
View Profile               |  ✅   |  ✅  |     ✅     |    ✅
Join Room                  |  ✅   |  ✅  |     ✅     |    ✅
Listen in Room             |  ✅   |  ✅  |     ✅     |    ✅
Create Room                |  ✅   |  ❌  |     ❌     |    ❌
Edit Room Details          |  ✅   |  ❌  |     ❌     |    ❌
Delete Room                |  ✅   |  ❌  |     ❌     |    ❌
View User List             |  ✅   |  ❌  |     ❌     |    ❌
Change User Role           |  ✅   |  ❌  |     ❌     |    ❌
View Analytics             |  ✅   |  ❌  |     ❌     |    ❌
Access Admin Panel         |  ✅   |  ❌  |     ❌     |    ❌
```

---

## 🚀 Best Practices

### ✅ DO:
- Use constants instead of hardcoded strings
- Use `isUserRole()` for permission checks
- Use `getRoleDisplayName()` for UI labels
- Update role via `updateUserRole()` function

### ❌ DON'T:
- Hardcode role values like "admin", "user"
- Compare role directly without checking
- Trust client-side role verification for sensitive operations
- Store role in local storage without verification

---

## 🔐 Security Notes

1. **Role Verification**: Always verify role on server/Firebase before allowing admin actions
2. **Email Verification**: Admin role is tied to specific email - verify email is confirmed
3. **Client-Side**: Role in app is for UI/UX - always verify on backend
4. **Updates**: Use Firebase Rules to restrict who can update roles

### Firebase Rules Example:
```
"users": {
  ".read": "auth != null",
  ".write": "root.child('users').child(auth.uid).child('isAdmin').val() == true"
}
```

---

## 📝 Summary

✅ 4 roles supported: admin, user, participan, listener  
✅ Constants defined for type safety  
✅ Helper functions for common operations  
✅ Firebase integration ready  
✅ Production ready  

**Status:** ✅ **COMPLETE & DOCUMENTED**

