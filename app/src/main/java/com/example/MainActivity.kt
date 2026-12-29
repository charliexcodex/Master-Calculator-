package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import com.example.data.VaultRepository
import com.example.ui.auth.AuthScreen
import com.example.ui.calculator.CalculatorScreen
import com.example.ui.vault.VaultDashboardScreen
import com.example.ui.vault.VaultSetupScreen
import com.example.ui.vault.VaultUnlockScreen
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
                    var currentScreen by remember { mutableStateOf("calculator") }
                    var vaultPassword by remember { mutableStateOf("") }

                    val scope = rememberCoroutineScope()
                    val userId = currentUser?.uid ?: ""
                    val repository = remember(userId) { if (userId.isNotBlank()) VaultRepository(applicationContext, userId) else null }

                    LaunchedEffect(currentUser) {
                        if (currentUser != null && repository != null) {
                            try {
                                val settings = repository.getVaultSettings()
                                if (settings == null || settings.pinHash.isBlank()) {
                                    currentScreen = "setup"
                                }
                            } catch (e: Exception) {
                                currentScreen = "calculator"
                            }
                        } else {
                            currentScreen = "auth"
                        }
                    }

                    when {
                        currentUser == null -> {
                            AuthScreen(onLoginSuccess = {
                                currentUser = Firebase.auth.currentUser
                                currentScreen = "calculator"
                            })
                        }
                        currentScreen == "setup" -> {
                            VaultSetupScreen(onVaultCreated = { password ->
                                scope.launch {
                                    vaultPassword = password
                                    try {
                                        repository?.saveVaultSettings(
                                            com.example.data.VaultSettings(pinHash = password.hashCode().toString(), salt = "salt")
                                        )
                                    } catch (_: Exception) {}
                                    currentScreen = "dashboard"
                                }
                            })
                        }
                        currentScreen == "unlock" -> {
                            VaultUnlockScreen(
                                onUnlock = { password ->
                                    scope.launch {
                                        try {
                                            val settings = repository?.getVaultSettings()
                                            if (settings != null && settings.pinHash == password.hashCode().toString()) {
                                                vaultPassword = password
                                                currentScreen = "dashboard"
                                            }
                                        } catch (_: Exception) {}
                                    }
                                },
                                onBackToCalculator = { currentScreen = "calculator" }
                            )
                        }
                        currentScreen == "dashboard" -> {
                            if (repository != null) {
                                key(userId) {
                                    VaultDashboardScreen(
                                        repository = repository,
                                        onLogout = {
                                            Firebase.auth.signOut()
                                            currentUser = null
                                            currentScreen = "auth"
                                        }
                                    )
                                }
                            }
                        }
                        else -> {
                            CalculatorScreen(
                                onOpenVault = {
                                    currentScreen = "unlock"
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
