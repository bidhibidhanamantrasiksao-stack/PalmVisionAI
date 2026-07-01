package com.example.data.repository

import android.content.Context
import android.util.Log
import com.example.PalmApplication
import com.example.data.local.PalmScanDao
import com.example.data.model.PalmScan
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class PalmScanRepository(private val palmScanDao: PalmScanDao) {
    
    val allScans: Flow<List<PalmScan>> = palmScanDao.getAllScans()

    val isFirestoreAvailable: Boolean
        get() = firestore != null

    private val firestore: FirebaseFirestore? by lazy {
        if (!PalmApplication.isFirebaseConfigured) null else {
            try {
                FirebaseFirestore.getInstance()
            } catch (e: Exception) {
                Log.e("PalmScanRepository", "Firebase Firestore is not initialized/available: ${e.message}")
                null
            }
        }
    }

    private val auth: FirebaseAuth? by lazy {
        if (!PalmApplication.isFirebaseConfigured) null else {
            try {
                FirebaseAuth.getInstance()
            } catch (e: Exception) {
                Log.e("PalmScanRepository", "Firebase Auth is not initialized/available: ${e.message}")
                null
            }
        }
    }

    // Path: users/{uid} - Save/Update profile details
    suspend fun createUserProfile(uid: String, displayName: String?, email: String?, photoUrl: String?) = withContext(Dispatchers.IO) {
        if (firestore == null) {
            Log.w("PalmScanRepository", "Firestore not configured. Skipping remote profile sync.")
            return@withContext
        }
        try {
            val userDoc = firestore?.collection("users")?.document(uid)
            val snapshot = userDoc?.get()?.await()
            val now = System.currentTimeMillis()
            
            val data = hashMapOf<String, Any?>(
                "uid" to uid,
                "name" to (displayName ?: "Seeker"),
                "email" to email,
                "photoUrl" to photoUrl,
                "updatedAt" to now
            )
            
            if (snapshot != null && snapshot.exists()) {
                userDoc.update(data).await()
                Log.d("PalmScanRepository", "User profile updated in Firestore.")
            } else {
                data["createdAt"] = now
                userDoc?.set(data)?.await()
                Log.d("PalmScanRepository", "User profile created in Firestore.")
            }
        } catch (e: Exception) {
            Log.e("PalmScanRepository", "Failed to save user profile in Firestore: ${e.message}")
        }
    }

    private fun saveImageToInternalStorage(context: Context, id: String, imageUriStr: String): String? {
        if (imageUriStr.startsWith("http://") || imageUriStr.startsWith("https://")) {
            return imageUriStr
        }
        if (imageUriStr.startsWith("file://") && imageUriStr.contains("palm_images")) {
            // Already saved inside our app directory
            return imageUriStr
        }
        val uri = android.net.Uri.parse(imageUriStr)
        try {
            val directory = java.io.File(context.filesDir, "palm_images")
            if (!directory.exists()) {
                directory.mkdirs()
            }
            val destinationFile = java.io.File(directory, "$id.jpg")
            val inputStream = context.contentResolver.openInputStream(uri) ?: return null
            val outputStream = java.io.FileOutputStream(destinationFile)
            inputStream.use { input ->
                outputStream.use { output ->
                    input.copyTo(output)
                }
            }
            val localUri = android.net.Uri.fromFile(destinationFile).toString()
            Log.d("PalmScanRepository", "Successfully stored image locally: $localUri")
            return localUri
        } catch (e: Exception) {
            Log.e("PalmScanRepository", "Failed to save image locally: ${e.message}", e)
            return null
        }
    }

    // Path: palm_images/{uid}/{reportId}.jpg - Upload local scans to Firebase Storage
    private suspend fun uploadImageToStorage(uid: String, reportId: String, imageUriStr: String, context: Context): String? {
        if (!PalmApplication.isFirebaseStorageEnabled) {
            Log.i("PalmScanRepository", "Firebase Storage is disabled/Spark Plan fallback. Skipping upload.")
            return null
        }
        if (imageUriStr.startsWith("http://") || imageUriStr.startsWith("https://")) {
            // Already a remote URL
            return imageUriStr
        }
        if (!PalmApplication.isFirebaseConfigured) {
            Log.w("PalmScanRepository", "Firebase not configured. Skipping Storage upload.")
            return null
        }
        val storage = try {
            FirebaseStorage.getInstance()
        } catch (e: Exception) {
            Log.e("PalmScanRepository", "Firebase Storage not available: ${e.message}")
            return null
        }
        val storageRef = storage.reference.child("palm_images/$uid/$reportId.jpg")
        val uri = android.net.Uri.parse(imageUriStr)
        return try {
            val inputStream = context.contentResolver.openInputStream(uri) ?: return null
            storageRef.putStream(inputStream).await()
            storageRef.downloadUrl.await().toString()
        } catch (e: Exception) {
            Log.e("PalmScanRepository", "Failed to upload image to Firebase Storage: ${e.message}")
            null
        }
    }

    // Sync scan data locally and remotely
    suspend fun insertScan(scan: PalmScan, context: Context): Int = withContext(Dispatchers.IO) {
        // 1. Insert locally in Room to get generated auto-incrementing ID
        val id = palmScanDao.insertScan(scan).toInt()
        var savedScan = scan.copy(id = id)
        
        // Ensure local permanent copy of the image is made inside the app storage
        val originalImageUrl = savedScan.imageUrl
        if (originalImageUrl != null && (originalImageUrl.startsWith("content://") || originalImageUrl.startsWith("file://"))) {
            val localStoredUrl = saveImageToInternalStorage(context, id.toString(), originalImageUrl)
            if (localStoredUrl != null) {
                savedScan = savedScan.copy(imageUrl = localStoredUrl)
                palmScanDao.insertScan(savedScan)
            }
        }
        
        // 2. Sync with Firestore & Storage if authenticated
        val currentUser = auth?.currentUser
        if (currentUser != null && firestore != null) {
            var finalImageUrl = savedScan.imageUrl
            
            // If Storage is enabled, upload the local image to cloud storage
            if (PalmApplication.isFirebaseStorageEnabled && finalImageUrl != null && 
                (finalImageUrl.startsWith("content://") || finalImageUrl.startsWith("file://"))) {
                val uploadedUrl = uploadImageToStorage(currentUser.uid, id.toString(), finalImageUrl, context)
                if (uploadedUrl != null) {
                    finalImageUrl = uploadedUrl
                    savedScan = savedScan.copy(imageUrl = finalImageUrl)
                    // Update Room with remote Storage image URL
                    palmScanDao.insertScan(savedScan)
                }
            }
            
            try {
                // Path: reports/{uid}/items/{reportId}
                firestore?.collection("reports")
                    ?.document(currentUser.uid)
                    ?.collection("items")
                    ?.document(id.toString())
                    ?.set(hashMapOf(
                        "id" to id,
                        "title" to savedScan.title,
                        "score" to savedScan.score,
                        "category" to savedScan.category,
                        "imageUrl" to finalImageUrl,
                        "lifeReading" to savedScan.lifeReading,
                        "careerReading" to savedScan.careerReading,
                        "loveReading" to savedScan.loveReading,
                        "healthReading" to savedScan.healthReading,
                        "mantra" to savedScan.mantra,
                        "puja" to savedScan.puja,
                        "luckyColor" to savedScan.luckyColor,
                        "luckyNumber" to savedScan.luckyNumber,
                        "luckyGem" to savedScan.luckyGem,
                        "warningSigns" to savedScan.warningSigns,
                        "sageAdvice" to savedScan.sageAdvice,
                        "timestamp" to savedScan.timestamp,
                        "isFavorite" to savedScan.isFavorite,
                        "userId" to currentUser.uid
                    ))?.await()
                Log.d("PalmScanRepository", "Scan successfully synced to Firestore reports path.")
            } catch (e: Exception) {
                Log.e("PalmScanRepository", "Failed to sync scan to Firestore: ${e.message}")
            }
        }
        id
    }

    suspend fun updateFavorite(id: Int, isFavorite: Boolean) = withContext(Dispatchers.IO) {
        palmScanDao.updateFavorite(id, isFavorite)
        
        val currentUser = auth?.currentUser
        if (currentUser != null && firestore != null) {
            try {
                firestore?.collection("reports")
                    ?.document(currentUser.uid)
                    ?.collection("items")
                    ?.document(id.toString())
                    ?.update("isFavorite", isFavorite)?.await()
            } catch (e: Exception) {
                Log.e("PalmScanRepository", "Failed to update favorite in Firestore: ${e.message}")
            }
        }
    }

    suspend fun deleteScan(id: Int, context: Context) = withContext(Dispatchers.IO) {
        // Delete locally in Room
        palmScanDao.deleteScanById(id)
        
        // Also delete the saved local image file from app internal storage
        try {
            val directory = java.io.File(context.filesDir, "palm_images")
            val localFile = java.io.File(directory, "$id.jpg")
            if (localFile.exists()) {
                localFile.delete()
                Log.d("PalmScanRepository", "Deleted local image file for ID $id")
            }
        } catch (e: Exception) {
            Log.e("PalmScanRepository", "Failed to delete local image file: ${e.message}")
        }

        // Delete from Firestore
        val currentUser = auth?.currentUser
        if (currentUser != null && firestore != null) {
            try {
                firestore?.collection("reports")
                    ?.document(currentUser.uid)
                    ?.collection("items")
                    ?.document(id.toString())
                    ?.delete()?.await()
                
                // Try deleting Storage reference as well only if enabled
                if (PalmApplication.isFirebaseConfigured && PalmApplication.isFirebaseStorageEnabled) {
                    try {
                        FirebaseStorage.getInstance().reference
                            .child("palm_images/${currentUser.uid}/$id.jpg")
                            .delete().await()
                    } catch (ex: Exception) {
                        // Image might not exist in Storage
                    }
                }
            } catch (e: Exception) {
                Log.e("PalmScanRepository", "Failed to delete from Firestore: ${e.message}")
            }
        }
    }

    suspend fun syncFromFirestore() = withContext(Dispatchers.IO) {
        val currentUser = auth?.currentUser
        if (currentUser != null && firestore != null) {
            try {
                // Path: reports/{uid}/items
                val snapshot = firestore?.collection("reports")
                    ?.document(currentUser.uid)
                    ?.collection("items")
                    ?.get()
                    ?.await()

                if (snapshot != null && !snapshot.isEmpty) {
                    for (doc in snapshot.documents) {
                        try {
                            val id = doc.getLong("id")?.toInt() ?: continue
                             val scan = PalmScan(
                                id = id,
                                title = doc.getString("title") ?: "Celestial Blueprint",
                                score = doc.getLong("score")?.toInt() ?: 85,
                                category = doc.getString("category") ?: "Life",
                                imageUrl = doc.getString("imageUrl"),
                                lifeReading = doc.getString("lifeReading") ?: "",
                                careerReading = doc.getString("careerReading") ?: "",
                                loveReading = doc.getString("loveReading") ?: "",
                                healthReading = doc.getString("healthReading") ?: "",
                                mantra = doc.getString("mantra") ?: "",
                                puja = doc.getString("puja") ?: "",
                                luckyColor = doc.getString("luckyColor") ?: "Indigo",
                                luckyNumber = doc.getString("luckyNumber") ?: "8",
                                luckyGem = doc.getString("luckyGem") ?: "Sapphire",
                                warningSigns = doc.getString("warningSigns") ?: "",
                                sageAdvice = doc.getString("sageAdvice") ?: "",
                                timestamp = doc.getLong("timestamp") ?: System.currentTimeMillis(),
                                isFavorite = doc.getBoolean("isFavorite") ?: false,
                                userId = doc.getString("userId")
                            )
                            palmScanDao.insertScan(scan)
                        } catch (e: Exception) {
                            Log.e("PalmScanRepository", "Error parsing Firestore document: ${e.message}")
                        }
                    }
                    Log.d("PalmScanRepository", "Successfully synchronized reports from Firestore.")
                }
            } catch (e: Exception) {
                Log.e("PalmScanRepository", "Failed to sync from Firestore: ${e.message}")
            }
        }
    }

    suspend fun clearLocal() = withContext(Dispatchers.IO) {
        palmScanDao.deleteAllScans()
    }
}
