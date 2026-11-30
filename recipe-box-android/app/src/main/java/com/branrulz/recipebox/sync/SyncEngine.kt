package com.branrulz.recipebox.sync

import com.branrulz.recipebox.data.RecipeRepository

/**
 * One round of syncing: send cards edited here since the last send, then
 * fetch everything changed elsewhere since the last fetch. Newest edit wins
 * (see RecipeRepository.applyRemote). Plain Kotlin, so it's tested on a
 * computer against the real sync service (SyncIntegrationTest).
 */
class SyncEngine(
    private val repo: RecipeRepository,
    private val client: SyncClient,
    private val state: State,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    /** Where syncing left off; stored in SharedPreferences on the phone. */
    interface State {
        var pushedAt: Long
        var cursor: Long
    }

    data class Result(val sent: Int, val received: Int)

    fun sync(): Result {
        val startedAt = clock()
        var sent = 0
        while (true) {
            val outgoing = repo.changedSince(state.pushedAt).sortedBy { it.updated }.take(PAGE)
            if (outgoing.isEmpty()) break
            client.push(outgoing, repo.photos::small)
            sent += outgoing.size
            // A full page might have more behind it with the same edit time, so only move past what was sent.
            state.pushedAt = if (outgoing.size == PAGE) outgoing.last().updated else startedAt
            if (outgoing.size < PAGE) break
        }
        var received = 0
        do {
            val page = client.pull(state.cursor)
            received += repo.applyRemote(page.recipes)
            state.cursor = page.cursor
        } while (page.more)
        return Result(sent, received)
    }

    companion object {
        const val PAGE = 100
    }
}
