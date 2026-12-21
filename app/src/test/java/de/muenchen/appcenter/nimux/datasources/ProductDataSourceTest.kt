package de.muenchen.appcenter.nimux.datasources

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.QueryDocumentSnapshot
import com.google.firebase.firestore.QuerySnapshot
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.Transaction
import de.muenchen.appcenter.nimux.hilt.TenantReferenceProvider
import de.muenchen.appcenter.nimux.model.Product
import de.muenchen.appcenter.nimux.model.TotalStatsDoc
import de.muenchen.appcenter.nimux.model.User
import de.muenchen.appcenter.nimux.testing.failedTask
import de.muenchen.appcenter.nimux.testing.successfulTask
import de.muenchen.appcenter.nimux.util.collection_productLogs
import de.muenchen.appcenter.nimux.util.collection_products
import de.muenchen.appcenter.nimux.util.collection_stats
import de.muenchen.appcenter.nimux.util.collection_stats_total
import de.muenchen.appcenter.nimux.util.product_icon_cup
import io.mockk.MockKAnnotations
import io.mockk.coEvery
import io.mockk.every
import io.mockk.impl.annotations.MockK
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import io.mockk.verify
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException
import java.util.Date

class ProductDataSourceTest {

    @MockK lateinit var tenantRefProvider: TenantReferenceProvider
    @MockK lateinit var tenantRef: DocumentReference
    @MockK lateinit var productsCollection: CollectionReference
    @MockK lateinit var logsCollection: CollectionReference
    @MockK lateinit var statsCollection: CollectionReference
    @MockK lateinit var query: Query

    private lateinit var dataSource: ProductDataSource

    @Before
    fun setUp() {
        MockKAnnotations.init(this, relaxUnitFun = true)
        mockkStatic(FirebaseAuth::class)
        every { FirebaseAuth.getInstance() } returns mockk(relaxed = true)
        every { tenantRefProvider.get() } returns tenantRef
        every { tenantRef.collection(collection_products) } returns productsCollection
        every { tenantRef.collection(collection_productLogs) } returns logsCollection
        every { tenantRef.collection(collection_stats) } returns statsCollection
        dataSource = ProductDataSource(tenantRefProvider)
    }

    @After
    fun tearDown() {
        unmockkStatic(FirebaseAuth::class)
    }

    @Test
    fun checkOnlineConnectionReturnsSuccessAndFailure() = runTest {
        val snapshot = mockk<QuerySnapshot>()
        every { productsCollection.get(Source.SERVER) } returns successfulTask(snapshot)
        assertTrue(dataSource.checkOnlineConnection())

        every { productsCollection.get(Source.SERVER) } returns failedTask(IOException("offline"))
        assertFalse(dataSource.checkOnlineConnection())

        every { tenantRefProvider.get() } returns null
        assertFalse(dataSource.checkOnlineConnection())
    }

    @Test
    fun getAllProductsReturnsProductsOrEmptyList() = runTest {
        val snapshot = mockk<QuerySnapshot>()
        val product = Product("Water", 1.0, product_icon_cup, 5, 10, "water")
        every { productsCollection.get(Source.SERVER) } returns successfulTask(snapshot)
        every { snapshot.toObjects(Product::class.java) } returns listOf(product)
        assertEquals(listOf(product), dataSource.getAllProducts())

        every { productsCollection.get(Source.SERVER) } returns failedTask(IOException("offline"))
        assertEquals(emptyList<Product>(), dataSource.getAllProducts())
    }

    @Test
    fun getProductReturnsProductOrFallbackOnError() = runTest {
        val product = Product("Water", 1.0, product_icon_cup, 5, 10, "water")
        val document = mockk<DocumentReference>()
        val snapshot = mockk<DocumentSnapshot>()
        every { productsCollection.document("water") } returns document
        every { document.get() } returns successfulTask(snapshot)
        every { snapshot.toObject(Product::class.java) } returns product
        assertEquals(product, dataSource.getProduct("water"))

        every { snapshot.toObject(Product::class.java) } returns null
        assertEquals(Product(), dataSource.getProduct("water"))

        every { document.get() } returns failedTask(IOException("offline"))
        assertEquals(Product(), dataSource.getProduct("water"))
    }

    @Test
    fun queryMethodsDelegateToCollectionAndStatisticsReferences() {
        every { productsCollection.orderBy("stringSortID", Query.Direction.ASCENDING) } returns query
        assertSame(query, dataSource.getProductQuery())

        val totalStatsDocument = mockk<DocumentReference>()
        val totalStatsItems = mockk<CollectionReference>()
        val userStatsDocument = mockk<DocumentReference>()
        val userStatsCollection = mockk<CollectionReference>()
        every { statsCollection.document("totalStats") } returns totalStatsDocument
        every { totalStatsDocument.collection(collection_stats_total) } returns totalStatsItems
        every { statsCollection.document("userStats") } returns userStatsDocument
        every { userStatsDocument.collection("alice" + "stats") } returns userStatsCollection
        every { totalStatsItems.orderBy("totalAmount", Query.Direction.DESCENDING) } returns query
        every { userStatsCollection.orderBy("totalAmount", Query.Direction.DESCENDING) } returns query

        assertSame(totalStatsItems, dataSource.totalStatQuery())
        assertSame(userStatsDocument, dataSource.userStatQuery())
        assertSame(query, dataSource.getTotalStatQuery())
        assertSame(query, dataSource.getUserStatQuery("alice"))

        val timeRange = Date(0)
        every { logsCollection.whereGreaterThan("timestamp", timeRange) } returns query
        every { query.orderBy("timestamp", Query.Direction.DESCENDING) } returns query
        assertSame(
            query,
            dataSource.getProductLogsQueryWithTimerangeAndOrderByTimestamp(
                timeRange, Query.Direction.DESCENDING
            )
        )
    }

    @Test
    fun missingTenantThrowsForRequiredQueries() {
        every { tenantRefProvider.get() } returns null
        assertThrows(IllegalStateException::class.java) { dataSource.getProductQuery() }
        assertThrows(IllegalStateException::class.java) { dataSource.totalStatQuery() }
        assertThrows(IllegalStateException::class.java) {
            dataSource.getProductLogsQueryWithTimerangeAndOrderByTimestamp(
                Date(), Query.Direction.ASCENDING
            )
        }
    }

    @Test
    fun productExistsCheckHandlesMatchAndFailure() = runTest {
        val snapshot = mockk<QuerySnapshot>()
        val doc = mockk<QueryDocumentSnapshot>()
        every { doc.id } returns "water"
        every { snapshot.iterator() } returns mutableListOf(doc).iterator()
        every { productsCollection.get() } returns successfulTask(snapshot)

        assertTrue(dataSource.productExistsCheck("Water"))
        assertFalse(dataSource.productExistsCheck("Cola"))

        every { productsCollection.get() } returns failedTask(IOException("offline"))
        assertTrue(runCatching { dataSource.productExistsCheck("Water") }.isFailure)
    }

    @Test
    fun addAndDeleteProductWriteDocumentAndLog() = runTest {
        val product = Product("Water", 1.0, product_icon_cup, 5, 10, "water")
        val productDoc = mockk<DocumentReference>()
        val logDoc = mockk<DocumentReference>()
        every { productsCollection.document("water") } returns productDoc
        every { productDoc.set(product) } returns successfulTask<Void?>(null)
        every { logsCollection.add(any()) } returns successfulTask(logDoc)

        dataSource.addProduct(product)
        verify { productDoc.set(product) }
        verify { logsCollection.add(any()) }

        every { productDoc.delete() } returns successfulTask<Void?>(null)
        dataSource.deleteProduct("water")
        verify { productDoc.delete() }
    }

    @Test
    fun updateProductWritesAllFieldsAndLogs() = runTest {
        val productDoc = mockk<DocumentReference>()
        every { productsCollection.document("water") } returns productDoc
        every { productDoc.update(any<Map<String, Any>>()) } returns successfulTask<Void?>(null)
        every { logsCollection.add(any()) } returns successfulTask(mockk<DocumentReference>())

        dataSource.updateProduct("water", 2.5, product_icon_cup, 7, 10)

        verify {
            productDoc.update(match {
                it["price"] == 2.5 && it["productIcon"] == product_icon_cup &&
                    it["currentStock"] == 7 && it["refillSize"] == 10
            })
        }
        verify { logsCollection.add(any()) }
    }

    @Test
    fun addStockUsesAtomicIncrementAndLogs() = runTest {
        val productDoc = mockk<DocumentReference>()
        every { productsCollection.document("water") } returns productDoc
        every { productDoc.update("currentStock", any<FieldValue>()) } returns successfulTask<Void?>(null)
        every { logsCollection.add(any()) } returns successfulTask(mockk<DocumentReference>())

        dataSource.addStock("water", 3)

        verify { productDoc.update("currentStock", any<FieldValue>()) }
        verify { logsCollection.add(any()) }
    }

    private fun stubTransaction(
        firestore: FirebaseFirestore,
        transaction: Transaction,
        result: Any? = null
    ) {
        every { firestore.runTransaction(any<Transaction.Function<Any>>()) } answers {
            firstArg<Transaction.Function<Any>>().apply(transaction)
            successfulTask(result)
        }
    }

    @Test
    fun productBoughtUpdatesStockAndTotalStatsForRefillableProduct() = runTest {
        val product = Product("Water", 1.0, product_icon_cup, 10, 5, "water")
        val user = User(name = "Alice", collectData = false)
        val productDoc = mockk<DocumentReference>()
        val totalStatsDocument = mockk<DocumentReference>()
        val snapshot = mockk<DocumentSnapshot>()
        val firestore = mockk<FirebaseFirestore>()
        val transaction = mockk<Transaction>()
        every { productsCollection.document("water") } returns productDoc
        every { productDoc.update("currentStock", any<FieldValue>()) } returns successfulTask<Void?>(null)
        every { statsCollection.document("totalStats") } returns mockk {
            every { collection(collection_stats_total) } returns mockk {
                every { document("waterdocument") } returns totalStatsDocument
            }
        }
        every { totalStatsDocument.firestore } returns firestore
        stubTransaction(firestore, transaction)
        every { transaction.get(totalStatsDocument) } returns snapshot
        every { transaction.set(any(), any()) } returns transaction
        every { snapshot.toObject(TotalStatsDoc::class.java) } returns
            TotalStatsDoc("water", "Water")

        dataSource.productBought("alice", product, 1, true, false, user)

        verify { productDoc.update("currentStock", any<FieldValue>()) }
        verify {
            transaction.set(totalStatsDocument, match<TotalStatsDoc> {
                it.totalAmount == 1L && it.faceDetected == 1L
            })
        }
    }

    @Test
    fun productBoughtSkipsStockForNonRefillableAndCollectsUserStats() = runTest {
        val product = Product("Cola", 2.0, product_icon_cup, 0, 0, "cola")
        val user = User(name = "Alice", collectData = true)
        val totalStatsDocument = mockk<DocumentReference>()
        val userStatsDocument = mockk<DocumentReference>()
        val totalSnapshot = mockk<DocumentSnapshot>()
        val userSnapshot = mockk<DocumentSnapshot>()
        val totalStatsItems = mockk<CollectionReference>()
        val userStatsDocRef = mockk<DocumentReference>()
        val userStatsCollection = mockk<CollectionReference>()
        val firestore = mockk<FirebaseFirestore>()
        val transaction = mockk<Transaction>()
        every { statsCollection.document("totalStats") } returns mockk {
            every { collection(collection_stats_total) } returns totalStatsItems
        }
        every { statsCollection.document("userStats") } returns userStatsDocRef
        every { totalStatsItems.document("coladocument") } returns totalStatsDocument
        every { userStatsDocRef.collection("alice" + "stats") } returns userStatsCollection
        every { userStatsCollection.document("coladocument") } returns userStatsDocument
        every { totalStatsDocument.firestore } returns firestore
        stubTransaction(firestore, transaction)
        every { transaction.get(totalStatsDocument) } returns totalSnapshot
        every { transaction.get(userStatsDocument) } returns userSnapshot
        every { transaction.set(any(), any()) } returns transaction
        every { totalSnapshot.toObject(TotalStatsDoc::class.java) } returns null
        every { userSnapshot.toObject(TotalStatsDoc::class.java) } returns null

        dataSource.productBought("alice", product, 2, false, true, user)

        verify(exactly = 0) { productsCollection.document("cola") }
        verify { transaction.set(totalStatsDocument, match<TotalStatsDoc> { it.totalAmount == 2L }) }
        verify {
            transaction.set(userStatsDocument, match<TotalStatsDoc> {
                it.totalAmount == 2L && it.prodsDetected == 1L
            })
        }
    }

    @Test
    fun productBoughtSwallowsStatsFailures() = runTest {
        val product = Product("Cola", 2.0, product_icon_cup, 0, 0, "cola")
        val totalStatsDocument = mockk<DocumentReference>()
        val firestore = mockk<FirebaseFirestore>()
        every { statsCollection.document("totalStats") } returns mockk {
            every { collection(collection_stats_total) } returns mockk {
                every { document("coladocument") } returns totalStatsDocument
            }
        }
        every { totalStatsDocument.firestore } returns firestore
        every { firestore.runTransaction(any<Transaction.Function<Any>>()) } returns
            failedTask(IOException("offline"))

        dataSource.productBought("alice", product, 1, false, false, null)

        verify { firestore.runTransaction(any<Transaction.Function<Any>>()) }
    }
}