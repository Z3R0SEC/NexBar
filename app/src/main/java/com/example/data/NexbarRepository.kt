package com.example.data

import com.example.database.HistoryDao
import com.example.database.HistoryEntryEntity
import com.example.database.SavedRequestDao
import com.example.database.SavedRequestEntity
import com.example.database.SnippetDao
import com.example.database.SnippetEntity
import com.example.database.WorkspaceDao
import com.example.database.WorkspaceEntity
import com.example.utils.CryptoKeystoreHelper
import com.example.utils.SensitiveDataSanitizer
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray
import org.json.JSONObject

class NexbarRepository(
    private val historyDao: HistoryDao,
    private val workspaceDao: WorkspaceDao,
    private val snippetDao: SnippetDao,
    private val savedRequestDao: SavedRequestDao
) {
    val allHistory: Flow<List<HistoryEntryEntity>> = historyDao.getAllHistory()
    val recentHttpHistory: Flow<List<HistoryEntryEntity>> = historyDao.getRecentHttpHistory(5)
    val allWorkspaces: Flow<List<WorkspaceEntity>> = workspaceDao.getAllWorkspaces()
    val allSnippets: Flow<List<SnippetEntity>> = snippetDao.getAllSnippets()
    val allSavedRequests: Flow<List<SavedRequestEntity>> = savedRequestDao.getAllSavedRequests()

    fun savedRequestsForWorkspace(workspaceId: Long): Flow<List<SavedRequestEntity>> =
        savedRequestDao.getRequestsForWorkspace(workspaceId)

    suspend fun recordHistory(
        toolId: String,
        toolName: String,
        targetHost: String,
        method: String = "",
        url: String = "",
        statusCode: Int? = null,
        durationMs: Long = 0,
        summary: String,
        headers: List<Pair<String, String>> = emptyList(),
        queryParams: List<Pair<String, String>> = emptyList(),
        bodyType: String = "RAW",
        body: String = "",
        userAgent: String = "",
        followRedirects: Boolean = true,
        persistSensitiveData: Boolean = false,
        workspaceId: Long = 1L
    ): Long {
        val containsSensitive = SensitiveDataSanitizer.containsSensitiveData(headers, body)
        val safeHeaders = SensitiveDataSanitizer.redactHeaders(headers)
        val safeBody = SensitiveDataSanitizer.redactBody(body)

        val encryptedPayload = if (containsSensitive && persistSensitiveData) {
            val sensitiveJson = JSONObject().apply {
                put("headers", pairsToJsonArray(headers))
                put("body", body)
            }.toString()
            CryptoKeystoreHelper.encrypt(sensitiveJson)
        } else {
            ""
        }

        val entry = HistoryEntryEntity(
            toolId = toolId,
            toolName = toolName,
            targetHost = targetHost,
            method = method,
            url = url,
            statusCode = statusCode,
            durationMs = durationMs,
            summary = summary,
            requestHeadersJson = pairsToJsonArray(safeHeaders).toString(),
            requestBody = safeBody,
            queryParamsJson = pairsToJsonArray(queryParams).toString(),
            bodyType = bodyType,
            userAgent = userAgent,
            followRedirects = followRedirects,
            hasSensitiveData = containsSensitive && persistSensitiveData,
            encryptedSensitivePayload = encryptedPayload,
            workspaceId = workspaceId
        )
        return historyDao.insert(entry)
    }

    fun decryptSensitiveHistoryPayload(entry: HistoryEntryEntity): Pair<List<Pair<String, String>>, String>? {
        if (!entry.hasSensitiveData || entry.encryptedSensitivePayload.isBlank()) return null
        return try {
            val decrypted = CryptoKeystoreHelper.decrypt(entry.encryptedSensitivePayload)
            val obj = JSONObject(decrypted)
            val headers = jsonArrayToPairs(obj.optJSONArray("headers"))
            val body = obj.optString("body", "")
            headers to body
        } catch (_: Exception) {
            null
        }
    }

    suspend fun toggleHistoryFavorite(id: Long, current: Boolean) {
        historyDao.setFavorite(id, !current)
    }

    suspend fun deleteHistoryEntry(id: Long) {
        historyDao.deleteById(id)
    }

    suspend fun clearAllHistory() {
        historyDao.clearAll()
    }

    suspend fun saveWorkspace(workspace: WorkspaceEntity): Long {
        return workspaceDao.insert(workspace)
    }

    suspend fun updateWorkspace(workspace: WorkspaceEntity) {
        workspaceDao.update(workspace)
    }

    suspend fun deleteWorkspace(workspace: WorkspaceEntity) {
        workspaceDao.delete(workspace)
    }

    suspend fun saveSnippet(snippet: SnippetEntity): Long = snippetDao.insert(snippet)
    suspend fun updateSnippet(snippet: SnippetEntity) = snippetDao.update(snippet)
    suspend fun deleteSnippet(snippet: SnippetEntity) = snippetDao.delete(snippet)
    suspend fun toggleSnippetFavorite(id: Long, current: Boolean) = snippetDao.setFavorite(id, !current)

    suspend fun saveHttpRequest(
        workspaceId: Long,
        name: String,
        method: String,
        url: String,
        queryParams: List<Pair<String, String>>,
        headers: List<Pair<String, String>>,
        bodyType: String,
        bodyContent: String,
        userAgent: String,
        timeoutSeconds: Int,
        followRedirects: Boolean,
        persistSensitiveData: Boolean
    ): Long {
        val containsSensitive = SensitiveDataSanitizer.containsSensitiveData(headers, bodyContent)
        val safeHeaders = SensitiveDataSanitizer.redactHeaders(headers)
        val safeBody = SensitiveDataSanitizer.redactBody(bodyContent)
        val encrypted = if (containsSensitive && persistSensitiveData) {
            val json = JSONObject().apply {
                put("headers", pairsToJsonArray(headers))
                put("body", bodyContent)
            }.toString()
            CryptoKeystoreHelper.encrypt(json)
        } else {
            ""
        }
        return savedRequestDao.insert(
            SavedRequestEntity(
                workspaceId = workspaceId,
                name = name,
                method = method,
                url = url,
                queryParamsJson = pairsToJsonArray(queryParams).toString(),
                headersJson = pairsToJsonArray(safeHeaders).toString(),
                bodyType = bodyType,
                bodyContent = safeBody,
                userAgent = userAgent,
                timeoutSeconds = timeoutSeconds,
                followRedirects = followRedirects,
                hasSensitiveData = containsSensitive && persistSensitiveData,
                encryptedSensitivePayload = encrypted
            )
        )
    }

    suspend fun deleteSavedRequest(request: SavedRequestEntity) = savedRequestDao.delete(request)

    companion object {
        fun pairsToJsonArray(pairs: List<Pair<String, String>>): JSONArray {
            val arr = JSONArray()
            pairs.forEach { (k, v) ->
                arr.put(JSONObject().apply {
                    put("key", k)
                    put("value", v)
                })
            }
            return arr
        }

        fun jsonArrayToPairs(array: JSONArray?): List<Pair<String, String>> {
            if (array == null) return emptyList()
            val list = mutableListOf<Pair<String, String>>()
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                list.add(obj.optString("key", "") to obj.optString("value", ""))
            }
            return list
        }

        fun parsePairsJson(rawJson: String): List<Pair<String, String>> {
            return try {
                jsonArrayToPairs(JSONArray(rawJson))
            } catch (_: Exception) {
                emptyList()
            }
        }
    }
}
