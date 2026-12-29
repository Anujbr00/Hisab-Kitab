package com.example

import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.AccountClient
import com.example.data.AccountError
import com.example.data.AppCurrency
import com.example.data.AppThemeMode
import com.example.data.AuthResult
import com.example.data.HisabDatabase
import com.example.data.HisabRepository
import com.example.data.ResendVerificationResult
import com.example.data.UserPreferencesRepository
import com.example.data.VerifyEmailResult
import com.example.ui.components.LocalReducedMotion
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.VerifyEmailScreen
import com.example.ui.theme.HisabKitabTheme
import com.example.viewmodel.HisabViewModel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class EmailVerificationTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val fullHexCode = "0123456789abcdef".repeat(4) // 64-character hex verification token

    private data class RecordedCall(
        val path: String,
        val body: JSONObject?,
        val token: String?,
        val method: String
    )

    private class FakeAuthApi(baseUrl: String = "https://example.test/api/v1") : AccountClient(baseUrl) {
        val calls = mutableListOf<RecordedCall>()
        var handler: suspend (RecordedCall) -> JSONObject = { error("No handler configured for ${it.path}") }

        override suspend fun request(
            path: String,
            body: JSONObject?,
            token: String?,
            method: String
        ): JSONObject {
            val call = RecordedCall(path, body, token, method)
            calls.add(call)
            return handler(call)
        }
    }

    private fun createRepo(api: FakeAuthApi): Triple<HisabDatabase, UserPreferencesRepository, HisabRepository> {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, HisabDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val prefs = UserPreferencesRepository(context)
        val repo = HisabRepository(db.dao(), prefs, db, ledgerSync = null).also {
            it.authApi = api
        }
        runBlocking { prefs.clearSignedInSession() }
        return Triple(db, prefs, repo)
    }

    @After
    fun tearDown() {
        runCatching { Dispatchers.resetMain() }
    }

    @Test
    fun resolveUrl_includesApiV1ExactlyOnce() {
        val withoutSuffix = AccountClient("https://api.hisabkitab.test")
        val withTrailingSlash = AccountClient("https://api.hisabkitab.test/")
        val withApiV1 = AccountClient("https://api.hisabkitab.test/api/v1")
        val withApiV1Slash = AccountClient("https://api.hisabkitab.test/api/v1/")

        assertEquals("https://api.hisabkitab.test/api/v1/auth/verify-email", withoutSuffix.resolveUrl("auth/verify-email"))
        assertEquals("https://api.hisabkitab.test/api/v1/auth/verify-email", withTrailingSlash.resolveUrl("auth/verify-email"))
        assertEquals("https://api.hisabkitab.test/api/v1/auth/verify-email", withApiV1.resolveUrl("auth/verify-email"))
        assertEquals("https://api.hisabkitab.test/api/v1/auth/verify-email", withApiV1Slash.resolveUrl("auth/verify-email"))
        assertEquals("https://api.hisabkitab.test/api/v1/auth/resend-verification", withApiV1.resolveUrl("auth/resend-verification"))
    }

    @Test
    fun signupAndSignIn_routeOnlyOnSpecificErrorCodes() = runBlocking {
        val api = FakeAuthApi()
        val (db, prefs, repo) = createRepo(api)
        try {
            // 1. Signup -> 403 EMAIL_VERIFICATION_REQUIRED
            api.handler = {
                throw AccountError(403, "Please verify your email.", "EMAIL_VERIFICATION_REQUIRED")
            }
            val signupRes = repo.registerAccount("Aarav", "Aarav@Example.com", "strongpass123")
            assertTrue(signupRes is AuthResult.VerificationRequired)
            signupRes as AuthResult.VerificationRequired
            assertEquals("aarav@example.com", signupRes.email)
            assertFalse(signupRes.startCooldown)
            assertFalse(signupRes.deliveryFailed)
            assertNull(prefs.sessionToken())

            // 2. Sign in -> 403 EMAIL_VERIFICATION_REQUIRED
            val loginRes = repo.signIn("aarav@example.com", "strongpass123")
            assertTrue(loginRes is AuthResult.VerificationRequired)
            assertNull(prefs.sessionToken())

            // 3. Unrelated 403 must NOT open verification screen
            api.handler = {
                throw AccountError(403, "Account suspended.", "ACCOUNT_SUSPENDED")
            }
            val other403 = repo.signIn("aarav@example.com", "strongpass123")
            assertTrue(other403 is AuthResult.Error)
            other403 as AuthResult.Error
            assertEquals(403, other403.status)
            assertEquals("ACCOUNT_SUSPENDED", other403.code)

            // 4. 403 without error.code mentioning verify must NOT route on message text
            api.handler = {
                throw AccountError(403, "Please verify your email.", null)
            }
            val noCode403 = repo.signIn("aarav@example.com", "strongpass123")
            assertTrue(noCode403 is AuthResult.Error)

            // 5. VERIFICATION_COOLDOWN offers verify screen with cooldown enabled
            api.handler = {
                throw AccountError(429, "Wait a moment.", "VERIFICATION_COOLDOWN")
            }
            val cooldownRes = repo.signIn("aarav@example.com", "strongpass123")
            assertTrue(cooldownRes is AuthResult.VerificationRequired)
            assertTrue((cooldownRes as AuthResult.VerificationRequired).startCooldown)

            // 6. EMAIL_SEND_FAILED during signup lets user reach verify screen to retry resend
            api.handler = {
                throw AccountError(502, "Could not send email.", "EMAIL_SEND_FAILED")
            }
            val deliveryRes = repo.registerAccount("Aarav", "aarav@example.com", "strongpass123")
            assertTrue(deliveryRes is AuthResult.VerificationRequired)
            assertTrue((deliveryRes as AuthResult.VerificationRequired).deliveryFailed)
        } finally {
            db.close()
        }
    }

    @Test
    fun verifyEmail_trimsFullHexCode_noBearer_neverSignsIn_thenSignInSucceeds() = runBlocking {
        val api = FakeAuthApi()
        val (db, prefs, repo) = createRepo(api)
        try {
            api.handler = { call ->
                when (call.path) {
                    "auth/verify-email" -> {
                        assertEquals("POST", call.method)
                        assertNull(call.token)
                        assertEquals(fullHexCode, call.body?.getString("token"))
                        JSONObject().put("email_verified", true)
                    }
                    "auth/login" -> JSONObject()
                        .put("email", "aarav@example.com")
                        .put("display_name", "Aarav")
                        .put("token", "real_session_tok")
                        .put("user_id", "usr_123")
                        .put("public_id", "HK-123456")
                    else -> error("Unexpected call: ${call.path}")
                }
            }

            // Paste with surrounding spaces and newline
            val verifyRes = repo.verifyEmail("  $fullHexCode \n ")
            assertEquals(VerifyEmailResult.Verified, verifyRes)
            // Must NEVER create a login session from verify-email response
            assertNull(prefs.sessionToken())

            // Happy path: verified user signs in afterward
            val signInRes = repo.signIn("aarav@example.com", "strongpass123")
            assertEquals(AuthResult.Success("aarav@example.com", "Aarav"), signInRes)
            assertEquals("real_session_tok", prefs.sessionToken())
        } finally {
            db.close()
        }
    }

    @Test
    fun verifyEmail_distinctErrorsForInvalidExpiredAndNetworkFailure() = runBlocking {
        val api = FakeAuthApi()
        val (db, _, repo) = createRepo(api)
        try {
            api.handler = { throw AccountError(400, "Bad token", "INVALID_TOKEN") }
            val invalid = repo.verifyEmail(fullHexCode) as VerifyEmailResult.Error

            api.handler = { throw AccountError(410, "Expired token", "TOKEN_EXPIRED") }
            val expired = repo.verifyEmail(fullHexCode) as VerifyEmailResult.Error

            api.handler = { throw IOException("No network") }
            val network = repo.verifyEmail(fullHexCode) as VerifyEmailResult.Error

            assertTrue(invalid.message.contains("isn't valid", ignoreCase = true))
            assertTrue(expired.message.contains("expired", ignoreCase = true))
            assertTrue(network.message.contains("reach HisabKitab", ignoreCase = true))
            assertNotEquals(invalid.message, expired.message)
            assertNotEquals(expired.message, network.message)
        } finally {
            db.close()
        }
    }

    @Test
    fun resendVerification_handlesSentAlreadyVerifiedCooldownAndSendFailed() = runBlocking {
        val api = FakeAuthApi()
        val (db, _, repo) = createRepo(api)
        try {
            api.handler = { call ->
                assertEquals("POST", call.method)
                assertEquals("auth/resend-verification", call.path)
                assertNull(call.token)
                assertEquals("aarav@example.com", call.body?.getString("email"))
                JSONObject().put("email_verified", false)
            }
            assertEquals(ResendVerificationResult.Sent, repo.resendVerification("  Aarav@Example.com "))

            api.handler = { JSONObject().put("email_verified", true) }
            assertEquals(ResendVerificationResult.AlreadyVerified, repo.resendVerification("aarav@example.com"))

            api.handler = { throw AccountError(429, "Too fast", "VERIFICATION_COOLDOWN") }
            assertTrue(repo.resendVerification("aarav@example.com") is ResendVerificationResult.Cooldown)

            api.handler = { throw AccountError(502, "Send failed", "EMAIL_SEND_FAILED") }
            val failed = repo.resendVerification("aarav@example.com")
            assertTrue(failed is ResendVerificationResult.Error)
            assertEquals("EMAIL_SEND_FAILED", (failed as ResendVerificationResult.Error).code)
        } finally {
            db.close()
        }
    }

    @Test
    fun viewModel_preventsDuplicateSubmissions_andHandlesResendCooldownAndAlreadyVerified() = runTest {
        val testDispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(testDispatcher)
        val api = FakeAuthApi()
        val (db, prefs, repo) = createRepo(api)
        try {
            val vm = HisabViewModel(repo)
            val gate = CompletableDeferred<Unit>()
            var verifyCalls = 0
            api.handler = { call ->
                when (call.path) {
                    "auth/verify-email" -> {
                        verifyCalls++
                        gate.await()
                        JSONObject().put("email_verified", true)
                    }
                    "auth/resend-verification" -> {
                        throw AccountError(429, "Wait", "VERIFICATION_COOLDOWN")
                    }
                    else -> error("Unexpected ${call.path}")
                }
            }

            vm.openVerifyEmail("aarav@example.com")
            var verifiedEmail: String? = null
            vm.verifyEmailCode(fullHexCode, "aarav@example.com") { verifiedEmail = it }
            testScheduler.runCurrent()
            // Second tap while in flight must be ignored
            vm.verifyEmailCode(fullHexCode, "aarav@example.com") { verifiedEmail = it }
            assertTrue(vm.verifyLoading.value)
            gate.complete(Unit)
            advanceUntilIdle()

            assertEquals(1, verifyCalls)
            assertEquals("aarav@example.com", verifiedEmail)
            assertEquals(HisabViewModel.EMAIL_VERIFIED_MESSAGE, vm.authInfoMessage.value)
            assertEquals("aarav@example.com", vm.prefilledAuthEmail.value)
            assertNull(vm.pendingVerification.value)
            assertNull(prefs.sessionToken())

            // Resend cooldown sets 60s countdown and prevents a second resend while active
            vm.openVerifyEmail("aarav@example.com")
            var resendCleared = false
            vm.resendVerificationCode("aarav@example.com", { resendCleared = true }, {})
            advanceUntilIdle()
            assertFalse(resendCleared)
            assertTrue(vm.resendCooldownEndsAtMs.value > System.currentTimeMillis() + 50_000L)
            assertEquals(1, api.calls.count { it.path == "auth/resend-verification" })
            // Blocked while cooldown active
            vm.resendVerificationCode("aarav@example.com", {}, {})
            advanceUntilIdle()
            assertEquals(1, api.calls.count { it.path == "auth/resend-verification" })

            // Delivery failure on signup opens verify screen with error notice and 0 automatic resend calls
            api.handler = { throw AccountError(502, "Mail outage", "EMAIL_SEND_FAILED") }
            vm.createAccountWithEmail("Aarav", "fail@example.com", "strongpass123", "strongpass123") {}
            advanceUntilIdle()
            assertEquals("fail@example.com", vm.pendingVerification.value?.email)
            assertTrue(vm.pendingVerification.value?.isErrorNotice == true)
            assertEquals(1, api.calls.count { it.path == "auth/resend-verification" })
        } finally {
            db.close()
        }
    }

    @Test
    fun verifyEmailScreen_pasteFullCode_verifyReturnsToSignIn_andRecomposeNeverAutoResends() {
        var resendCalls = 0
        var verifiedCode: String? = null
        var showVerify by mutableStateOf(true)
        var cooldownEndsAt by mutableStateOf(0L)
        var infoMsg by mutableStateOf<String?>(null)
        var errorMsg by mutableStateOf<String?>(null)
        var prefilledEmail by mutableStateOf("")
        var authInfo by mutableStateOf<String?>(null)
        var forceSignInSignal by mutableIntStateOf(0)

        composeRule.setContent {
            HisabKitabTheme(
                themeMode = AppThemeMode.DARK,
                appCurrency = AppCurrency.INR,
                reducedMotion = true
            ) {
                CompositionLocalProvider(LocalReducedMotion provides true) {
                    if (showVerify) {
                        VerifyEmailScreen(
                            email = "aarav@example.com",
                            isVerifying = false,
                            isResending = false,
                            resendCooldownEndsAtMs = cooldownEndsAt,
                            infoMessage = infoMsg,
                            errorMessage = errorMsg,
                            onClearMessages = {
                                infoMsg = null
                                errorMsg = null
                            },
                            onVerify = { trimmed ->
                                verifiedCode = trimmed
                                showVerify = false
                                prefilledEmail = "aarav@example.com"
                                authInfo = HisabViewModel.EMAIL_VERIFIED_MESSAGE
                                forceSignInSignal++
                            },
                            onResend = { clearCode ->
                                resendCalls++
                                clearCode()
                                infoMsg = HisabViewModel.NEW_CODE_SENT_MESSAGE
                                cooldownEndsAt = System.currentTimeMillis() + 60_000L
                            },
                            onBack = { showVerify = false }
                        )
                    } else {
                        AuthScreen(
                            errorMessage = null,
                            isLoading = false,
                            prefilledEmail = prefilledEmail,
                            infoMessage = authInfo,
                            forceSignInSignal = forceSignInSignal,
                            onClearError = {},
                            onClearInfo = { authInfo = null },
                            onSignIn = { _, _ -> },
                            onCreateAccount = { _, _, _, _ -> },
                            onClose = {}
                        )
                    }
                }
            }
        }

        // Opening screen must NOT send a resend email
        assertEquals(0, resendCalls)
        composeRule.onNodeWithTag("verify_email_address_text").assertIsDisplayed()
        composeRule.onNodeWithText("aarav@example.com").assertIsDisplayed()

        // Simulate resend -> clears old code, shows newest-code hint, keeps code entry enabled, starts cooldown
        composeRule.onNodeWithTag("verify_code_input").performScrollTo().performTextInput("oldcode123")
        composeRule.onNodeWithTag("verify_resend_button").performScrollTo().performClick()
        assertEquals(1, resendCalls)
        composeRule.onNodeWithTag("verify_info_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("verify_code_input").assertIsEnabled()
        composeRule.onNodeWithTag("verify_resend_button").assertIsNotEnabled()

        // Paste full 64-character hex code with leading/trailing whitespace and verify
        composeRule.onNodeWithTag("verify_code_input").performScrollTo().performTextInput("  $fullHexCode  ")
        composeRule.onNodeWithTag("verify_submit_button").performScrollTo().performClick()
        assertEquals(fullHexCode, verifiedCode)

        // Returns to Sign in with email prefilled and success message visible
        composeRule.onNodeWithTag("auth_info_banner").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText(HisabViewModel.EMAIL_VERIFIED_MESSAGE).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("aarav@example.com").performScrollTo().assertIsDisplayed()
        // No extra resend occurred
        assertEquals(1, resendCalls)
    }

    @Test
    fun verifyEmailScreen_rotationPreservesEmailAndCooldown_neverAutoResendsOrPersistsCode() {
        val restorationTester = StateRestorationTester(composeRule)
        var resendCalls = 0
        val initialCooldown = System.currentTimeMillis() + 60_000L

        restorationTester.setContent {
            val savedEmail by rememberSaveable { mutableStateOf("rotate@example.com") }
            val savedCooldown by rememberSaveable { mutableStateOf(initialCooldown) }
            HisabKitabTheme(
                themeMode = AppThemeMode.LIGHT,
                appCurrency = AppCurrency.INR,
                reducedMotion = true
            ) {
                CompositionLocalProvider(LocalReducedMotion provides true) {
                    VerifyEmailScreen(
                        email = savedEmail,
                        isVerifying = false,
                        isResending = false,
                        resendCooldownEndsAtMs = savedCooldown,
                        infoMessage = null,
                        errorMessage = null,
                        onClearMessages = {},
                        onVerify = {},
                        onResend = { resendCalls++ },
                        onBack = {}
                    )
                }
            }
        }

        // Type code before simulated rotation
        composeRule.onNodeWithTag("verify_code_input").performScrollTo().performTextInput(fullHexCode)
        composeRule.onNodeWithTag("verify_resend_button").assertIsNotEnabled()
        assertEquals(0, resendCalls)

        // Simulate Activity recreation / rotation
        restorationTester.emulateSavedInstanceStateRestore()

        // Email and cooldown survive; zero auto-resends; secret code was NOT saved in instance state
        composeRule.onNodeWithText("rotate@example.com").assertIsDisplayed()
        composeRule.onNodeWithTag("verify_resend_button").assertIsNotEnabled()
        composeRule.onNodeWithTag("verify_submit_button").assertIsNotEnabled()
        assertEquals(0, resendCalls)
    }
}
