package id.krl.serpong.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import id.krl.serpong.widget.SerpongWidget

class WidgetRefreshWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        SerpongWidget.syncAll(applicationContext)
        return Result.success()
    }
}
