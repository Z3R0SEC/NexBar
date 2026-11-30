package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.NexbarRepository
import com.example.database.HistoryEntryEntity
import com.example.database.NexbarDatabase
import com.example.database.SavedRequestEntity
import com.example.database.SnippetEntity
import com.example.database.WorkspaceEntity
import com.example.settings.AppSettings
import com.example.settings.SettingsRepository
import com.example.tools.http.HttpClientEngine
import com.example.tools.http.HttpExecutionOutcome
import com.example.tools.http.HttpMethod
import com.example.tools.http.HttpRequestConfig
import com.example.tools.http.HttpResponseResult
import com.example.tools.http.HttpValidationResult
import com.example.tools.http.KeyValueItem
import com.example.tools.http.RequestBodyType
import com.example.ui.theme.AccentColorPreset
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class HttpLabUiState(
    val config: HttpRequestConfig = HttpRequestConfig(
        method = HttpMethod.GET,
        url = "https://httpbin.org/get",
        headers = listOf(KeyValueItem(key = "Accept", value = "application/json"))
    ),
    val isSending: Boolean = false,
    val response: HttpResponseResult? = null,
    val errorTitle: String? = null,
    val errorMessage: String? = null,
    val statusBanner: String? = null
)

class NexbarMainViewModel(application: Application) : AndroidViewModel(application) {
    private val db = NexbarDatabase.getInstance(application)
    val repository = NexbarRepository(
        historyDao = db.historyDao(),
        workspaceDao = db.workspaceDao(),
        snippetDao = db.snippetDao(),
        savedRequestDao = db.savedRequestDao()
    )
    val settingsRepository = SettingsRepository(application)

    val settings: StateFlow<AppSettings> = settingsRepository.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    val allWorkspaces: StateFlow<List<WorkspaceEntity>> = repository.allWorkspaces
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeWorkspace: StateFlow<WorkspaceEntity?> = combine(allWorkspaces, settings) { list, cfg ->
        list.firstOrNull { it.id == cfg.activeWorkspaceId } ?: list.firstOrNull()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val allHistory: StateFlow<List<HistoryEntryEntity>> = repository.allHistory
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentHttpHistory: StateFlow<List<HistoryEntryEntity>> = repository.recentHttpHistory
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allSnippets: StateFlow<List<SnippetEntity>> = repository.allSnippets
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allSavedRequests: StateFlow<List<SavedRequestEntity>> = repository.allSavedRequests
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _httpLabState = MutableStateFlow(HttpLabUiState())
    val httpLabState: StateFlow<HttpLabUiState> = _httpLabState.asStateFlow()

    private var activeHttpJob: Job? = null

    init {
        viewModelScope.launch {
            NexbarDatabase.seedInitialData(db)
            val s = settingsRepository.settingsFlow.first()
            _httpLabState.update { state ->
                state.copy(
                    config = state.config.copy(
                        userAgent = s.defaultUserAgent,
                        timeoutSeconds = s.requestTimeoutSeconds,
                        followRedirects = s.followRedirectsByDefault
                    )
                )
            }
        }
    }

    fun recordToolOpened(toolId: String) {
        viewModelScope.launch {
            settingsRepository.recordToolUsed(toolId)
        }
    }

    fun toggleFavoriteTool(toolId: String) {
        viewModelScope.launch {
            settingsRepository.toggleFavoriteTool(toolId)
        }
    }

    // --- HTTP Lab Actions ---

    fun updateHttpConfig(transform: (HttpRequestConfig) -> HttpRequestConfig) {
        _httpLabState.update { it.copy(config = transform(it.config), statusBanner = null) }
    }

    fun loadConfigIntoHttpLab(config: HttpRequestConfig, banner: String? = null) {
        activeHttpJob?.cancel()
        _httpLabState.update {
            it.copy(
                config = config,
                isSending = false,
                errorTitle = null,
                errorMessage = null,
                statusBanner = banner
            )
        }
    }

    fun sendHttpRequest(saveSensitiveOverride: Boolean? = null) {
        val currentConfig = _httpLabState.value.config
        activeHttpJob?.cancel()
        _httpLabState.update {
            it.copy(
                isSending = true,
                errorTitle = null,
                errorMessage = null,
                statusBanner = null
            )
        }

        activeHttpJob = viewModelScope.launch {
            val outcome = HttpClientEngine.executeRequest(currentConfig)
            val currentSettings = settings.value
            val persistSensitive = saveSensitiveOverride ?: currentSettings.saveSensitiveDataOptIn
            val validatedUrl = (HttpClientEngine.validateRequest(currentConfig) as? HttpValidationResult.Valid)
                ?.finalUrl

            when (outcome) {
                is HttpExecutionOutcome.Success -> {
                    val resp = outcome.response
                    _httpLabState.update {
                        it.copy(
                            isSending = false,
                            response = resp,
                            errorTitle = null,
                            errorMessage = null
                        )
                    }
                    repository.recordHistory(
                        toolId = "http_lab",
                        toolName = "HTTP Request Lab",
                        targetHost = validatedUrl?.host ?: currentConfig.url,
                        method = currentConfig.method.name,
                        url = resp.finalUrl,
                        statusCode = resp.statusCode,
                        durationMs = resp.durationMs,
                        summary = "${resp.statusCode} ${resp.statusMessage} (${resp.sizeBytes} B)",
                        headers = currentConfig.headers.filter { it.enabled && it.key.isNotBlank() }
                            .map { it.key to it.value },
                        queryParams = currentConfig.queryParams.filter { it.enabled && it.key.isNotBlank() }
                            .map { it.key to it.value },
                        bodyType = currentConfig.bodyType.name,
                        body = currentConfig.bodyContent,
                        userAgent = currentConfig.userAgent,
                        followRedirects = currentConfig.followRedirects,
                        persistSensitiveData = persistSensitive,
                        workspaceId = currentSettings.activeWorkspaceId
                    )
                }
                is HttpExecutionOutcome.Failure -> {
                    _httpLabState.update {
                        it.copy(
                            isSending = false,
                            errorTitle = outcome.errorTitle,
                            errorMessage = outcome.errorMessage
                        )
                    }
                    if (validatedUrl != null) {
                        repository.recordHistory(
                            toolId = "http_lab",
                            toolName = "HTTP Request Lab",
                            targetHost = validatedUrl.host,
                            method = currentConfig.method.name,
                            url = validatedUrl.toString(),
                            statusCode = null,
                            durationMs = outcome.durationMs,
                            summary = "${outcome.errorTitle}: ${outcome.errorMessage}",
                            headers = currentConfig.headers.filter { it.enabled && it.key.isNotBlank() }
                                .map { it.key to it.value },
                            queryParams = currentConfig.queryParams.filter { it.enabled && it.key.isNotBlank() }
                                .map { it.key to it.value },
                            bodyType = currentConfig.bodyType.name,
                            body = currentConfig.bodyContent,
                            userAgent = currentConfig.userAgent,
                            followRedirects = currentConfig.followRedirects,
                            persistSensitiveData = persistSensitive,
                            workspaceId = currentSettings.activeWorkspaceId
                        )
                    }
                }
            }
        }
    }

    fun cancelHttpRequest() {
        activeHttpJob?.cancel()
        _httpLabState.update {
            it.copy(
                isSending = false,
                errorTitle = "Request Cancelled",
                errorMessage = "The active HTTP request was cancelled."
            )
        }
    }

    fun saveCurrentRequestToWorkspace(name: String, persistSensitive: Boolean) {
        val cfg = _httpLabState.value.config
        viewModelScope.launch {
            repository.saveHttpRequest(
                workspaceId = settings.value.activeWorkspaceId,
                name = name.ifBlank { "${cfg.method.name} ${cfg.url.take(36)}" },
                method = cfg.method.name,
                url = cfg.url,
                queryParams = cfg.queryParams.filter { it.key.isNotBlank() }.map { it.key to it.value },
                headers = cfg.headers.filter { it.key.isNotBlank() }.map { it.key to it.value },
                bodyType = cfg.bodyType.name,
                bodyContent = cfg.bodyContent,
                userAgent = cfg.userAgent,
                timeoutSeconds = cfg.timeoutSeconds,
                followRedirects = cfg.followRedirects,
                persistSensitiveData = persistSensitive
            )
            _httpLabState.update { it.copy(statusBanner = "Request saved to active workspace.") }
        }
    }

    fun replayHistoryEntry(entry: HistoryEntryEntity) {
        val decrypted = repository.decryptSensitiveHistoryPayload(entry)
        val headers = (decrypted?.first ?: NexbarRepository.parsePairsJson(entry.requestHeadersJson))
            .map { KeyValueItem(key = it.first, value = it.second) }
        val body = decrypted?.second ?: entry.requestBody
        val queryParams = NexbarRepository.parsePairsJson(entry.queryParamsJson)
            .map { KeyValueItem(key = it.first, value = it.second) }
        val method = runCatching { HttpMethod.valueOf(entry.method) }.getOrDefault(HttpMethod.GET)
        val bodyType = runCatching { RequestBodyType.valueOf(entry.bodyType) }.getOrDefault(RequestBodyType.RAW)

        loadConfigIntoHttpLab(
            HttpRequestConfig(
                method = method,
                url = entry.url.ifBlank { "https://${entry.targetHost}" },
                queryParams = queryParams,
                headers = headers,
                bodyType = bodyType,
                bodyContent = body,
                userAgent = entry.userAgent.ifBlank { settings.value.defaultUserAgent },
                timeoutSeconds = settings.value.requestTimeoutSeconds,
                followRedirects = entry.followRedirects
            ),
            banner = "Loaded from history"
        )
    }

    fun loadSavedRequest(req: SavedRequestEntity) {
        val headers = NexbarRepository.parsePairsJson(req.headersJson)
            .map { KeyValueItem(key = it.first, value = it.second) }
        val queryParams = NexbarRepository.parsePairsJson(req.queryParamsJson)
            .map { KeyValueItem(key = it.first, value = it.second) }
        val method = runCatching { HttpMethod.valueOf(req.method) }.getOrDefault(HttpMethod.GET)
        val bodyType = runCatching { RequestBodyType.valueOf(req.bodyType) }.getOrDefault(RequestBodyType.RAW)

        loadConfigIntoHttpLab(
            HttpRequestConfig(
                method = method,
                url = req.url,
                queryParams = queryParams,
                headers = headers,
                bodyType = bodyType,
                bodyContent = req.bodyContent,
                userAgent = req.userAgent.ifBlank { settings.value.defaultUserAgent },
                timeoutSeconds = req.timeoutSeconds,
                followRedirects = req.followRedirects
            ),
            banner = "Loaded '${req.name}'"
        )
    }

    fun extractSetCookieHeadersFromLastResponse(): String {
        val headers = _httpLabState.value.response?.headers ?: return ""
        return headers.filter { it.first.equals("Set-Cookie", ignoreCase = true) }
            .joinToString("\n") { "Set-Cookie: ${it.second}" }
    }

    fun recordToolHistory(
        toolId: String,
        toolName: String,
        targetHost: String,
        summary: String,
        durationMs: Long = 0L,
        statusCode: Int? = null
    ) {
        viewModelScope.launch {
            repository.recordHistory(
                toolId = toolId,
                toolName = toolName,
                targetHost = targetHost,
                statusCode = statusCode,
                durationMs = durationMs,
                summary = summary,
                workspaceId = settings.value.activeWorkspaceId
            )
        }
    }

    // --- History / Snippets / Workspaces / Settings CRUD ---

    fun toggleHistoryFavorite(entry: HistoryEntryEntity) = viewModelScope.launch {
        repository.toggleHistoryFavorite(entry.id, entry.isFavorite)
    }

    fun deleteHistoryEntry(id: Long) = viewModelScope.launch {
        repository.deleteHistoryEntry(id)
    }

    fun clearAllHistory() = viewModelScope.launch {
        repository.clearAllHistory()
    }

    fun setActiveWorkspace(id: Long) = viewModelScope.launch {
        settingsRepository.setActiveWorkspaceId(id)
    }

    fun saveWorkspace(workspace: WorkspaceEntity) = viewModelScope.launch {
        if (workspace.id == 0L) {
            val newId = repository.saveWorkspace(workspace)
            settingsRepository.setActiveWorkspaceId(newId)
        } else {
            repository.updateWorkspace(workspace)
        }
    }

    fun deleteWorkspace(workspace: WorkspaceEntity) = viewModelScope.launch {
        repository.deleteWorkspace(workspace)
        val remaining = allWorkspaces.value.filter { it.id != workspace.id }
        if (settings.value.activeWorkspaceId == workspace.id) {
            remaining.firstOrNull()?.let { settingsRepository.setActiveWorkspaceId(it.id) }
        }
    }

    fun saveSnippet(snippet: SnippetEntity) = viewModelScope.launch {
        if (snippet.id == 0L) repository.saveSnippet(snippet) else repository.updateSnippet(snippet)
    }

    fun deleteSnippet(snippet: SnippetEntity) = viewModelScope.launch {
        repository.deleteSnippet(snippet)
    }

    fun toggleSnippetFavorite(snippet: SnippetEntity) = viewModelScope.launch {
        repository.toggleSnippetFavorite(snippet.id, snippet.isFavorite)
    }

    fun deleteSavedRequest(req: SavedRequestEntity) = viewModelScope.launch {
        repository.deleteSavedRequest(req)
    }

    fun setThemeMode(mode: ThemeMode) = viewModelScope.launch { settingsRepository.setThemeMode(mode) }
    fun setAccentPreset(preset: AccentColorPreset) = viewModelScope.launch { settingsRepository.setAccentPreset(preset) }
    fun setTimeoutSeconds(sec: Int) = viewModelScope.launch { settingsRepository.setTimeoutSeconds(sec) }
    fun setDefaultUserAgent(ua: String) = viewModelScope.launch { settingsRepository.setDefaultUserAgent(ua) }
    fun setFollowRedirects(follow: Boolean) = viewModelScope.launch { settingsRepository.setFollowRedirectsDefault(follow) }
    fun setSaveSensitiveOptIn(optIn: Boolean) = viewModelScope.launch { settingsRepository.setSaveSensitiveOptIn(optIn) }
}
