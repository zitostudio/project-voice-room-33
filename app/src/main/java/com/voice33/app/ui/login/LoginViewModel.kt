package com.voice33.app.ui.login

import androidx.lifecycle.ViewModel
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.database.FirebaseDatabase
import com.voice33.app.data.service.UserManagementService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

class LoginViewModel : ViewModel() {
    private val auth = FirebaseAuth.getInstance()
    private val db = FirebaseDatabase.getInstance().getReference("users")

    private val _uiState = MutableStateFlow<LoginState>(LoginState.Idle)
    val uiState = _uiState.asStateFlow()

    fun handleSignInResult(idToken: String) {
        _uiState.value = LoginState.Loading
        val credential = GoogleAuthProvider.getCredential(idToken, null)
        
        auth.signInWithCredential(credential)
            .addOnSuccessListener { result ->
                val user = result.user
                if (user != null) {
                    saveUserToDatabase(
                        user.uid, 
                        user.displayName ?: "", 
                        user.photoUrl.toString(),
                        user.email ?: ""
                    )
                }
            }
            .addOnFailureListener {
                _uiState.value = LoginState.Error(it.message ?: "Login Gagal")
            }
    }

    private fun saveUserToDatabase(uid: String, name: String, photoUrl: String, email: String) {
        val userRef = db.child(uid)
        userRef.get().addOnSuccessListener { snapshot ->
            val existingRole = snapshot.child("role").getValue(String::class.java)
            val existingIsAdmin = snapshot.child("isAdmin").getValue(Boolean::class.java) ?: false
            val normalizedRole = UserManagementService.normalizeGlobalRole(
                role = existingRole,
                email = email,
                isAdmin = existingIsAdmin
            )

            val updates = mapOf(
                "uid" to uid,
                "name" to name,
                "photoUrl" to photoUrl,
                "email" to email,
                "role" to normalizedRole,
                "isAdmin" to (normalizedRole == UserManagementService.ROLE_ADMIN)
            )

            userRef.updateChildren(updates)
                .addOnSuccessListener {
                    _uiState.value = LoginState.Success
                }
                .addOnFailureListener {
                    _uiState.value = LoginState.Error(it.message ?: "Gagal menyimpan data user")
                }
        }.addOnFailureListener {
            _uiState.value = LoginState.Error(it.message ?: "Gagal membaca data user")
        }
    }

    fun setError(message: String) {
        _uiState.value = LoginState.Error(message)
    }
}

sealed class LoginState {
    object Idle : LoginState()
    object Loading : LoginState()
    object Success : LoginState()
    data class Error(val message: String) : LoginState()
}
