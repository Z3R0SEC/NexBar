package com.example.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

@Database(
    entities = [
        HistoryEntryEntity::class,
        WorkspaceEntity::class,
        SnippetEntity::class,
        SavedRequestEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class NexbarDatabase : RoomDatabase() {
    abstract fun historyDao(): HistoryDao
    abstract fun workspaceDao(): WorkspaceDao
    abstract fun snippetDao(): SnippetDao
    abstract fun savedRequestDao(): SavedRequestDao

    companion object {
        @Volatile
        private var INSTANCE: NexbarDatabase? = null
        private val seedMutex = Mutex()

        fun getInstance(context: Context): NexbarDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    NexbarDatabase::class.java,
                    "nexbar_toolkit.db"
                )
                    .addCallback(object : Callback() {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            super.onCreate(db)
                            CoroutineScope(Dispatchers.IO).launch {
                                INSTANCE?.let { seedInitialData(it) }
                            }
                        }
                    })
                    .build()
                    .also { INSTANCE = it }
            }
        }

        suspend fun seedInitialData(db: NexbarDatabase) = seedMutex.withLock {
            if (db.workspaceDao().count() == 0) {
                db.workspaceDao().insert(
                    WorkspaceEntity(
                        id = 1L,
                        name = "Default Research",
                        description = "General diagnostics, API inspection, and local training labs.",
                        authorizedDomain = "localhost",
                        notes = "Use workspaces to organize authorized target domains, notes, and saved requests."
                    )
                )
            }
            if (db.snippetDao().count() == 0) {
                defaultSafeTemplates().forEach { db.snippetDao().insert(it) }
            }
        }

        fun defaultSafeTemplates(): List<SnippetEntity> = listOf(
            SnippetEntity(
                title = "JSON API Health Check Body",
                category = "HTTP Diagnostics",
                content = """{"check": "health", "client": "NEXBAR", "timestamp": 0}""",
                notes = "Safe sample JSON payload for verifying REST endpoint content negotiation and schema validation.",
                isBuiltInTemplate = true
            ),
            SnippetEntity(
                title = "Standard Diagnostic Headers",
                category = "HTTP Diagnostics",
                content = "Accept: application/json\nCache-Control: no-cache\nX-Diagnostic-Client: NEXBAR",
                notes = "Non-sensitive headers for testing cache behavior and JSON API responses.",
                isBuiltInTemplate = true
            ),
            SnippetEntity(
                title = "URL Encoding Boundary Probe [Training Lab]",
                category = "Input Validation",
                content = "q=alpha%20beta&unicode=%E2%9C%93&empty=&reserved=%26%3D%3F",
                notes = "Sample Template — For authorized local training labs only. Tests server URL decoding and parameter parsing edge cases.",
                isBuiltInTemplate = true
            ),
            SnippetEntity(
                title = "HTML Escaping Reflection Check [Training Lab]",
                category = "Input Validation",
                content = "<nexbar-probe data-test=\"escaped\">check</nexbar-probe>",
                notes = "Sample Template — For authorized local training labs only. Benign custom tag to verify HTML entity encoding in output templates.",
                isBuiltInTemplate = true
            ),
            SnippetEntity(
                title = "SQL Parameterization Verification [Training Lab]",
                category = "Input Validation",
                content = "search=O'Reilly & Sons; -- check",
                notes = "Sample Template — For authorized local training labs only. Tests whether an endpoint safely handles apostrophes and SQL-significant punctuation.",
                isBuiltInTemplate = true
            )
        )
    }
}
