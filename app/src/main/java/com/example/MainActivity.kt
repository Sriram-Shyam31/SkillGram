package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.AuthScreen
import com.example.auth.signOut
import com.example.core.AppLanguage
import com.example.core.LanguagePreferences
import com.example.core.stringsFor
import com.example.data.CommunityRepository
import com.example.data.GeminiAiRepository
import com.example.ui.screens.SkillGramAppScaffold
import com.example.ui.theme.SkillGramTheme
import com.example.viewmodel.BusinessViewModel
import com.example.viewmodel.ExchangeViewModel
import com.example.viewmodel.FormsViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure App Check with launch intent BEFORE any UI, ViewModels, or Firebase calls
        configureAppCheck(this, intent)

        // STEP 2: Enable edge-to-edge layout
        enableEdgeToEdge()

        setContent {
            SkillGramTheme {
                SkillGramRoot()
            }
        }
    }
}

@Composable
private fun SkillGramRoot() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val languagePrefs = remember(context) { LanguagePreferences(context) }
    val language by languagePrefs.selectedLanguage.collectAsStateWithLifecycle(initialValue = AppLanguage.ENGLISH)
    val strings = remember(language) { stringsFor(language) }

    val onLanguageSelected: (AppLanguage) -> Unit = { newLang ->
        scope.launch { languagePrefs.setLanguage(newLang) }
    }

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val credentialManager = remember(context) { CredentialManager.create(context) }

    if (currentUser == null) {
        AuthScreen(
            language = language,
            strings = strings,
            onLanguageSelected = onLanguageSelected,
            onAuthSuccess = { currentUser = Firebase.auth.currentUser }
        )
    } else {
        val uid = currentUser!!.uid
        val displayName = currentUser?.displayName.orEmpty()

        key(uid) {
            val firestore = remember(context) {
                FirebaseFirestore.getInstance(
                    context.applicationContext.getString(R.string.firestore_database_id)
                )
            }
            val communityRepo = remember(firestore) { CommunityRepository(firestore) }
            val aiRepo = remember { GeminiAiRepository() }

            val businessViewModel: BusinessViewModel = viewModel(
                key = "business_$uid",
                factory = viewModelFactory {
                    initializer { BusinessViewModel(aiRepo, communityRepo) }
                }
            )
            val formsViewModel: FormsViewModel = viewModel(
                key = "forms_$uid",
                factory = viewModelFactory {
                    initializer { FormsViewModel(aiRepo, communityRepo) }
                }
            )
            val exchangeViewModel: ExchangeViewModel = viewModel(
                key = "exchange_$uid",
                factory = viewModelFactory {
                    initializer { ExchangeViewModel(communityRepo, aiRepo) }
                }
            )

            SkillGramAppScaffold(
                currentUserId = uid,
                userDisplayName = displayName,
                language = language,
                strings = strings,
                businessViewModel = businessViewModel,
                formsViewModel = formsViewModel,
                exchangeViewModel = exchangeViewModel,
                onLanguageSelected = onLanguageSelected,
                onSignOut = {
                    signOut(
                        credentialManager = credentialManager,
                        scope = scope,
                        onSignOutComplete = { currentUser = null }
                    )
                }
            )
        }
    }
}
