package de.muenchen.appcenter.nimux.datasources

import android.os.Build
import android.os.Parcelable
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.Source
import de.muenchen.appcenter.nimux.hilt.TenantReferenceProvider
import de.muenchen.appcenter.nimux.model.Product
import de.muenchen.appcenter.nimux.model.TotalStatsDoc
import de.muenchen.appcenter.nimux.model.User
import de.muenchen.appcenter.nimux.model.updateTotalStatDoc
import de.muenchen.appcenter.nimux.util.coll_stats_main_doc
import de.muenchen.appcenter.nimux.util.collection_productLogs
import de.muenchen.appcenter.nimux.util.collection_products
import de.muenchen.appcenter.nimux.util.collection_stats
import de.muenchen.appcenter.nimux.util.collection_stats_total
import de.muenchen.appcenter.nimux.util.productlog_description_add_product
import de.muenchen.appcenter.nimux.util.productlog_description_add_stock
import de.muenchen.appcenter.nimux.util.productlog_description_delete_product
import de.muenchen.appcenter.nimux.util.productlog_description_update
import de.muenchen.appcenter.nimux.util.stringToStringSortID
import kotlinx.coroutines.tasks.await
import kotlinx.parcelize.Parcelize
import timber.log.Timber
import java.util.Calendar
import java.util.Date
import java.util.Locale
import javax.inject.Inject

class ProductDataSource @Inject constructor(
    private val tenantRefProvider: TenantReferenceProvider
) {

    private val collectionProductRef: CollectionReference?
        get() = tenantRefProvider.get()?.collection(collection_products)

    private fun requireCollectionProductRef(): CollectionReference {
        return collectionProductRef
            ?: throw IllegalStateException("Tenant missing - user is not logged in")
    }

    private val collectionProductLogsRef: CollectionReference?
        get() = tenantRefProvider.get()?.collection(collection_productLogs)

    private fun requireCollectionProductLogsRef(): CollectionReference {
        return collectionProductLogsRef
            ?: throw IllegalStateException("Tenant missing - user is not logged in")
    }

    private val statisticRef: CollectionReference?
        get() = tenantRefProvider.get()?.collection(collection_stats)

    private fun requireStatisticRef(): CollectionReference {
        return statisticRef
            ?: throw IllegalStateException("Tenant missing - user is not logged in")
    }

    fun totalStatQuery(): CollectionReference {
        return requireStatisticRef()
            .document("totalStats")
            .collection(collection_stats_total)
    }

    fun userStatQuery(): DocumentReference {
        return requireStatisticRef()
            .document("userStats")
    }

    suspend fun checkOnlineConnection(): Boolean {
        return try {
            requireCollectionProductRef().get(Source.SERVER).await()
            true
        } catch (e: Exception) {
            Timber.d("ConnectCheck failure: $e")
            false
        }
    }

    suspend fun getAllProducts(): List<Product> {
        return try {
            requireCollectionProductRef().get(Source.SERVER).await().toObjects(Product::class.java)
        } catch (e: Exception) {
            Timber.e(e, "Failed to load all products")
            emptyList()
        }
    }

    suspend fun getProduct(id: String): Product {
        return try {
            requireCollectionProductRef().document(id).get().await()
                .toObject(Product::class.java) ?: Product()
        } catch (e: Exception) {
            Timber.e(e, "Failed to load product $id")
            Product()
        }
    }

    fun getProductQuery(): Query {
        return requireCollectionProductRef().orderBy("stringSortID", Query.Direction.ASCENDING)
    }

    fun getTotalStatQuery(): Query {
        return totalStatQuery().orderBy("totalAmount", Query.Direction.DESCENDING)
    }

    fun getProductLogsQueryWithTimerangeAndOrderByTimestamp(
        timeRange: Date,
        order: Query.Direction
    ): Query {
        return requireCollectionProductLogsRef().whereGreaterThan("timestamp", timeRange)
            .orderBy("timestamp", order)
    }

    fun getUserStatQuery(userId: String): Query {
        return userStatQuery().collection(userId + "stats")
            .orderBy("totalAmount", Query.Direction.DESCENDING)
    }

    suspend fun productExistsCheck(productName: String): Boolean {
        val expectedId = stringToStringSortID(productName)
        return requireCollectionProductRef().get().await().any { it.id == expectedId }
    }

    suspend fun addProduct(product: Product) {
        requireCollectionProductRef().document(product.stringSortID).set(product).await()
        logProductAction(product.stringSortID, productlog_description_add_product)
    }

    suspend fun deleteProduct(id: String) {
        requireCollectionProductRef().document(id).delete().await()
        logProductAction(id, productlog_description_delete_product)
    }

    suspend fun updateProduct(
        id: String,
        price: Double,
        productIcon: Int,
        currentStock: Int,
        refillSize: Int,
    ) {
        requireCollectionProductRef().document(id).update(
            mapOf(
                "price" to price,
                "productIcon" to productIcon,
                "currentStock" to currentStock,
                "refillSize" to refillSize,
            )
        ).await()
        logProductAction(
            id,
            String.format(
                Locale.getDefault(),
                productlog_description_update,
                price.toString(),
                productIcon.toString(),
                currentStock.toString(),
                refillSize.toString()
            )
        )
    }

    suspend fun addStock(prodID: String, amount: Int) {
        requireCollectionProductRef().document(prodID)
            .update("currentStock", FieldValue.increment(amount.toLong()))
            .await()
        logProductAction(prodID, productlog_description_add_stock, amount)
    }

    private suspend fun logProductAction(id: String, description: String, amount: Int = 0) {
        val logs = requireCollectionProductLogsRef()
        try {
            val log = ProductLog(id, description, amount)
            logs.add(log).await()
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.w(e, "Failed to write product log for $id")
        }
    }

    suspend fun productBought(
        userId: String,
        product: Product,
        amount: Int,
        faceDetected: Boolean,
        productDetected: Boolean,
        currentUser: User?
    ) {
        if (product.refillSize > 0) {
            requireCollectionProductRef().document(product.stringSortID)
                .update("currentStock", FieldValue.increment(-amount.toLong())).await()
        }
        newAddStats(userId, product, amount, faceDetected, productDetected, currentUser)
    }

    private suspend fun newAddStats(
        userId: String,
        product: Product,
        amount: Int,
        faceDetected: Boolean,
        productDetected: Boolean,
        currentUser: User?,
    ) {
        try {
            val totalDocument = totalStatQuery()
                .document(product.stringSortID + coll_stats_main_doc)
            val userDocument = if (currentUser?.collectData == true) {
                userStatQuery().collection(userId + "stats")
                    .document(product.stringSortID + coll_stats_main_doc)
            } else {
                null
            }
            val firestore = totalDocument.firestore
            firestore.runTransaction { transaction ->
                // Firestore requires all reads before any writes in a transaction.
                val totalDoc = transaction.get(totalDocument)
                    .toObject(TotalStatsDoc::class.java)
                    ?: TotalStatsDoc(
                        product.stringSortID,
                        product.name,
                        firstTimeStamp = Calendar.getInstance().time
                    )
                val userDoc = userDocument?.let { document ->
                    transaction.get(document)
                        .toObject(TotalStatsDoc::class.java)
                        ?: TotalStatsDoc(
                            product.stringSortID,
                            product.name,
                            firstTimeStamp = Calendar.getInstance().time
                        )
                }
                transaction.set(
                    totalDocument,
                    updateTotalStatDoc(totalDoc, amount, faceDetected, productDetected)
                )
                if (userDocument != null && userDoc != null) {
                    transaction.set(
                        userDocument,
                        updateTotalStatDoc(userDoc, amount, faceDetected, productDetected)
                    )
                }
                null
            }.await()
        } catch (e: Exception) {
            Timber.e(e, "Failed to update stats for product ${product.stringSortID}")
        }
    }
}

@Parcelize
class ProductLog(
    val productID: String = "",
    val description: String = "",
    val amount: Int = 0,
) : Parcelable {
    val timestamp = Calendar.getInstance().time
    val device = Build.MODEL
    val changedByEmail = FirebaseAuth.getInstance().currentUser?.email ?: ""
}
