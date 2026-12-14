package com.HrshD1eux.DocLite

import android.app.Application
import com.HrshD1eux.DocLite.core.di.AppContainer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

import android.util.Log

class DocLiteApplication : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)

        // Purge expired trash documents (>30 days retention) asynchronously on app launch
        CoroutineScope(Dispatchers.IO).launch {
            try {
                container.fileRepository.purgeExpiredTrash()
            } catch (t: Throwable) {
                Log.w("DocLiteApplication", "Trash cleanup on launch skipped: ${t.message}")
            }
        }
    }
}

