package com.branrulz.recipebox.sync

import android.content.Context
import com.branrulz.recipebox.BuildConfig
import com.branrulz.recipebox.data.RecipeRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

sealed interface SyncStatus {
    data object NotLinked : SyncStatus
    data object Syncing : SyncStatus
    data class Synced(val at: Long) : SyncStatus
    data class Problem(val message: String) : SyncStatus
}

/**
 * Keeps this phone's recipe box in step with the fridge (and other linked
 * phones) through the sync service: sends cards edited here, fetches cards
 * edited elsewhere. Newest edit wins.
 */
class SyncManager(context: Context, private val repo: RecipeRepository) {

    private val prefs = context.getSharedPreferences("sync", Context.MODE_PRIVATE)
    private val mutex = Mutex()
    private var soonJob: Job? = null

    private val _status = MutableStateFlow(if (token == null) SyncStatus.NotLinked else SyncStatus.Synced(prefs.getLong("lastOk", 0)))
    val status: StateFlow<SyncStatus> = _status.asStateFlow()

    /** Address of the sync service: set in the app (Link to fridge → address) or built in. */
    var serverUrl: String
        get() = prefs.getString("serverUrl", null)?.takeIf { it.isNotBlank() } ?: BuildConfig.SYNC_URL
        set(value) = prefs.edit().putString("serverUrl", value.trim()).apply()

    private val token: String? get() = prefs.getString("token", null)

    private val prefsState = object : SyncEngine.State {
        override var pushedAt: Long
            get() = prefs.getLong("pushedAt", 0)
            set(v) = prefs.edit().putLong("pushedAt", v).apply()
        override var cursor: Long
            get() = prefs.getLong("cursor", 0)
            set(v) = prefs.edit().putLong("cursor", v).apply()
    }

    val isLinked: Boolean get() = token != null

    /** Joins the fridge's kitchen box with the code it shows. Throws SyncClient.SyncException with a friendly message. */
    suspend fun link(code: String) = withContext(Dispatchers.IO) {
        val newToken = SyncClient(serverUrl).pair(code)
        // Start fresh: send every card on this phone, then fetch everything in the box.
        prefs.edit().putString("token", newToken).putLong("cursor", 0).putLong("pushedAt", 0).apply()
        syncNow()
    }

    fun unlink() {
        prefs.edit().remove("token").remove("cursor").remove("pushedAt").remove("lastOk").apply()
        _status.value = SyncStatus.NotLinked
    }

    /** Sends and fetches changes now. Safe to call often; overlapping calls wait their turn. */
    suspend fun syncNow() = withContext(Dispatchers.IO) {
        val t = token ?: return@withContext
        mutex.withLock {
            _status.value = SyncStatus.Syncing
            try {
                SyncEngine(repo, SyncClient(serverUrl, t), prefsState).sync()
                val now = System.currentTimeMillis()
                prefs.edit().putLong("lastOk", now).apply()
                _status.value = SyncStatus.Synced(now)
            } catch (e: SyncClient.SyncException) {
                if (e.status == 401) {
                    unlink()
                    _status.value = SyncStatus.Problem("The link to your fridge stopped working. Link again.")
                } else {
                    _status.value = SyncStatus.Problem(e.message ?: "Couldn't sync.")
                }
            }
        }
    }

    /** After a change on this phone, sync shortly (one sync for a burst of edits). */
    fun syncSoon(scope: CoroutineScope) {
        if (!isLinked) return
        soonJob?.cancel()
        soonJob = scope.launch {
            delay(1500)
            syncNow()
        }
    }

    companion object {
        const val EVERY_MS = 30_000L
    }
}
