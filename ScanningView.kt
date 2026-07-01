package com.example

import android.app.Application
import android.util.Log
import com.google.firebase.FirebaseApp

class PalmApplication : Application() {
    
    companion object {
        var isFirebaseConfigured: Boolean = false
            private set
        
        // Modular toggle to turn Firebase Storage on/off.
        // Set to false when on Firebase Spark (free) plan which has no/limited Storage bucket availability.
        const val isFirebaseStorageEnabled: Boolean = false
    }

    override fun onCreate() {
        super.onCreate()
        
        // Dynamically detect if google-services.json configuration is present
        val googleAppIdResId = resources.getIdentifier("google_app_id", "string", packageName)
        val hasGoogleServicesJson = googleAppIdResId != 0 && getString(googleAppIdResId).isNotEmpty()

        if (hasGoogleServicesJson) {
            try {
                FirebaseApp.initializeApp(this)
                isFirebaseConfigured = true
                Log.i("PalmApplication", "FirebaseApp successfully initialized from google-services.json.")
            } catch (e: Exception) {
                Log.e("PalmApplication", "Automatic Firebase initialization failed: ${e.message}")
                isFirebaseConfigured = false
            }
        } else {
            Log.w("PalmApplication", "Firebase production setup stopped: google-services.json is missing in app/ folder.")
            isFirebaseConfigured = false
        }
    }
}
