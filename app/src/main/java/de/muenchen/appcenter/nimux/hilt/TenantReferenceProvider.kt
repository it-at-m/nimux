package de.muenchen.appcenter.nimux.hilt

import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FirebaseFirestore
import de.muenchen.appcenter.nimux.util.UserSessionManager
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Resolves the Firestore document of the currently signed-in user's tenant on demand.
 * Returns null while no tenant session is stored.
 */
@Singleton
class TenantReferenceProvider @Inject constructor(
    private val sessionManager: UserSessionManager,
    private val firestore: FirebaseFirestore,
) {
    fun get(): DocumentReference? {
        val tenantId = sessionManager.getTenantId() ?: return null
        return firestore.collection("tenants").document(tenantId)
    }
}
