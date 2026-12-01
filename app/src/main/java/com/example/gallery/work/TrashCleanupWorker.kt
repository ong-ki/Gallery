package com.example.gallery.work

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.gallery.data.repo.GalleryRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import java.util.concurrent.TimeUnit

/**
 * Daily job that permanently removes trash entries older than 30 days.
 * Android 11+ requires user confirmation for deleting other apps' media, so there the
 * expired items are confirmed the next time the app is opened (see MainViewModel).
 */
@HiltWorker
class TrashCleanupWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val repository: GalleryRepository,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val expired = repository.expiredTrashIds()
        if (expired.isNotEmpty()) repository.deleteSilently(expired)
        return Result.success()
    }

    companion object {
        private const val NAME = "trash-cleanup"

        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<TrashCleanupWorker>(1, TimeUnit.DAYS).build()
            WorkManager.getInstance(context)
                .enqueueUniquePeriodicWork(NAME, ExistingPeriodicWorkPolicy.KEEP, request)
        }
    }
}
