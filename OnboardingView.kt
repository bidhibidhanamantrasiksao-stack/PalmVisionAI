package com.example.viewmodel

import android.app.Application
import android.content.Context
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.PalmApplication
import com.example.data.local.PalmScanDatabase
import com.example.data.model.PalmScan
import com.example.data.analysis.PalmAnalysisEngine
import com.example.data.repository.PalmScanRepository
import com.example.data.remote.GeminiService
import com.example.navigation.Screen
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import org.json.JSONObject

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: PalmScanRepository
    private val prefs = application.getSharedPreferences("palm_vision_prefs", Context.MODE_PRIVATE)

    // Backstack list for proper hardware and custom back navigation
    private val backStack = mutableListOf<Screen>()

    private val _currentScreen = MutableStateFlow(Screen.SPLASH)
    val currentScreen: StateFlow<Screen> = _currentScreen.asStateFlow()

    private val _isGuest = MutableStateFlow(false)
    val isGuest: StateFlow<Boolean> = _isGuest.asStateFlow()

    private val _currentUser = MutableStateFlow<FirebaseUser?>(null)
    val currentUser: StateFlow<FirebaseUser?> = _currentUser.asStateFlow()

    private val _scanHistory = MutableStateFlow<List<PalmScan>>(emptyList())
    val scanHistory: StateFlow<List<PalmScan>> = _scanHistory.asStateFlow()

    private val _currentScan = MutableStateFlow<PalmScan?>(null)
    val currentScan: StateFlow<PalmScan?> = _currentScan.asStateFlow()

    private val _scanProgress = MutableStateFlow(0)
    val scanProgress: StateFlow<Int> = _scanProgress.asStateFlow()

    private val _scanLog = MutableStateFlow("Initializing Scanner...")
    val scanLog: StateFlow<String> = _scanLog.asStateFlow()

    private val _isSoundEnabled = MutableStateFlow(prefs.getBoolean("sound_enabled", true))
    val isSoundEnabled: StateFlow<Boolean> = _isSoundEnabled.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val _showHandTypeChoiceDialog = MutableStateFlow(false)
    val showHandTypeChoiceDialog: StateFlow<Boolean> = _showHandTypeChoiceDialog.asStateFlow()

    private val _currentProcessingUri = MutableStateFlow<String?>(null)
    val currentProcessingUri: StateFlow<String?> = _currentProcessingUri.asStateFlow()

    private val _currentCategoryHint = MutableStateFlow<String>("All")
    val currentCategoryHint: StateFlow<String> = _currentCategoryHint.asStateFlow()

    private val _imageValidationError = MutableStateFlow<String?>(null)
    val imageValidationError: StateFlow<String?> = _imageValidationError.asStateFlow()

    // Auth Loading and Error States
    private val _authLoading = MutableStateFlow(false)
    val authLoading: StateFlow<Boolean> = _authLoading.asStateFlow()

    private val _authError = MutableStateFlow<String?>(null)
    val authError: StateFlow<String?> = _authError.asStateFlow()

    private val auth: FirebaseAuth? by lazy {
        if (!PalmApplication.isFirebaseConfigured) null else {
            try {
                FirebaseAuth.getInstance()
            } catch (e: Exception) {
                Log.e("MainViewModel", "Firebase Auth is not available directly: ${e.message}")
                null
            }
        }
    }

    init {
        val database = PalmScanDatabase.getDatabase(application)
        repository = PalmScanRepository(database.palmScanDao())

        // Monitor Firebase Auth changes
        auth?.addAuthStateListener { firebaseAuth ->
            val user = firebaseAuth.currentUser
            _currentUser.value = user
            if (user != null) {
                _isGuest.value = false
                viewModelScope.launch {
                    repository.syncFromFirestore()
                }
            }
        }

        // Collect local SQLite history database
        viewModelScope.launch {
            repository.allScans.collect { list ->
                _scanHistory.value = list
            }
        }
    }

    fun setSoundEnabled(enabled: Boolean) {
        _isSoundEnabled.value = enabled
        prefs.edit().putBoolean("sound_enabled", enabled).apply()
    }

    val isOnboardingCompleted: Boolean
        get() = prefs.getBoolean("onboarding_completed", false)

    fun completeOnboarding() {
        prefs.edit().putBoolean("onboarding_completed", true).apply()
        navigateTo(Screen.AUTH, clearStack = true)
    }

    fun navigateTo(screen: Screen, clearStack: Boolean = false) {
        if (clearStack) {
            backStack.clear()
        } else {
            val current = _currentScreen.value
            // Do not add splash or transient states to backstack
            if (current != screen && current != Screen.SPLASH && current != Screen.AUTH) {
                backStack.add(current)
            }
        }
        _currentScreen.value = screen
        _errorMessage.value = null
        _authError.value = null
    }

    fun navigateBack(): Boolean {
        if (backStack.isNotEmpty()) {
            val previous = backStack.removeAt(backStack.size - 1)
            _currentScreen.value = previous
            _errorMessage.value = null
            _authError.value = null
            return true
        }
        return false
    }

    fun setAuthError(error: String?) {
        _authError.value = error
    }

    fun loginAsGuest() {
        _isGuest.value = true
        _currentUser.value = null
        navigateTo(Screen.HOME, clearStack = true)
    }

    // Email/Password login
    fun loginWithEmailAndPassword(email: String, password: String) {
        val authInstance = auth
        if (authInstance == null) {
            _authError.value = "Firebase Authentication is not configured. Please supply google-services.json."
            return
        }
        _authLoading.value = true
        _authError.value = null
        viewModelScope.launch {
            try {
                authInstance.signInWithEmailAndPassword(email, password).await()
                val user = authInstance.currentUser
                if (user != null) {
                    _currentUser.value = user
                    _isGuest.value = false
                    repository.createUserProfile(user.uid, user.displayName, user.email, user.photoUrl?.toString())
                    repository.syncFromFirestore()
                    _authLoading.value = false
                    navigateTo(Screen.HOME, clearStack = true)
                } else {
                    _authError.value = "Sign-in failed: User is null."
                    _authLoading.value = false
                }
            } catch (e: Exception) {
                Log.e("MainViewModel", "Email sign-in failed", e)
                _authError.value = e.message ?: "Authentication failed."
                _authLoading.value = false
            }
        }
    }

    // Email/Password sign up
    fun signUpWithEmailAndPassword(email: String, password: String, displayName: String) {
        val authInstance = auth
        if (authInstance == null) {
            _authError.value = "Firebase Authentication is not configured. Please supply google-services.json."
            return
        }
        _authLoading.value = true
        _authError.value = null
        viewModelScope.launch {
            try {
                authInstance.createUserWithEmailAndPassword(email, password).await()
                val user = authInstance.currentUser
                if (user != null) {
                    val profileUpdates = com.google.firebase.auth.UserProfileChangeRequest.Builder()
                        .setDisplayName(displayName)
                        .build()
                    user.updateProfile(profileUpdates).await()
                    
                    // Force state update to capture displayName
                    _currentUser.value = authInstance.currentUser
                    _isGuest.value = false
                    
                    repository.createUserProfile(user.uid, displayName, email, null)
                    repository.syncFromFirestore()
                    _authLoading.value = false
                    navigateTo(Screen.HOME, clearStack = true)
                } else {
                    _authError.value = "Registration failed: User is null."
                    _authLoading.value = false
                }
            } catch (e: Exception) {
                Log.e("MainViewModel", "Email registration failed", e)
                _authError.value = e.message ?: "Registration failed."
                _authLoading.value = false
            }
        }
    }

    // Google Sign-In with Token
    fun loginWithGoogle(idToken: String) {
        val authInstance = auth
        if (authInstance == null) {
            _authError.value = "Firebase Authentication is not configured. Please supply google-services.json."
            return
        }
        _authLoading.value = true
        _authError.value = null
        viewModelScope.launch {
            try {
                val credential = com.google.firebase.auth.GoogleAuthProvider.getCredential(idToken, null)
                authInstance.signInWithCredential(credential).await()
                val user = authInstance.currentUser
                if (user != null) {
                    _currentUser.value = user
                    _isGuest.value = false
                    repository.createUserProfile(user.uid, user.displayName, user.email, user.photoUrl?.toString())
                    repository.syncFromFirestore()
                    _authLoading.value = false
                    navigateTo(Screen.HOME, clearStack = true)
                } else {
                    _authError.value = "Google Sign-In failed: User is null."
                    _authLoading.value = false
                }
            } catch (e: Exception) {
                Log.e("MainViewModel", "Google sign-in failed", e)
                _authError.value = e.message ?: "Google authentication failed."
                _authLoading.value = false
            }
        }
    }

    fun logout() {
        auth?.signOut()
        _currentUser.value = null
        _isGuest.value = false
        backStack.clear()
        _authError.value = null
        _authLoading.value = false
        viewModelScope.launch {
            repository.clearLocal()
        }
        navigateTo(Screen.AUTH, clearStack = true)
    }

    fun triggerScan(imageUriStr: String?, categoryHint: String = "All", forcedHandType: String? = null) {
        val targetUri = imageUriStr ?: "https://lh3.googleusercontent.com/aida-public/AB6AXuDD5TMCWGthyxEbOhVFPhHgGUwaG4Kv5LikSxrrtYwvvO0FNGyZjc3v8jP0qWbLJCZakhLvqXucvyhPqjnd122z5VSUa_P11dmyQUwlwmjCEHycjmqcJEWQ5g4m5TGuIwpKrSXOlQQ_GTX6HBnGSbFvS69uH1jJ3IxMfytXEPv3uZMrpohDSPjuEWeZxgChwivxbgDzUqVVTRsW92p5LVFJPu0T7Jn0S-se4I801o-5-jUtPi9_9MfiXgypnzyYXyxr6T6kVci7WA4"
        
        _currentProcessingUri.value = targetUri
        _currentCategoryHint.value = categoryHint
        _imageValidationError.value = null
        _errorMessage.value = null
        _showHandTypeChoiceDialog.value = false
        _scanProgress.value = 0
        
        navigateTo(Screen.SCANNING)

        viewModelScope.launch {
            try {
                // Stage 1: Validation and preprocessing
                _scanLog.value = "ALIGNING CELL FRAMEWORKS..."
                delay(1200)
                _scanProgress.value = 25

                // Run real validation & check hand type uncertainty on background thread
                var tempResult: PalmAnalysisEngine.PalmAnalysisResult? = null
                try {
                    tempResult = PalmAnalysisEngine.processPalmImage(
                        context = getApplication(),
                        imageUriStr = targetUri,
                        forcedHandType = forcedHandType
                    )
                } catch (e: PalmAnalysisEngine.ValidationException) {
                    _imageValidationError.value = e.message ?: "Invalid Palm Image"
                    _scanLog.value = "VALIDATION FAILED"
                    _scanProgress.value = 0
                    navigateTo(Screen.HOME) // Go back so the user sees the validation error card
                    return@launch
                } catch (e: Exception) {
                    _errorMessage.value = "Image decoding/loading error: ${e.message}"
                    navigateTo(Screen.HOME)
                    return@launch
                }

                // Stage 2: Hand uncertainty check
                if (tempResult.handType == "UNCERTAIN" && forcedHandType == null) {
                    _scanLog.value = "AWAITING HAND POLARITY..."
                    _showHandTypeChoiceDialog.value = true
                    return@launch
                }

                val finalResult = tempResult!!

                // Stage 3: Feature mapping stages
                val stages = listOf(
                    "SCANNING: LIFE LINE" to 40,
                    "MAPPED: HEART LINE" to 60,
                    "ANALYZING: FATE MATRIX" to 80,
                    "INTEGRATING COSMIC GROUNDING" to 95
                )
                for (stage in stages) {
                    _scanLog.value = stage.first
                    delay(800)
                    _scanProgress.value = stage.second
                }

                _scanLog.value = "DECODING PLANETARY TRANSITS..."
                delay(600)

                _scanLog.value = "Neural Oracle is decoding..."
                
                val promptContext = "Analyze a ${finalResult.handType} hand with quality score ${finalResult.palmQualityScore}. " +
                        "Anatomical line metrics: " + finalResult.lineMeasurements.joinToString { 
                            "${it.name}: length=${it.length}, depth=${it.depth}, curve=${it.curve}, clarity=${it.clarity}, breaks=${it.breaks}, confidence=${it.confidence}%"
                        }
                
                val resultJsonStr = GeminiService.analyzePalm(categoryHint + ". Context: " + promptContext)

                val scanResult = if (resultJsonStr != null) {
                    val json = JSONObject(resultJsonStr)
                    PalmScan(
                        title = if (categoryHint == "All") "Your Celestial Blueprint" else "Mystical $categoryHint Report",
                        score = finalResult.palmQualityScore,
                        category = categoryHint,
                        imageUrl = finalResult.enhancedImagePath, // Use our enhanced local image
                        lifeReading = json.optString("lifeReading", "Your path is bright and energetic. Length: ${finalResult.lineMeasurements[0].length.toInt()} units, Depth: ${(finalResult.lineMeasurements[0].depth * 100).toInt()}%."),
                        careerReading = json.optString("careerReading", "Success mounts on Jupiter's transit. Fate Line confidence: ${finalResult.lineMeasurements[3].confidence}%."),
                        loveReading = json.optString("loveReading", "Deep emotional bounds are aligning. Heart Line clarity: ${(finalResult.lineMeasurements[1].clarity * 100).toInt()}%."),
                        healthReading = json.optString("healthReading", "Respiratory stability and grounding exercises are vital."),
                        mantra = json.optString("mantra", "Om Tryambakam Yajamahe Sugandhim Pushti-Vardhanam..."),
                        puja = json.optString("puja", "Puja & Mantra Alignment"),
                        luckyColor = json.optString("luckyColor", "Indigo"),
                        luckyNumber = json.optString("luckyNumber", "8"),
                        luckyGem = json.optString("luckyGem", "Sapphire"),
                        warningSigns = json.optString("warningSigns", "Beware of hasty partnerships during the full moon."),
                        sageAdvice = json.optString("sageAdvice", "Your path is one of the Alchemist. Trust your intuition."),
                        handType = finalResult.handType,
                        palmQualityScore = finalResult.palmQualityScore,
                        lineAnalysisJson = finalResult.toJsonString(),
                        croppedImagePath = finalResult.croppedImagePath,
                        enhancedImagePath = finalResult.enhancedImagePath
                    )
                } else {
                    createMockupPalmScanWithAnalysis(categoryHint, finalResult)
                }

                val savedId = repository.insertScan(scanResult, getApplication())
                _currentScan.value = scanResult.copy(id = savedId)
                _scanProgress.value = 100
                navigateTo(Screen.REPORT)

            } catch (e: Exception) {
                Log.e("MainViewModel", "Scan analysis failed", e)
                _errorMessage.value = "Celestial Alignment Interrupted: ${e.message ?: "Network error"}"
                navigateTo(Screen.HOME)
            }
        }
    }

    fun resolveHandTypeUncertainty(handType: String) {
        _showHandTypeChoiceDialog.value = false
        val uri = _currentProcessingUri.value
        val category = _currentCategoryHint.value
        triggerScan(uri, category, handType)
    }

    private fun createMockupPalmScanWithAnalysis(categoryHint: String, finalResult: PalmAnalysisEngine.PalmAnalysisResult): PalmScan {
        return PalmScan(
            title = "Celestial Blueprint",
            score = finalResult.palmQualityScore,
            category = categoryHint,
            imageUrl = finalResult.enhancedImagePath,
            lifeReading = "Your Life Line shows a deep connection to ancestral wisdom. Physical vitality index is ${(finalResult.lineMeasurements[0].depth * 100).toInt()}%. Your core life force reserves are strong and stable.",
            careerReading = "A major shift is indicated in your focus nodes. The Fate Line ascends vertically with a confidence index of ${finalResult.lineMeasurements[3].confidence}%, outlining career stability.",
            loveReading = "Emotional harmony is entering your field. The Heart Line shows excellent clarity at ${(finalResult.lineMeasurements[1].clarity * 100).toInt()}%, representing deep relationship capacity.",
            healthReading = "Focus on wellness cycles. Your Health Line clarity is ${(finalResult.lineMeasurements[6].clarity * 100).toInt()}%. Grounding exercises are recommended to maximize metabolic balance.",
            mantra = "Om Namah Shivaya • Grounding & Protection",
            puja = "Shanti & Navagraha Alignment Puja",
            luckyColor = "Turquoise & Silver Accent",
            luckyNumber = "7 & 11",
            luckyGem = "Emerald & Sapphire",
            warningSigns = "A potential line break index of ${finalResult.lineMeasurements[0].breaks} suggests temporary energy fatigue—prioritize physical rest.",
            sageAdvice = "Your palm exhibits ${finalResult.detectedLines.size} clearly defined anatomical lines. With a palm quality score of ${finalResult.palmQualityScore}%, you possess a rare and focused destiny structure.",
            handType = finalResult.handType,
            palmQualityScore = finalResult.palmQualityScore,
            lineAnalysisJson = finalResult.toJsonString(),
            croppedImagePath = finalResult.croppedImagePath,
            enhancedImagePath = finalResult.enhancedImagePath
        )
    }

    fun viewReport(scan: PalmScan) {
        _currentScan.value = scan
        navigateTo(Screen.REPORT)
    }

    fun deleteScan(id: Int) {
        viewModelScope.launch {
            repository.deleteScan(id, getApplication())
        }
    }

    fun clearAllHistory() {
        viewModelScope.launch {
            repository.clearLocal()
        }
    }

    // --- Dynamic Support for Favorites, Language, Notifications, and Backup ---
    private val _currentLanguage = MutableStateFlow(prefs.getString("language", "en") ?: "en")
    val currentLanguage: StateFlow<String> = _currentLanguage.asStateFlow()

    fun setLanguage(langCode: String) {
        _currentLanguage.value = langCode
        prefs.edit().putString("language", langCode).apply()
    }

    private val _isNotificationsEnabled = MutableStateFlow(prefs.getBoolean("notifications_enabled", true))
    val isNotificationsEnabled: StateFlow<Boolean> = _isNotificationsEnabled.asStateFlow()

    fun setNotificationsEnabled(enabled: Boolean) {
        _isNotificationsEnabled.value = enabled
        prefs.edit().putBoolean("notifications_enabled", enabled).apply()
    }

    private val _isCloudBackupEnabled = MutableStateFlow(prefs.getBoolean("cloud_backup_enabled", true))
    val isCloudBackupEnabled: StateFlow<Boolean> = _isCloudBackupEnabled.asStateFlow()

    fun setCloudBackupEnabled(enabled: Boolean) {
        _isCloudBackupEnabled.value = enabled
        prefs.edit().putBoolean("cloud_backup_enabled", enabled).apply()
    }

    private val _backupStatus = MutableStateFlow<String?>(null)
    val backupStatus: StateFlow<String?> = _backupStatus.asStateFlow()

    fun toggleFavorite(scanId: Int, isFavorite: Boolean) {
        viewModelScope.launch {
            repository.updateFavorite(scanId, isFavorite)
        }
    }

    fun triggerBackup() {
        viewModelScope.launch {
            _backupStatus.value = "BACKING UP..."
            try {
                val scans = _scanHistory.value
                val currentUser = auth?.currentUser
                if (currentUser != null && repository.isFirestoreAvailable) {
                    for (scan in scans) {
                        repository.insertScan(scan, getApplication())
                    }
                    _backupStatus.value = "BACKUP SUCCESSFUL"
                } else {
                    _backupStatus.value = "FIREBASE NOT CONNECTED"
                }
            } catch (e: Exception) {
                _backupStatus.value = "BACKUP FAILED"
            }
            delay(2000)
            _backupStatus.value = null
        }
    }

    fun triggerRestore() {
        viewModelScope.launch {
            _backupStatus.value = "RESTORING..."
            try {
                val currentUser = auth?.currentUser
                if (currentUser != null && repository.isFirestoreAvailable) {
                    repository.syncFromFirestore()
                    _backupStatus.value = "RESTORE SUCCESSFUL"
                } else {
                    _backupStatus.value = "FIREBASE NOT CONNECTED"
                }
            } catch (e: Exception) {
                _backupStatus.value = "RESTORE FAILED"
            }
            delay(2000)
            _backupStatus.value = null
        }
    }
}
