package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.local.DeviceMediaScanner
import com.example.data.local.MediaFileManager
import com.example.data.local.VaultDatabase
import com.example.data.remote.CloudBackupRepository
import com.example.data.remote.authStateFlow
import com.example.data.remote.signOut
import com.example.ui.GalleryViewModel
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.MainGalleryWorkspace
import com.example.ui.theme.LuminaVaultTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            LuminaVaultApp()
        }
    }
}

@Composable
fun LuminaVaultApp() {
    val auth = Firebase.auth
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser

    if (user == null) {
        LuminaVaultTheme(darkTheme = true) {
            AuthScreen(
                onAuthSuccess = { /* AuthStateListener drives transition */ }
            )
        }
    } else {
        val uid = user.uid
        val email = user.email?.takeIf { it.isNotBlank() } ?: "Signed-in Google Account"
        val displayName = user.displayName?.takeIf { it.isNotBlank() } ?: email.substringBefore("@")
        val context = LocalContext.current
        val scope = rememberCoroutineScope()
        val credentialManager = remember(context) { CredentialManager.create(context) }

        key(uid) {
            val viewModel: GalleryViewModel = viewModel(
                key = uid,
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY]) {
                            "APPLICATION_KEY missing from CreationExtras"
                        }
                        val databaseId = app.getString(R.string.firestore_database_id)
                        val db = FirebaseFirestore.getInstance(databaseId)
                        val localDao = VaultDatabase.getInstance(app).localMediaDao()
                        val fileManager = MediaFileManager(app)
                        val cloudRepo = CloudBackupRepository(db)
                        val deviceScanner = DeviceMediaScanner(app)
                        GalleryViewModel(
                            currentUserId = uid,
                            userEmail = email,
                            userDisplayName = displayName,
                            localDao = localDao,
                            fileManager = fileManager,
                            cloudRepo = cloudRepo,
                            deviceScanner = deviceScanner
                        )
                    }
                }
            )
            val darkTheme by viewModel.darkTheme.collectAsStateWithLifecycle()

            LuminaVaultTheme(darkTheme = darkTheme) {
                MainGalleryWorkspace(
                    viewModel = viewModel,
                    onSignOutClick = {
                        signOut(credentialManager = credentialManager, scope = scope)
                    }
                )
            }
        }
    }
}
