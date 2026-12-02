package edu.bugtracker

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "issues")
data class Issue(@PrimaryKey val id: String, val title: String,
    val description: String, val priority: String, val status: String,
    val createdAt: Long, val deleted: Boolean = false,
    val pending: String? = null, val error: String? = null)

data class RemoteIssue(val id: String, val title: String, val description: String,
    val priority: String, val status: String, val createdAt: Long,
    val deleted: Boolean = false) {
    fun local() = Issue(id, title, description, priority, status, createdAt, deleted)
}
fun Issue.remote() = RemoteIssue(id, title, description, priority, status, createdAt, deleted)

@Dao
interface IssueDao {
    @Query("SELECT * FROM issues WHERE deleted = 0 ORDER BY createdAt DESC")
    fun observe(): Flow<List<Issue>>
    @Query("SELECT * FROM issues WHERE error IS NOT NULL")
    fun errors(): Flow<List<Issue>>
    @Query("SELECT * FROM issues WHERE id = :id")
    suspend fun find(id: String): Issue?
    @Upsert suspend fun upsert(issue: Issue)
    @Query("SELECT * FROM issues WHERE pending IS NOT NULL AND error IS NULL")
    suspend fun pending(): List<Issue>
    @Query("UPDATE issues SET pending = NULL, error = NULL WHERE id = :id AND pending = :revision")
    suspend fun acknowledge(id: String, revision: String)
    @Query("UPDATE issues SET error = :message WHERE id = :id AND pending = :revision")
    suspend fun block(id: String, revision: String, message: String)
    @Query("UPDATE issues SET error = NULL WHERE pending IS NOT NULL")
    suspend fun unblock()
}
@Database(entities = [Issue::class], version = 1, exportSchema = false)
abstract class TrackerDb : RoomDatabase() { abstract fun issues(): IssueDao }
