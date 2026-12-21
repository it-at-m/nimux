package de.muenchen.appcenter.nimux.util

import de.muenchen.appcenter.nimux.model.TopUpConfig
import de.muenchen.appcenter.nimux.model.TopUpRequestStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random

class TopUpPolicyTest {

    @Test
    fun amountParsingSupportsCommaAndDotAndRejectsInvalidValues() {
        assertEquals(10.0, TopUpAmountPolicy.parseInput("10") ?: 0.0, 0.0)
        assertEquals(10.5, TopUpAmountPolicy.parseInput("10,50") ?: 0.0, 0.0)
        assertEquals(9.99, TopUpAmountPolicy.parseInput(" 9.99 ") ?: 0.0, 0.0)
        assertNull(TopUpAmountPolicy.parseInput(""))
        assertNull(TopUpAmountPolicy.parseInput("0"))
        assertNull(TopUpAmountPolicy.parseInput("-5"))
        assertNull(TopUpAmountPolicy.parseInput("10.555"))
        assertNull(TopUpAmountPolicy.parseInput("10000.01"))
        assertNull(TopUpAmountPolicy.parseInput("abc"))
        assertNull(TopUpAmountPolicy.normalizeAmount(Double.NaN))
        assertNull(TopUpAmountPolicy.normalizeAmount(Double.POSITIVE_INFINITY))
        assertEquals("10", TopUpAmountPolicy.formatAmount(10.0))
        assertEquals("10.5", TopUpAmountPolicy.formatAmount(10.50))
        assertEquals("10.5 EUR", TopUpAmountPolicy.formatWithCurrency(10.5, "EUR"))
    }

    @Test
    fun configValidationHandlesDisabledAndInvalidUrls() {
        val disabled = TopUpConfig(enabled = false)
        assertTrue(TopUpConfigValidator.validate(disabled).isValid)
        assertFalse(TopUpConfigValidator.isKioskUsable(disabled))

        val valid = TopUpConfig(
            enabled = true,
            paymentUrl = "HTTPS://example.com/pay",
            paymentDisplayName = "  Kiosk Pay  ",
            kioskInstructions = "Scan and pay.",
            currency = "eur",
        )
        val normalized = TopUpConfigValidator.normalize(valid)
        assertEquals("https://example.com/pay", normalized.paymentUrl)
        assertEquals("Kiosk Pay", normalized.paymentDisplayName)
        assertEquals("EUR", normalized.currency)
        assertTrue(TopUpConfigValidator.isKioskUsable(valid))

        val invalidUrl = valid.copy(paymentUrl = "http://example.com/pay")
        assertEquals(TopUpUrlError.UNSUPPORTED_SCHEME, TopUpConfigValidator.validate(invalidUrl).urlError)
        assertFalse(TopUpConfigValidator.isKioskUsable(invalidUrl))

        val invalidLimits = valid.copy(minAmount = 20.0, maxAmount = 10.0)
        assertTrue(TopUpConfigValidator.validate(invalidLimits).rangeError)
        val invalidPresets = valid.copy(amountPresets = listOf(5.0, 15.0), maxAmount = 10.0)
        assertTrue(TopUpConfigValidator.validate(invalidPresets).presetsError)
    }

    @Test
    fun presetsParsingAndRequestedAmountLimits() {
        assertEquals(listOf(5.0, 10.0, 20.0), TopUpConfigValidator.parsePresetsInput("5, 10; 20"))
        assertNull(TopUpConfigValidator.parsePresetsInput("5, 5"))
        assertNull(TopUpConfigValidator.parsePresetsInput("5, abc"))
        assertTrue(TopUpConfigValidator.parsePresetsInput("".trim()).isNullOrEmpty())

        val config = TopUpConfig(
            enabled = true,
            paymentUrl = "https://example.com/pay",
            paymentDisplayName = "Pay",
            minAmount = 5.0,
            maxAmount = 50.0,
        )
        assertFalse(TopUpConfigValidator.requestedAmountError(10.0, config))
        assertFalse(TopUpConfigValidator.requestedAmountError(5.0, config))
        assertFalse(TopUpConfigValidator.requestedAmountError(50.0, config))
        assertTrue(TopUpConfigValidator.requestedAmountError(4.99, config))
        assertTrue(TopUpConfigValidator.requestedAmountError(50.01, config))
    }

    @Test
    fun referenceGeneratorProducesValidUppercaseReferences() {
        val generated = List(200) { TopUpReferenceGenerator.generate(Random(42L + it)) }
        assertTrue(generated.all { it.length == TopUpReferenceGenerator.LENGTH })
        assertTrue(generated.all { TopUpReferenceGenerator.isValid(it) })
        assertTrue(generated.all { reference -> reference.all { it in "ABCDEFGHJKLMNPQRSTUVWXYZ23456789" } })
        assertTrue(TopUpReferenceGenerator.isValid("ABCD2345"))
        assertFalse(TopUpReferenceGenerator.isValid("abcd2345"))
        assertFalse(TopUpReferenceGenerator.isValid("ABC"))
    }

    @Test
    fun stateMachineOnlyResolvesPendingRequestsOnce() {
        assertTrue(TopUpRequestStateMachine.canTransition(TopUpRequestStatus.PENDING, TopUpRequestStatus.CONFIRMED))
        assertTrue(TopUpRequestStateMachine.canTransition(TopUpRequestStatus.PENDING, TopUpRequestStatus.REJECTED))
        assertFalse(TopUpRequestStateMachine.canTransition(TopUpRequestStatus.CONFIRMED, TopUpRequestStatus.CONFIRMED))
        assertFalse(TopUpRequestStateMachine.canTransition(TopUpRequestStatus.CONFIRMED, TopUpRequestStatus.REJECTED))
        assertFalse(TopUpRequestStateMachine.canTransition(TopUpRequestStatus.REJECTED, TopUpRequestStatus.CONFIRMED))
        assertFalse(TopUpRequestStateMachine.canResolve(TopUpRequestStatus.CONFIRMED))

        val confirmed = TopUpRequestStateMachine.evaluateConfirm(
            TopUpRequestStatus.PENDING,
            10.5,
            "  TX-123  ",
        )
        assertTrue(confirmed is TopUpResolutionDecision.Allowed)
        val confirmation = (confirmed as TopUpResolutionDecision.Allowed).value
        assertEquals(10.5, confirmation.actualAmount, 0.0)
        assertEquals("TX-123", confirmation.providerTransactionReference)

        val alreadyConfirmed = TopUpRequestStateMachine.evaluateConfirm(
            TopUpRequestStatus.CONFIRMED,
            10.5,
            "TX-123",
        )
        assertEquals(
            TopUpResolutionError.REQUEST_NOT_PENDING,
            (alreadyConfirmed as TopUpResolutionDecision.Denied).error,
        )

        assertEquals(
            TopUpResolutionError.INVALID_AMOUNT,
            (TopUpRequestStateMachine.evaluateConfirm(TopUpRequestStatus.PENDING, 0.0, "TX") as TopUpResolutionDecision.Denied).error,
        )
        assertEquals(
            TopUpResolutionError.MISSING_PROVIDER_REFERENCE,
            (TopUpRequestStateMachine.evaluateConfirm(TopUpRequestStatus.PENDING, 5.0, " ") as TopUpResolutionDecision.Denied).error,
        )
        assertEquals(
            TopUpResolutionError.PROVIDER_REFERENCE_TOO_LONG,
            (TopUpRequestStateMachine.evaluateConfirm(
                TopUpRequestStatus.PENDING,
                5.0,
                "x".repeat(TopUpRequestStateMachine.MAX_PROVIDER_REFERENCE_LENGTH + 1),
            ) as TopUpResolutionDecision.Denied).error,
        )

        val rejected = TopUpRequestStateMachine.evaluateReject(TopUpRequestStatus.PENDING, "  No payment  ")
        val rejection = (rejected as TopUpResolutionDecision.Allowed).value
        assertEquals("No payment", rejection.reason)
        assertEquals(
            TopUpResolutionError.MISSING_REJECTION_REASON,
            (TopUpRequestStateMachine.evaluateReject(TopUpRequestStatus.PENDING, "") as TopUpResolutionDecision.Denied).error,
        )
        assertEquals(
            TopUpResolutionError.REQUEST_NOT_PENDING,
            (TopUpRequestStateMachine.evaluateReject(TopUpRequestStatus.REJECTED, "again") as TopUpResolutionDecision.Denied).error,
        )
        assertNotNull(confirmed)
    }

    @Test
    fun applyCreditRoundsToCents() {
        assertEquals(12.5, TopUpRequestStateMachine.applyCredit(5.0, 7.5), 0.0)
        assertEquals(0.3, TopUpRequestStateMachine.applyCredit(0.1, 0.2), 0.0)
    }
}
