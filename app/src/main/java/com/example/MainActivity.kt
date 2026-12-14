package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.local.LocalEveningStore
import com.example.data.remote.FirestoreEveningRepository
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.signOut
import com.example.ui.screens.MainScaffoldScreen
import com.example.ui.theme.MissFranceTheme
import com.example.ui.viewmodel.MissFranceViewModel
import com.example.util.GalaAudioPlayer
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val context = LocalContext.current
            val scope = rememberCoroutineScope()
            val credentialManager = remember(context) { CredentialManager.create(context) }

            var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

            DisposableEffect(Unit) {
                val listener = FirebaseAuth.AuthStateListener { auth ->
                    currentUser = auth.currentUser
                }
                Firebase.auth.addAuthStateListener(listener)
                onDispose {
                    Firebase.auth.removeAuthStateListener(listener)
                }
            }

            val signedInUser = currentUser
            if (signedInUser == null) {
                MissFranceTheme(darkTheme = true) {
                    AuthScreen(
                        onAuthSuccess = {
                            currentUser = Firebase.auth.currentUser
                        }
                    )
                }
            } else {
                val uid = signedInUser.uid
                val googleDisplayName = signedInUser.displayName.orEmpty()
                val googleEmail = signedInUser.email.orEmpty()
                val googlePhotoUrl = signedInUser.photoUrl?.toString()
                key(uid) {
                    val vm: MissFranceViewModel = viewModel(
                        key = "miss_france_vm_$uid",
                        factory = viewModelFactory {
                            initializer {
                                val app = checkNotNull(this[APPLICATION_KEY])
                                MissFranceViewModel(
                                    repository = FirestoreEveningRepository(app),
                                    localStore = LocalEveningStore(app),
                                    currentUserId = uid,
                                    googleDisplayName = googleDisplayName,
                                    googleEmail = googleEmail,
                                    googlePhotoUrl = googlePhotoUrl
                                )
                            }
                        }
                    )
                    val uiState by vm.uiState.collectAsStateWithLifecycle()

                    MissFranceTheme(darkTheme = uiState.evening.darkMode) {
                        MainScaffoldScreen(
                            uiState = uiState,
                            viewModel = vm,
                            onSignOut = {
                                GalaAudioPlayer.stopIntroMusic()
                                signOut(
                                    credentialManager = credentialManager,
                                    scope = scope
                                ) {
                                    currentUser = null
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        GalaAudioPlayer.stopIntroMusic()
        super.onDestroy()
    }
}
