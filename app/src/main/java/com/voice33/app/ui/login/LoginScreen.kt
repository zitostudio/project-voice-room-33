package com.voice33.app.ui.login

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException
import com.voice33.app.ui.theme.DarkBg1
import com.voice33.app.ui.theme.DarkBg2
import com.voice33.app.ui.theme.DarkBg3
import com.voice33.app.ui.theme.PrimaryIndigo
import com.voice33.app.ui.theme.TextPrimary

@Composable
fun LoginScreen(
    onLoginSuccess: () -> Unit
) {
    val context = LocalContext.current
    val screenWidthDp = LocalConfiguration.current.screenWidthDp
    val isTablet = screenWidthDp >= 600
    val isCompact = screenWidthDp < 360
    val horizontalPadding = when {
        screenWidthDp >= 840 -> 24.dp
        isTablet -> 20.dp
        else -> 16.dp
    }
    val titleSize = when {
        isTablet -> 40.sp
        isCompact -> 30.sp
        else -> 36.sp
    }
    val actionWidth = if (isTablet) 420.dp else 360.dp
    val logoContainerSize = when {
        isTablet -> 74.dp
        isCompact -> 58.dp
        else -> 66.dp
    }
    val logoIconSize = when {
        isTablet -> 36.dp
        isCompact -> 28.dp
        else -> 32.dp
    }
    val viewModel: LoginViewModel = viewModel()

    val uiState by viewModel.uiState.collectAsState()

    val googleSignInLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val task = GoogleSignIn.getSignedInAccountFromIntent(result.data)
        try {
            val account = task.getResult(ApiException::class.java)
            account?.idToken?.let { idToken ->
                viewModel.handleSignInResult(idToken)
            }
        } catch (e: ApiException) {
            viewModel.setError("Google sign-in failed: ${e.message}")
        }
    }

    val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
        .requestIdToken("758533245730-ehdjpe3lcn83ou2lloumvkjft7vft33p.apps.googleusercontent.com") // Replace with your actual web client ID from Firebase
        .requestEmail()
        .build()

    val googleSignInClient = GoogleSignIn.getClient(context, gso)

    LaunchedEffect(uiState) {
        if (uiState is LoginState.Success) {
            onLoginSuccess()
        }
    }

    val gradient = Brush.verticalGradient(
        colors = listOf(
            DarkBg1,      // Top: #0F0F1E
            DarkBg2,      // Middle: #1A1A2E
            DarkBg3       // Bottom: #16213E
        )
    )

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .background(gradient)
    ) {
        if (uiState is LoginState.Loading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .systemBarsPadding(),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = PrimaryIndigo)
                    Spacer(modifier = Modifier.height(14.dp))
                    Text("Signing in...", color = TextPrimary)
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .systemBarsPadding()
                    .padding(horizontal = horizontalPadding),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = if (isTablet) 520.dp else 420.dp),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF242438).copy(alpha = 0.92f)),
                    border = BorderStroke(1.dp, Color(0xFF3E3E5D).copy(alpha = 0.45f))
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Surface(
                            modifier = Modifier.size(logoContainerSize),
                            shape = CircleShape,
                            color = PrimaryIndigo.copy(alpha = 0.2f),
                            border = BorderStroke(1.dp, PrimaryIndigo.copy(alpha = 0.45f))
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.Mic,
                                    contentDescription = "App logo",
                                    tint = PrimaryIndigo,
                                    modifier = Modifier.size(logoIconSize)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Voice Room 33",
                            style = MaterialTheme.typography.headlineLarge.copy(fontSize = titleSize),
                            color = TextPrimary
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Voice room with realtime audio",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFFB8B8C7)
                        )

                        Spacer(modifier = Modifier.height(if (isTablet) 28.dp else 22.dp))

                        when (uiState) {
                            is LoginState.Error -> {
                                Text(
                                    text = (uiState as LoginState.Error).message,
                                    color = MaterialTheme.colorScheme.error,
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Spacer(modifier = Modifier.height(14.dp))
                                Button(
                                    onClick = { /* Retry */ },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .widthIn(max = actionWidth)
                                        .height(52.dp),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryIndigo)
                                ) {
                                    Text("Retry", color = TextPrimary)
                                }
                            }

                            else -> {
                                Button(
                                    onClick = {
                                        val signInIntent = googleSignInClient.signInIntent
                                        googleSignInLauncher.launch(signInIntent)
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .widthIn(max = actionWidth)
                                        .height(54.dp),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryIndigo)
                                ) {
                                    Text("Sign in with Google", color = TextPrimary)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
