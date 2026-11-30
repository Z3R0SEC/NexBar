package com.example.database

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "history_entries")
data class HistoryEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val toolId: String,
    val toolName: String,
    val targetHost: String,
    val method: String = "",
    val url: String = "",
    val statusCode: Int? = null,
    val durationMs: Long = 0,
    val summary: String,
    val requestHeadersJson: String = "[]",
    val requestBody: String = "",
    val queryParamsJson: String = "[]",
    val bodyType: String = "RAW",
    val userAgent: String = "",
    val followRedirects: Boolean = true,
    val hasSensitiveData: Boolean = false,
    val encryptedSensitivePayload: String = "",
    val isFavorite: Boolean = false,
    val workspaceId: Long = 1L,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "workspaces")
data class WorkspaceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val description: String = "",
    val authorizedDomain: String = "",
    val notes: String = "",
    val findings: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "snippets")
data class SnippetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val category: String,
    val content: String,
    val notes: String = "",
    val isFavorite: Boolean = false,
    val isBuiltInTemplate: Boolean = false,
    val workspaceId: Long = 1L,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "saved_requests")
data class SavedRequestEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val workspaceId: Long = 1L,
    val name: String,
    val method: String,
    val url: String,
    val queryParamsJson: String = "[]",
    val headersJson: String = "[]",
    val bodyType: String = "RAW",
    val bodyContent: String = "",
    val userAgent: String = "",
    val timeoutSeconds: Int = 15,
    val followRedirects: Boolean = true,
    val hasSensitiveData: Boolean = false,
    val encryptedSensitivePayload: String = "",
    val createdAt: Long = System.currentTimeMillis()
)
