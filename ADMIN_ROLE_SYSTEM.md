# Admin Role System Documentation

## Overview
This document explains how the admin role system works in Voice Room 33 and how it's synchronized with Firebase Realtime Database.

## Admin Configuration

### Primary Admin Email
```kotlin
// File: app/src/main/java/com/voice33/app/data/service/UserManagementService.kt
private const val ADMIN_PRIMARY_EMAIL = "cleo18568@gmail.com"
```

The primary admin email is hardcoded in the `UserManagementService` singleton object. Currently, **cleo18568@gmail.com** is configured as the primary admin.

## How It Works

### 1. User Login Flow
When a user logs in via Google Sign-In:

1. **Authentication**: Firebase Auth authenticates the user
2. **Email Extraction**: User's email is extracted from their Google account
3. **Role Determination**: `UserManagementService.getRoleForEmail()` checks if the email matches the admin primary email
4. **Firebase Sync**: User data is saved to Firebase with the appropriate role:
   - Email: `cleo18568@gmail.com` → Role: `"admin"` (isAdmin: true)
   - Other emails → Role: `"listener"` (isAdmin: false)

### 2. Firebase Database Structure
Users are stored in Firebase Realtime Database under `/users` path:

```
users/
  {uid}/
    uid: "firebase_uid"
    name: "User Display Name"
    email: "user@gmail.com"
    photoUrl: "https://..."
    role: "admin" | "listener"
    isAdmin: true | false
```

### 3. Code Flow

#### LoginViewModel.kt
```kotlin
private fun saveUserToDatabase(uid: String, name: String, photoUrl: String, email: String) {
    val userRef = db.child(uid)
    userRef.get().addOnSuccessListener { snapshot ->
        if (!snapshot.exists()) {
            // New user: save with role determined by email
            UserManagementService.saveUserWithRole(uid, name, photoUrl, email)
        } else {
            // Existing user: update role if needed
            val role = UserManagementService.getRoleForEmail(email)
            if (role == "admin") {
                UserManagementService.updateUserRole(uid, "admin")
            }
        }
        _uiState.value = LoginState.Success
    }
}
```

#### HomeViewModel.kt
```kotlin
private fun loadUserRole() {
    val uid = auth.currentUser?.uid ?: return
    val email = auth.currentUser?.email ?: ""
    _currentUserEmail.value = email
    
    userRef.child(uid).get().addOnSuccessListener { snapshot ->
        val role = snapshot.child("role").getValue(String::class.java) ?: "listener"
        val isAdminFromDb = snapshot.child("isAdmin").getValue(Boolean::class.java) ?: false
        
        _userRole.value = role
        _isAdmin.value = isAdminFromDb
    }
}
```

#### HomeScreen.kt
```kotlin
// Admin badge displayed in header when isAdmin is true
if (isAdmin) {
    Surface(
        modifier = Modifier
            .background(Color(0xFF6366F1), RoundedCornerShape(6.dp))
            .padding(8.dp, 4.dp),
        color = Color(0xFF6366F1)
    ) {
        Text("👑 Admin", style = MaterialTheme.typography.labelSmall, color = Color.White)
    }
}

// Admin-only "Create New Room" button
if (isAdmin) {
    Button(onClick = onCreateRoom, /* ... */) {
        Icon(Icons.Filled.Add, /* ... */)
        Text("Create New Room")
    }
}
```

## User Model

The `User` data class now includes email and isAdmin fields:

```kotlin
data class User(
    val uid: String = "",
    val name: String = "",
    val photoUrl: String = "",
    val email: String = "",
    val role: String = "listener",
    val isAdmin: Boolean = false
)
```

## UserManagementService API

### Functions

#### `getRoleForEmail(email: String): String`
- **Purpose**: Determine the role for a given email
- **Returns**: `"admin"` for primary admin email, `"listener"` for others
- **Example**:
  ```kotlin
  val role = UserManagementService.getRoleForEmail("cleo18568@gmail.com")
  // Returns: "admin"
  ```

#### `saveUserWithRole(uid: String, name: String, photoUrl: String, email: String)`
- **Purpose**: Save a new user with the appropriate role to Firebase
- **Automatically**:
  - Calls `getRoleForEmail()` to determine role
  - Creates User object with role and isAdmin flag
  - Saves to Firebase at `/users/{uid}`

#### `updateUserRole(uid: String, newRole: String)`
- **Purpose**: Update a user's role in Firebase
- **Updates both**: `role` field and `isAdmin` boolean flag

#### `isAdminEmail(email: String): Boolean`
- **Purpose**: Check if an email is the primary admin email
- **Returns**: true if email matches primary admin email (case-insensitive)

#### `getAdminPrimaryEmail(): String`
- **Purpose**: Get the primary admin email address
- **Returns**: The configured admin email (`"cleo18568@gmail.com"`)

## Changing the Admin Email

To change the primary admin email, modify the constant in `UserManagementService.kt`:

```kotlin
// Before
private const val ADMIN_PRIMARY_EMAIL = "cleo18568@gmail.com"

// After (example)
private const val ADMIN_PRIMARY_EMAIL = "newemail@gmail.com"
```

**Important Notes**:
1. After changing the email, rebuild and redeploy the app
2. Existing users' roles in Firebase will not automatically change
3. New logins with the new admin email will receive admin role
4. Consider creating a migration script to update existing admin users if needed

## Firebase Synchronization

### Real-time Sync Flow

1. **Login**: User authenticates with Google → LoginViewModel saves user to Firebase
2. **Database Update**: Firebase `/users/{uid}` is updated with user data
3. **HomeScreen Init**: HomeViewModel loads user data from Firebase
4. **Live Updates**: Firebase listeners monitor role changes in real-time

### Data Consistency

- The app trusts Firebase as the source of truth for user roles
- UI controls are derived from the `isAdmin` state from Firebase
- Role changes in Firebase will be reflected in the UI after the app reloads user data

## Testing the Admin System

1. **Login with Admin Email**: 
   - Sign in with `cleo18568@gmail.com`
   - Should see "👑 Admin" badge in header
   - Should see "Create New Room" button

2. **Login with Non-Admin Email**:
   - Sign in with another Gmail account
   - Should NOT see admin badge
   - Should NOT see "Create New Room" button

3. **Firebase Verification**:
   - Open Firebase Realtime Database Console
   - Navigate to `/users/{uid}`
   - Verify `isAdmin: true` for admin users
   - Verify `isAdmin: false` for non-admin users

## Files Modified

1. **app/src/main/java/com/voice33/app/data/model/User.kt**
   - Added `email` and `isAdmin` fields

2. **app/src/main/java/com/voice33/app/data/service/UserManagementService.kt** (NEW)
   - Centralized admin role management service

3. **app/src/main/java/com/voice33/app/ui/login/LoginViewModel.kt**
   - Integrated `UserManagementService` for role assignment

4. **app/src/main/java/com/voice33/app/ui/home/HomeViewModel.kt**
   - Added `isAdmin` and `currentUserEmail` state flows
   - Updated role loading to fetch from Firebase

5. **app/src/main/java/com/voice33/app/ui/home/HomeScreen.kt**
   - Updated to use `isAdmin` state instead of role string
   - Added admin badge display
   - Added conditional "Create New Room" button for admins only

## Future Enhancements

1. **Multiple Admins**: Create admin list instead of single email
2. **Role Management UI**: Admin panel to promote/demote users
3. **Audit Logs**: Track admin actions and role changes
4. **Permission System**: Fine-grained permissions beyond just "admin"
5. **Email Verification**: Ensure email ownership before granting admin role

