package de.muenchen.appcenter.nimux.hilt

import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FirebaseFirestore
import de.muenchen.appcenter.nimux.util.UserSessionManager
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class TenantReferenceProviderTest {

    @Test
    fun returnsNullWithoutTenantId() {
        val sessionManager = mockk<UserSessionManager>()
        val firestore = mockk<FirebaseFirestore>()
        every { sessionManager.getTenantId() } returns null
        val provider = TenantReferenceProvider(sessionManager, firestore)

        assertNull(provider.get())
        verify(exactly = 0) { firestore.collection(any()) }
    }

    @Test
    fun returnsTenantDocumentForStoredTenantId() {
        val sessionManager = mockk<UserSessionManager>()
        val firestore = mockk<FirebaseFirestore>()
        val collection = mockk<CollectionReference>()
        val document = mockk<DocumentReference>()
        every { sessionManager.getTenantId() } returns "tenant-1"
        every { firestore.collection("tenants") } returns collection
        every { collection.document("tenant-1") } returns document
        val provider = TenantReferenceProvider(sessionManager, firestore)

        assertSame(document, provider.get())
        verify { firestore.collection("tenants") }
        verify { collection.document("tenant-1") }
    }
}
