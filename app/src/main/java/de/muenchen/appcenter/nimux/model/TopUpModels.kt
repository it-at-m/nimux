package de.muenchen.appcenter.nimux.model

import de.muenchen.appcenter.nimux.util.TopUpRequestStateMachine

data class TopUpConfig(
    val enabled: Boolean = false,
    val paymentUrl: String = "",
    val paymentDisplayName: String = "",
    val kioskInstructions: String = "",
    val currency: String = "EUR",
    val amountPresets: List<Double> = emptyList(),
    val minAmount: Double = 0.0,
    val maxAmount: Double = 0.0,
)

enum class TopUpRequestStatus {
    PENDING,
    CONFIRMED,
    REJECTED,
}

data class TopUpRequest(
    val id: String = "",
    val tenantId: String = "",
    val userId: String = "",
    val userName: String = "",
    val requestedAmount: Double = 0.0,
    val currency: String = "EUR",
    val referenceCode: String = "",
    val paymentUrl: String = "",
    val paymentDisplayName: String = "",
    val kioskInstructions: String = "",
    val status: TopUpRequestStatus = TopUpRequestStatus.PENDING,
    val createdAtMillis: Long? = null,
    val createdByUid: String = "",
    val createdByEmail: String = "",
    val confirmedAmount: Double? = null,
    val providerTransactionReference: String? = null,
    val rejectionReason: String? = null,
    val resolvedAtMillis: Long? = null,
    val resolvedByUid: String? = null,
    val resolvedByEmail: String? = null,
) {
    val canResolve: Boolean
        get() = TopUpRequestStateMachine.canResolve(status)
}
