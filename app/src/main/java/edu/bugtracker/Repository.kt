package edu.bugtracker

import androidx.room.withTransaction
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.IOException
import java.util.UUID
import retrofit2.HttpException

class Repository(private val db: TrackerDb, private val api: IssueApi,
                 private val schedule: () -> Unit) {
    private val dao = db.issues()
    private val syncLock = Mutex()
    val issues = dao.observe()
    val errors = dao.errors()
    suspend fun save(id: String, title: String, description: String, priority: String, status: String) {
        require(title.isNotBlank()) { "Enter a title" }
        require(priority in listOf("LOW", "MEDIUM", "HIGH")) { "Priority: LOW, MEDIUM or HIGH" }
        require(status in listOf("OPEN", "IN_PROGRESS", "CLOSED")) { "Status: OPEN, IN_PROGRESS or CLOSED" }
        db.withTransaction {
            val old = dao.find(id)
            dao.upsert(Issue(id, title.trim(), description, priority, status,
                old?.createdAt ?: System.currentTimeMillis(), pending = UUID.randomUUID().toString()))
        }
        schedule()
    }
    suspend fun delete(id: String) {
        db.withTransaction {
            dao.find(id)?.let { dao.upsert(it.copy(deleted = true,
                pending = UUID.randomUUID().toString(), error = null)) }
        }
        schedule()
    }
    suspend fun retry() { dao.unblock(); schedule() }
    suspend fun sync(): Boolean = syncLock.withLock {
        var retry = false
        for (row in dao.pending()) {
            val rev = requireNotNull(row.pending)
            try {
                val response = if (row.deleted) api.delete(row.id) else api.put(row.id, row.remote())
                when {
                    response.isSuccessful -> dao.acknowledge(row.id, rev)
                    response.code() == 408 || response.code() == 429 || response.code() >= 500 -> retry = true
                    else -> dao.block(row.id, rev, "HTTP ${response.code()}; review and retry")
                }
            } catch (e: IOException) { retry = true }
        }
        try {
            val remote = api.list()
            db.withTransaction {
                remote.forEach { incoming ->
                    if (dao.find(incoming.id)?.pending == null) dao.upsert(incoming.local())
                }
            }
        } catch (e: IOException) { retry = true }
          catch (e: HttpException) {
            if (e.code() == 408 || e.code() == 429 || e.code() >= 500) retry = true
            else throw e
        }
        !retry
    }
}
