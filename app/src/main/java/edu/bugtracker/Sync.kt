package edu.bugtracker

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.work.*
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.HttpException
import java.util.concurrent.TimeUnit

class TrackerApp : Application() {
    private val db by lazy { Room.databaseBuilder(this, TrackerDb::class.java, "issues.db").build() }
    private val api by lazy { Retrofit.Builder().baseUrl("http://10.0.2.2:8080/")
        .addConverterFactory(GsonConverterFactory.create()).build().create(IssueApi::class.java) }
    val repo by lazy { Repository(db, api) { enqueue() } }
    private val online = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
    fun enqueue() {
        val request = OneTimeWorkRequestBuilder<SyncWorker>().setConstraints(online)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS).build()
        WorkManager.getInstance(this).enqueueUniqueWork("sync-now", ExistingWorkPolicy.APPEND_OR_REPLACE, request)
    }
    override fun onCreate() {
        super.onCreate()
        val work = PeriodicWorkRequestBuilder<SyncWorker>(15, TimeUnit.MINUTES)
            .setConstraints(online).build()
        WorkManager.getInstance(this).enqueueUniquePeriodicWork("sync-periodic", ExistingPeriodicWorkPolicy.KEEP, work)
        enqueue()
    }
}
class SyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = try {
        if ((applicationContext as TrackerApp).repo.sync()) Result.success() else Result.retry()
    } catch (e: HttpException) { Result.failure() }
}
