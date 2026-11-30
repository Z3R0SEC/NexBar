package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.NexbarRepository
import com.example.database.NexbarDatabase
import com.example.database.SnippetEntity
import com.example.database.WorkspaceEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    private lateinit var context: Context
    private lateinit var database: NexbarDatabase
    private lateinit var repository: NexbarRepository

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, NexbarDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = NexbarRepository(
            historyDao = database.historyDao(),
            workspaceDao = database.workspaceDao(),
            snippetDao = database.snippetDao(),
            savedRequestDao = database.savedRequestDao()
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `app identity string matches NEXBAR`() {
        val appName = context.getString(R.string.app_name)
        assertEquals("NEXBAR", appName)
        assertEquals("NEXBAR · Developed by Motadev", context.getString(R.string.footer_brand))
    }

    @Test
    fun `database seeds default workspace and safe snippet templates`() = runTest {
        NexbarDatabase.seedInitialData(database)
        val workspaces = repository.allWorkspaces.first()
        val snippets = repository.allSnippets.first()

        assertTrue(workspaces.isNotEmpty())
        assertEquals("Default Research", workspaces.first().name)
        assertTrue(snippets.isNotEmpty())
        assertTrue(snippets.all { it.isBuiltInTemplate })
    }

    @Test
    fun `history redacts sensitive auth headers by default and encrypts only on explicit opt-in`() = runTest {
        repository.recordHistory(
            toolId = "http_lab",
            toolName = "HTTP Request Lab",
            targetHost = "api.example.com",
            method = "POST",
            url = "https://api.example.com/auth",
            statusCode = 200,
            durationMs = 42,
            summary = "200 OK",
            headers = listOf("Authorization" to "Bearer top-secret-token"),
            body = """{"password":"secret123"}""",
            persistSensitiveData = false
        )

        val entries = repository.allHistory.first()
        assertEquals(1, entries.size)
        val defaultEntry = entries[0]
        assertFalse(defaultEntry.hasSensitiveData)
        assertFalse(defaultEntry.requestHeadersJson.contains("top-secret-token"))
        assertFalse(defaultEntry.requestBody.contains("secret123"))

        // Opt-in encrypted storage
        repository.recordHistory(
            toolId = "http_lab",
            toolName = "HTTP Request Lab",
            targetHost = "api.example.com",
            method = "POST",
            url = "https://api.example.com/auth",
            statusCode = 200,
            durationMs = 40,
            summary = "200 OK",
            headers = listOf("Authorization" to "Bearer top-secret-token"),
            body = """{"password":"secret123"}""",
            persistSensitiveData = true
        )

        val allEntries = repository.allHistory.first()
        val encryptedEntry = allEntries.first { it.hasSensitiveData }
        assertFalse(encryptedEntry.encryptedSensitivePayload.contains("top-secret-token"))
        val decrypted = repository.decryptSensitiveHistoryPayload(encryptedEntry)
        assertNotNull(decrypted)
        assertEquals("Bearer top-secret-token", decrypted!!.first[0].second)
        assertTrue(decrypted.second.contains("secret123"))
    }

    @Test
    fun `workspaces snippets and saved requests persist and delete cleanly`() = runTest {
        val wsId = repository.saveWorkspace(
            WorkspaceEntity(
                name = "Staging Audit",
                description = "Internal API checks",
                authorizedDomain = "staging.motadev.local"
            )
        )
        assertTrue(wsId > 0)

        val snippetId = repository.saveSnippet(
            SnippetEntity(
                title = "Health Probe",
                category = "HTTP Diagnostics",
                content = "GET /health HTTP/1.1",
                workspaceId = wsId
            )
        )
        assertTrue(snippetId > 0)

        repository.saveHttpRequest(
            workspaceId = wsId,
            name = "Check Health",
            method = "GET",
            url = "https://staging.motadev.local/health",
            queryParams = emptyList(),
            headers = emptyList(),
            bodyType = "RAW",
            bodyContent = "",
            userAgent = "NEXBAR/1.0",
            timeoutSeconds = 15,
            followRedirects = true,
            persistSensitiveData = false
        )

        val saved = repository.savedRequestsForWorkspace(wsId).first()
        assertEquals(1, saved.size)
        assertEquals("Check Health", saved[0].name)

        repository.clearAllHistory()
        assertEquals(0, repository.allHistory.first().size)
    }
}
