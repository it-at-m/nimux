package de.muenchen.appcenter.nimux.util

import de.muenchen.appcenter.nimux.model.TopUpConfig
import de.muenchen.appcenter.nimux.model.TopUpRequestStatus
import java.math.BigDecimal
import java.math.RoundingMode
import java.security.SecureRandom
import java.util.Random

object TopUpAmountPolicy {
    const val MAX_AMOUNT = 10000.0
    private const val MAX_DECIMALS = 2
    private val amountPattern = Regex("^\\d{1,5}(\\.\\d{1,2})?$")

    fun normalizeAmount(amount: Double): Double? {
        if (!amount.isFinite() || amount <= 0.0 || amount > MAX_AMOUNT) return null
        val rounded = roundAmount(amount)
        if (kotlin.math.abs(rounded - amount) > 0.0000001) return null
        return rounded
    }

    fun parseInput(raw: String): Double? {
        val normalized = raw.trim().replace(',', '.')
        if (!amountPattern.matches(normalized)) return null
        return normalized.toDoubleOrNull()?.let { normalizeAmount(it) }
    }

    fun roundAmount(amount: Double): Double {
        return BigDecimal.valueOf(amount).setScale(MAX_DECIMALS, RoundingMode.HALF_UP).toDouble()
    }

    fun formatAmount(amount: Double): String {
        val decimal = BigDecimal.valueOf(amount).setScale(MAX_DECIMALS, RoundingMode.HALF_UP)
            .stripTrailingZeros()
        return if (decimal.scale() < 0) decimal.setScale(0).toPlainString() else decimal.toPlainString()
    }

    fun formatWithCurrency(amount: Double, currency: String): String {
        return "${formatAmount(amount)} $currency"
    }
}

object TopUpConfigValidator {
    const val MAX_DISPLAY_NAME = 80
    const val MAX_INSTRUCTIONS = 1000
    const val MAX_PRESET_COUNT = 12
    const val DEFAULT_CURRENCY = "EUR"
    private val currencyPattern = Regex("^[A-Z]{3}$")

    data class ValidationResult(
        val urlError: TopUpUrlError? = null,
        val displayNameError: Boolean = false,
        val instructionsError: Boolean = false,
        val currencyError: Boolean = false,
        val presetsError: Boolean = false,
        val minAmountError: Boolean = false,
        val maxAmountError: Boolean = false,
        val rangeError: Boolean = false,
    ) {
        val isValid: Boolean
            get() = urlError == null && !displayNameError && !instructionsError &&
                !currencyError && !presetsError && !minAmountError && !maxAmountError && !rangeError
    }

    fun validate(config: TopUpConfig): ValidationResult {
        val normalizedUrl = TopUpUrlValidator.normalize(config.paymentUrl)
        val urlError = when {
            normalizedUrl.isEmpty() -> if (config.enabled) TopUpUrlError.BLANK else null
            else -> TopUpUrlValidator.validate(normalizedUrl)
        }
        val displayName = config.paymentDisplayName.trim()
        val displayNameError = when {
            config.enabled && displayName.isEmpty() -> true
            displayName.length > MAX_DISPLAY_NAME -> true
            else -> false
        }
        val instructionsError = config.kioskInstructions.length > MAX_INSTRUCTIONS
        val currency = config.currency.trim().uppercase()
        val currencyError = !currencyPattern.matches(currency)
        val minAmount = config.minAmount
        val maxAmount = config.maxAmount
        val minAmountError = !minAmount.isFinite() || minAmount < 0.0 || minAmount > TopUpAmountPolicy.MAX_AMOUNT
        val maxAmountError = !maxAmount.isFinite() || maxAmount < 0.0 || maxAmount > TopUpAmountPolicy.MAX_AMOUNT
        val rangeError = !minAmountError && !maxAmountError && minAmount > 0.0 && maxAmount > 0.0 && minAmount > maxAmount
        val presetsError = validatePresets(config.amountPresets, minAmount, maxAmount)
        return ValidationResult(
            urlError = urlError,
            displayNameError = displayNameError,
            instructionsError = instructionsError,
            currencyError = currencyError,
            presetsError = presetsError,
            minAmountError = minAmountError,
            maxAmountError = maxAmountError,
            rangeError = rangeError,
        )
    }

    private fun validatePresets(presets: List<Double>, minAmount: Double, maxAmount: Double): Boolean {
        if (presets.size > MAX_PRESET_COUNT) return true
        if (presets.distinct().size != presets.size) return true
        return presets.any { preset ->
            TopUpAmountPolicy.normalizeAmount(preset) == null ||
                (minAmount > 0.0 && preset < minAmount) ||
                (maxAmount > 0.0 && preset > maxAmount)
        }
    }

    fun normalize(config: TopUpConfig): TopUpConfig = config.copy(
        paymentUrl = TopUpUrlValidator.normalize(config.paymentUrl),
        paymentDisplayName = config.paymentDisplayName.trim(),
        kioskInstructions = config.kioskInstructions.trim(),
        currency = config.currency.trim().uppercase().ifEmpty { DEFAULT_CURRENCY },
    )

    fun isKioskUsable(config: TopUpConfig?): Boolean {
        if (config == null || !config.enabled) return false
        val normalized = normalize(config)
        return validate(normalized).isValid &&
            TopUpUrlValidator.isValid(normalized.paymentUrl) &&
            normalized.paymentDisplayName.isNotEmpty()
    }

    fun requestedAmountError(amount: Double, config: TopUpConfig): Boolean {
        val normalized = TopUpAmountPolicy.normalizeAmount(amount) ?: return true
        if (config.minAmount > 0.0 && normalized < config.minAmount) return true
        if (config.maxAmount > 0.0 && normalized > config.maxAmount) return true
        return false
    }

    fun parsePresetsInput(raw: String): List<Double>? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return emptyList()
        val parts = trimmed.split(Regex("[,;\\n]+")).map { it.trim() }.filter { it.isNotEmpty() }
        if (parts.isEmpty() || parts.size > MAX_PRESET_COUNT) return null
        val amounts = parts.map { TopUpAmountPolicy.parseInput(it) ?: return null }
        if (amounts.distinct().size != amounts.size) return null
        return amounts
    }

    fun formatPresets(presets: List<Double>): String =
        presets.joinToString(", ") { TopUpAmountPolicy.formatAmount(it) }
}

object TopUpReferenceGenerator {
    private const val ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    const val LENGTH = 8

    fun generate(random: Random = SecureRandom()): String {
        return buildString(LENGTH) {
            repeat(LENGTH) {
                append(ALPHABET[random.nextInt(ALPHABET.length)])
            }
        }
    }

    fun isValid(reference: String): Boolean = Regex("^[A-Z0-9]{6,12}$").matches(reference)
}

enum class TopUpResolutionError {
    REQUEST_NOT_FOUND,
    REQUEST_NOT_PENDING,
    INVALID_AMOUNT,
    MISSING_PROVIDER_REFERENCE,
    PROVIDER_REFERENCE_TOO_LONG,
    MISSING_REJECTION_REASON,
    REJECTION_REASON_TOO_LONG,
    TENANT_MISMATCH,
    USER_NOT_FOUND,
    ADMIN_REQUIRED,
}

data class TopUpConfirmation(
    val actualAmount: Double,
    val providerTransactionReference: String,
)

data class TopUpRejection(
    val reason: String,
)

sealed interface TopUpResolutionDecision<out T> {
    data class Allowed<T>(val value: T) : TopUpResolutionDecision<T>
    data class Denied(val error: TopUpResolutionError) : TopUpResolutionDecision<Nothing>
}

object TopUpRequestStateMachine {
    const val MAX_PROVIDER_REFERENCE_LENGTH = 200
    const val MAX_REJECTION_REASON_LENGTH = 500

    fun canTransition(from: TopUpRequestStatus, to: TopUpRequestStatus): Boolean {
        if (from != TopUpRequestStatus.PENDING) return false
        return to == TopUpRequestStatus.CONFIRMED || to == TopUpRequestStatus.REJECTED
    }

    fun canResolve(status: TopUpRequestStatus): Boolean = status == TopUpRequestStatus.PENDING

    fun evaluateConfirm(
        currentStatus: TopUpRequestStatus,
        rawActualAmount: Double,
        rawProviderReference: String,
    ): TopUpResolutionDecision<TopUpConfirmation> {
        if (!canTransition(currentStatus, TopUpRequestStatus.CONFIRMED)) {
            return TopUpResolutionDecision.Denied(TopUpResolutionError.REQUEST_NOT_PENDING)
        }
        val amount = TopUpAmountPolicy.normalizeAmount(rawActualAmount)
            ?: return TopUpResolutionDecision.Denied(TopUpResolutionError.INVALID_AMOUNT)
        val reference = rawProviderReference.trim()
        if (reference.isEmpty()) {
            return TopUpResolutionDecision.Denied(TopUpResolutionError.MISSING_PROVIDER_REFERENCE)
        }
        if (reference.length > MAX_PROVIDER_REFERENCE_LENGTH) {
            return TopUpResolutionDecision.Denied(TopUpResolutionError.PROVIDER_REFERENCE_TOO_LONG)
        }
        return TopUpResolutionDecision.Allowed(TopUpConfirmation(amount, reference))
    }

    fun evaluateReject(
        currentStatus: TopUpRequestStatus,
        rawReason: String,
    ): TopUpResolutionDecision<TopUpRejection> {
        if (!canTransition(currentStatus, TopUpRequestStatus.REJECTED)) {
            return TopUpResolutionDecision.Denied(TopUpResolutionError.REQUEST_NOT_PENDING)
        }
        val reason = rawReason.trim()
        if (reason.isEmpty()) {
            return TopUpResolutionDecision.Denied(TopUpResolutionError.MISSING_REJECTION_REASON)
        }
        if (reason.length > MAX_REJECTION_REASON_LENGTH) {
            return TopUpResolutionDecision.Denied(TopUpResolutionError.REJECTION_REASON_TOO_LONG)
        }
        return TopUpResolutionDecision.Allowed(TopUpRejection(reason))
    }

    fun applyCredit(currentCredit: Double, actualAmount: Double): Double {
        return TopUpAmountPolicy.roundAmount(currentCredit + actualAmount)
    }
}
