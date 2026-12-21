package de.muenchen.appcenter.nimux.util.recognition

import android.content.Context
import android.graphics.RectF
import androidx.core.content.edit
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.google.gson.Gson
import dagger.hilt.android.qualifiers.ApplicationContext
import de.muenchen.appcenter.nimux.util.UserSessionManager
import de.muenchen.appcenter.nimux.util.recognition.tflite.SimilarityClassifier
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FaceRegistry @Inject constructor(
    @ApplicationContext private val context: Context,
    private val faceNet: SimilarityClassifier,
    private val sessionManager: UserSessionManager,
) {

    private val masterKey: MasterKey by lazy {
        MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
    }

    private val encryptedPrefs by lazy {
        EncryptedSharedPreferences.create(
            context,
            "secure_face_embeddings",
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }

    private val gson = Gson()

    init {
        // Remove legacy plaintext face embeddings written by older app versions.
        context.getSharedPreferences("saved_faces", Context.MODE_PRIVATE).edit(commit = true) {
            clear()
        }
        // Legacy unscoped encrypted keys cannot be attributed to a tenant safely.
        // Discard them so users re-enroll explicitly in their current tenant.
        val legacyKeys = encryptedPrefs.all.keys.filter { !it.contains(':') }
        if (legacyKeys.isNotEmpty()) {
            encryptedPrefs.edit(commit = true) {
                legacyKeys.forEach { remove(it) }
            }
        }
    }

    private fun storageKey(userId: String): String? {
        val tenantId = sessionManager.getTenantId() ?: return null
        return "$tenantId:$userId"
    }

    private fun userIdFromStorageKey(key: String): String {
        return key.substringAfter(':', key)
    }

    fun registerUser(userId: String, embeddings: List<FloatArray>) {
        val key = storageKey(userId) ?: run {
            Timber.w("Cannot register face embedding without an active tenant")
            return
        }
        val filtered = filteredEmbeddings(embeddings)
        val json = gson.toJson(filtered)
        encryptedPrefs.edit() { putString(key, json) }

        // The classifier map is scoped to the current tenant after reloadFromPrefs().
        val rec = SimilarityClassifier.Recognition(userId, userId, 0f, RectF())
        rec.extra = filtered.toTypedArray()
        faceNet.register(userId, rec)

        Timber.d("User registered: $userId with ${filtered.size} embeddings (filtered)")
    }

    fun filteredEmbeddings(embeddings: List<FloatArray>): MutableList<FloatArray> {
        val filtered = mutableListOf<FloatArray>()
        val threshold = 0.5f
        for (emb in embeddings) {
            var isDifferent = true
            for (existing in filtered) {
                if (findDistance(existing, emb) < threshold) {
                    isDifferent = false
                    break
                }
            }
            if (isDifferent) {
                filtered.add(emb)
            }
        }
        return filtered
    }

    fun findDistance(emb: FloatArray, knownEmb: FloatArray): Float {
        var distance = 0f
        for (i in emb.indices) {
            val diff = emb[i] - knownEmb[i]
            distance += diff * diff
        }
        return kotlin.math.sqrt(distance)
    }

    fun hasFace(userId: String): Boolean {
        val key = storageKey(userId) ?: return false
        return encryptedPrefs.contains(key)
    }

    fun unregisterUser(userId: String) {
        val key = storageKey(userId)
        if (key != null) {
            encryptedPrefs.edit() { remove(key) }
        }
        faceNet.unregister(userId)
        Timber.d("User deleted: $userId")
    }

    fun reloadFromPrefs() {
        faceNet.clear()
        val tenantId = sessionManager.getTenantId() ?: return
        val prefix = "$tenantId:"
        for ((key, value) in encryptedPrefs.all) {
            if (!key.startsWith(prefix)) {
                continue
            }
            try {
                val embeddings: Array<FloatArray> =
                    gson.fromJson(value as String, Array<FloatArray>::class.java)
                val userId = userIdFromStorageKey(key)
                val rec = SimilarityClassifier.Recognition(userId, userId, 0f, RectF())
                rec.setExtra(embeddings)
                faceNet.register(userId, rec)
                Timber.d("Reloaded key: $key with ${embeddings.size} embeddings")
            } catch (e: Exception) {
                Timber.e(e, "Failed to load face embedding for key: %s", key)
            }
        }
    }

    fun getRegisteredUserIds(): List<String> {
        val tenantId = sessionManager.getTenantId() ?: return emptyList()
        val prefix = "$tenantId:"
        return encryptedPrefs.all.keys
            .filter { it.startsWith(prefix) }
            .map { userIdFromStorageKey(it) }
    }
}
