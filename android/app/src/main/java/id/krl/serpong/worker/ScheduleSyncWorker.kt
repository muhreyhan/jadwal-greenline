package id.krl.serpong.worker

import android.content.Context
import androidx.glance.appwidget.updateAll
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import id.krl.serpong.data.ScheduleRepository
import id.krl.serpong.data.SettingsStore
import id.krl.serpong.data.model.SyncResult
import id.krl.serpong.widget.SerpongWidget

class ScheduleSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val settings = SettingsStore(applicationContext)
        val url = settings.remoteUrl
        if (!ScheduleRepository.isValidRemoteUrl(url)) {
            return Result.failure()
        }

        val repository = ScheduleRepository(applicationContext)
        return when (repository.syncFromRemote(url)) {
            is SyncResult.Updated -> {
                SerpongWidget().updateAll(applicationContext)
                Result.success()
            }
            is SyncResult.AlreadyUpToDate -> Result.success()
            is SyncResult.Error -> Result.retry()
        }
    }
}
