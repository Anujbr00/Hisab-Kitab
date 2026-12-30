package com.example

import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.AccountClient
import com.example.data.AccountError
import com.example.data.AppCurrency
import com.example.data.AppThemeMode
import com.example.data.CloudConnection
import com.example.data.CloudSocialApi
import com.example.data.DebtEntity
import com.example.data.GroupEntity
import com.example.data.HisabDatabase
import com.example.data.HisabRepository
import com.example.data.MainTab
import com.example.data.PersonEntity
import com.example.data.UserPreferencesRepository
import java.io.File
import com.example.ui.components.FloatingBottomNav
import com.example.ui.components.LocalReducedMotion
import com.example.ui.sheets.CloudSocialSheet
import com.example.ui.theme.HisabKitabTheme
import com.example.viewmodel.HisabUiState
import com.example.viewmodel.HisabViewModel
import kotlin.math.abs
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h915dp-xxhdpi")
class AvatarConnectionsAndNavTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun parseConnectionJson_readsOptionalAvatarUrlAndPresetSafely() {
        val withUrl = CloudSocialApi.parseConnectionJson(
            JSONObject()
                .put("id", "c1")
                .put("user_id", "u1")
                .put("public_id", "HK-2QA5CU")
                .put("display_name", "Anuj Kumar")
                .put("status", "accepted")
                .put("direction", "outgoing")
                .put("avatar_url", "https://cdn.example.com/anuj.jpg")
                .put("avatar_preset", "male_04")
        )
        assertEquals("https://cdn.example.com/anuj.jpg", withUrl.avatarUrl)
        assertEquals("male_04", withUrl.avatarPreset)

        val withPhotoUrl = CloudSocialApi.parseConnectionJson(
            JSONObject()
                .put("id", "c2")
                .put("user_id", "u2")
                .put("public_id", "HK-999999")
                .put("display_name", "Riya")
                .put("status", "accepted")
                .put("direction", "incoming")
                .put("avatar_url", JSONObject.NULL)
                .put("photo_url", "https://cdn.example.com/riya.jpg")
                .put("avatar_preset", "female_02")
        )
        assertEquals("https://cdn.example.com/riya.jpg", withPhotoUrl.avatarUrl)
        assertEquals("female_02", withPhotoUrl.avatarPreset)

        val invalid = CloudSocialApi.parseConnectionJson(
            JSONObject()
                .put("id", "c3")
                .put("user_id", "u3")
                .put("public_id", "HK-111111")
                .put("display_name", "Aizen")
                .put("status", "accepted")
                .put("direction", "outgoing")
                .put("avatar_url", "file:///etc/passwd")
                .put("avatar_preset", "not_a_real_preset")
        )
        assertEquals("", invalid.avatarUrl)
        assertEquals("", invalid.avatarPreset)
    }

    @Test
    fun syncAcceptedConnections_addsPeopleWithoutDebts_andClearsFakeAvatars() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, HisabDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = HisabRepository(db.dao(), UserPreferencesRepository(context), db)
            // Seed an existing verified contact with an old randomly-hashed preset.
            db.dao().insertPerson(
                PersonEntity(
                    id = "existing_anuj",
                    name = "Anuj",
                    verified = true,
                    profileAvatarKey = "female_05",
                    publicId = "HK-2QA5CU"
                )
            )

            val connections = listOf(
                CloudConnection(
                    id = "conn_anuj",
                    userId = "u_anuj",
                    publicId = "HK-2QA5CU",
                    displayName = "Anuj Kumar",
                    status = "accepted",
                    direction = "outgoing",
                    avatarPreset = "",
                    avatarUrl = ""
                ),
                CloudConnection(
                    id = "conn_riya",
                    userId = "u_riya",
                    publicId = "HK-RIYA01",
                    displayName = "Riya Sharma",
                    status = "accepted",
                    direction = "incoming",
                    avatarPreset = "female_03",
                    avatarUrl = "https://cdn.example.com/riya.jpg"
                ),
                CloudConnection(
                    id = "conn_pending",
                    userId = "u_pending",
                    publicId = "HK-PEND01",
                    displayName = "Pending User",
                    status = "pending",
                    direction = "outgoing"
                ),
                CloudConnection(
                    id = "conn_self",
                    userId = "u_self",
                    publicId = "HK-SELF01",
                    displayName = "Me",
                    status = "accepted",
                    direction = "outgoing"
                )
            )

            val changed = repo.syncAcceptedConnections(connections, myPublicId = "HK-SELF01")
            assertEquals(2, changed)

            val people = db.dao().observePeople().first()
            assertEquals(2, people.size)

            val anuj = people.first { it.publicId == "HK-2QA5CU" }
            assertEquals("existing_anuj", anuj.id)
            assertEquals("Anuj Kumar", anuj.name)
            assertEquals("", anuj.profileAvatarKey) // cleared stale random preset

            val riya = people.first { it.publicId == "HK-RIYA01" }
            assertEquals("Riya Sharma", riya.name)
            assertTrue(riya.verified)
            assertEquals("https://cdn.example.com/riya.jpg", riya.profileAvatarKey)

            // Manually adding the same publicId must reuse the existing row instead of duplicating.
            val deduped = repo.addPerson(name = "Anuj Kumar", verified = true, publicId = "hk-2qa5cu")
            assertEquals("existing_anuj", deduped.id)
            assertEquals(2, db.dao().observePeople().first().size)
        } finally {
            db.close()
        }
    }

    @Test
    fun cloudSocialTopTabs_activePillAlignsFlushWithLeftAndRightEdges() {
        composeRule.setContent {
            HisabKitabTheme(
                themeMode = AppThemeMode.DARK,
                appCurrency = AppCurrency.INR,
                reducedMotion = true
            ) {
                CompositionLocalProvider(LocalReducedMotion provides true) {
                    CloudSocialSheet(
                        publicId = "HK-4FV75B",
                        socialState = HisabViewModel.CloudSocialState(),
                        onClose = {},
                        onRefresh = {},
                        onLookup = {},
                        onClearLookup = {},
                        onSendRequest = {},
                        onRespondConnection = { _, _ -> },
                        onSendSharedDebt = { _, _, _, _ -> },
                        onRespondSharedDebt = { _, _, _, _, _ -> },
                        onSendSharedSettlement = { _, _, _, _ -> },
                        ledger = HisabUiState(),
                        account = "u_me",
                        onMatch = { _, _, _ -> },
                        onRespondSharedSettlement = { _, _, _, _, _ -> },
                        onOpenInboxItem = {}
                    )
                }
            }
        }

        // Inbox tab selected: left edge must sit flush at screen gutter (24dp) + pill padding (4dp) = 28dp.
        val tab0Bounds = composeRule.onNodeWithTag("cloud_social_tab_0").getUnclippedBoundsInRoot()
        assertTrue(
            "Expected Inbox tab left edge ~28dp, got ${tab0Bounds.left}",
            abs(tab0Bounds.left.value - 28f) <= 2f
        )

        // Switch to Shared tab: right edge must sit flush at 411dp - 24dp - 4dp = 383dp.
        composeRule.onNodeWithTag("cloud_social_tab_2").performClick()
        composeRule.waitForIdle()
        val tab2Bounds = composeRule.onNodeWithTag("cloud_social_tab_2").getUnclippedBoundsInRoot()
        assertTrue(
            "Expected Shared tab right edge ~383dp, got ${tab2Bounds.right}",
            abs(tab2Bounds.right.value - 383f) <= 2f
        )
    }

    @Test
    fun floatingBottomNav_switchesAcrossAllFourUpdatedTabs() {
        var active by mutableStateOf(MainTab.HOME)
        composeRule.setContent {
            HisabKitabTheme(
                themeMode = AppThemeMode.DARK,
                appCurrency = AppCurrency.INR,
                reducedMotion = true
            ) {
                CompositionLocalProvider(LocalReducedMotion provides true) {
                    FloatingBottomNav(
                        activeTab = active,
                        onSelectTab = { active = it },
                        onAddClick = {}
                    )
                }
            }
        }

        composeRule.onNodeWithTag("nav_bills").performClick()
        assertEquals(MainTab.BILLS, active)
        composeRule.onNodeWithTag("nav_people").performClick()
        assertEquals(MainTab.PEOPLE, active)
        composeRule.onNodeWithTag("nav_spending").performClick()
        assertEquals(MainTab.SPENDING, active)
        composeRule.onNodeWithTag("nav_home").performClick()
        assertEquals(MainTab.HOME, active)
    }

    @Test
    fun parseAvatarUrl_resolvesRelativeServerPaths() {
        val resolved = CloudSocialApi.parseAvatarUrl(
            JSONObject().put("avatar_url", "/api/v1/cloud/avatars/anuj_123.jpg"),
            origin = "https://hisabkitab.env.pm"
        )
        assertEquals("https://hisabkitab.env.pm/api/v1/cloud/avatars/anuj_123.jpg", resolved)
    }

    @Test
    fun uploadAvatar_fallsBackToFileFieldWhenServerRequestsIt() = runBlocking {
        val fields = mutableListOf<String>()
        val fake = object : AccountClient("https://hisabkitab.env.pm/api/v1") {
            override suspend fun uploadMultipart(
                path: String,
                fieldName: String,
                fileName: String,
                bytes: ByteArray,
                contentType: String,
                token: String?,
                method: String
            ): JSONObject {
                fields.add("$method $path:$fieldName")
                if (fieldName == "avatar") {
                    throw AccountError(422, "Missing multipart field 'file'", "VALIDATION_ERROR")
                }
                return JSONObject().put("avatar_url", "/api/v1/cloud/avatars/ok.jpg")
            }
        }
        val data = CloudSocialApi.uploadAvatar(fake, "tok", byteArrayOf(1, 2, 3))
        assertEquals(listOf("POST cloud/me/avatar:avatar", "POST cloud/me/avatar:file"), fields)
        assertEquals(
            "https://hisabkitab.env.pm/api/v1/cloud/avatars/ok.jpg",
            CloudSocialApi.parseAvatarUrl(data, fake.resolveOrigin())
        )
    }

    @Test
    fun refreshSession_autoUploadsLocalPhotoWhenServerHasNoAvatarUrl_andDeleteClearsIt() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, HisabDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val prefs = UserPreferencesRepository(context)
        val repo = HisabRepository(db.dao(), prefs, db, ledgerSync = null)
        val tempFile = File.createTempFile("avatar_test_", ".jpg", context.cacheDir).apply {
            writeBytes(byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte()))
        }
        val calls = mutableListOf<String>()
        val fake = object : AccountClient("https://hisabkitab.env.pm/api/v1") {
            override suspend fun request(
                path: String,
                body: JSONObject?,
                token: String?,
                method: String
            ): JSONObject {
                calls.add("$method $path")
                return when ("$method $path") {
                    "GET cloud/me" -> JSONObject()
                        .put("user_id", "u_me")
                        .put("public_id", "HK-2QA5CU")
                        .put("avatar_url", JSONObject.NULL)
                    "DELETE cloud/me/avatar" -> JSONObject().put("deleted", true)
                    else -> JSONObject()
                }
            }

            override suspend fun uploadMultipart(
                path: String,
                fieldName: String,
                fileName: String,
                bytes: ByteArray,
                contentType: String,
                token: String?,
                method: String
            ): JSONObject {
                calls.add("$method $path:$fieldName")
                return JSONObject().put("avatar_url", "/api/v1/cloud/avatars/u_me.jpg")
            }
        }
        repo.authApi = fake

        try {
            prefs.setSignedInSession("anuj@example.com", "Anuj", "tok_live", "u_me", "HK-2QA5CU")
            prefs.setAvatar("", tempFile.absolutePath)

            repo.refreshSession()
            assertEquals("https://hisabkitab.env.pm/api/v1/cloud/avatars/u_me.jpg", prefs.prefsFlow.first().avatarUrl)
            assertTrue(calls.contains("POST cloud/me/avatar:avatar"))

            repo.deleteCloudAvatar()
            assertEquals("", prefs.prefsFlow.first().avatarUrl)
            assertTrue(calls.contains("DELETE cloud/me/avatar"))
        } finally {
            tempFile.delete()
            prefs.clearSignedInSession()
            db.close()
        }
    }

    @Test
    fun deduplicateVerifiedPeople_mergesDuplicatesAndPreservesDebtsAndGroupLinks() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, HisabDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = db.dao()
            dao.insertPerson(
                PersonEntity(
                    id = "p_anuj_with_debt",
                    name = "Anuj Kumar",
                    verified = true,
                    profileAvatarKey = "https://hisabkitab.env.pm/api/v1/cloud/avatars/anuj.jpg",
                    publicId = "HK-2QA5CU",
                    createdAt = 200L
                )
            )
            dao.insertPerson(
                PersonEntity(
                    id = "p_anuj_empty",
                    name = "Anuj Kumar",
                    verified = true,
                    profileAvatarKey = "https://hisabkitab.env.pm/api/v1/cloud/avatars/anuj.jpg",
                    publicId = "hk-2qa5cu",
                    createdAt = 100L
                )
            )
            dao.insertDebt(
                DebtEntity(
                    id = "d_on_extra",
                    personId = "p_anuj_empty",
                    dir = "they_owe",
                    amount = 20.0,
                    date = "2026-12-30",
                    note = "Tea",
                    verifiedStatus = "confirmed",
                    currencyCode = "INR"
                )
            )
            dao.insertDebt(
                DebtEntity(
                    id = "d_on_canonical_1",
                    personId = "p_anuj_with_debt",
                    dir = "they_owe",
                    amount = 10.0,
                    date = "2026-12-29",
                    note = "Snack",
                    verifiedStatus = "confirmed",
                    currencyCode = "INR"
                )
            )
            dao.insertDebt(
                DebtEntity(
                    id = "d_on_canonical_2",
                    personId = "p_anuj_with_debt",
                    dir = "they_owe",
                    amount = 15.0,
                    date = "2026-12-29",
                    note = "Coffee",
                    verifiedStatus = "confirmed",
                    currencyCode = "INR"
                )
            )
            dao.insertGroup(
                GroupEntity(
                    id = "g_trip",
                    name = "Trip",
                    type = "trip",
                    icon = "flight",
                    membersCsv = "You||Anuj Kumar",
                    contactLinks = JSONObject().put("Anuj Kumar", "p_anuj_empty").toString()
                )
            )

            val repo = HisabRepository(dao, UserPreferencesRepository(context), db)
            val removed = repo.deduplicateVerifiedPeople()
            assertEquals(1, removed)

            val people = dao.observePeople().first()
            assertEquals(1, people.size)
            assertEquals("p_anuj_with_debt", people.single().id)
            assertEquals("HK-2QA5CU", people.single().publicId)

            val debts = dao.observeDebts().first()
            assertEquals(3, debts.size)
            assertTrue(debts.all { it.personId == "p_anuj_with_debt" })
            assertEquals(45.0, debts.sumOf { it.amount }, 0.001)

            val groupLinks = JSONObject(dao.observeGroups().first().single().contactLinks)
            assertEquals("p_anuj_with_debt", groupLinks.getString("Anuj Kumar"))
        } finally {
            db.close()
        }
    }
}
