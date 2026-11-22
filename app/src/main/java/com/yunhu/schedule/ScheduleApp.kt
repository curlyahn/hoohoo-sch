package com.yunhu.schedule

import android.app.Application
import com.yunhu.schedule.data.Repository
import com.yunhu.schedule.sync.SyncWorker

class ScheduleApp : Application() {
    lateinit var repo: Repository
        private set

    override fun onCreate() {
        super.onCreate()
        repo = Repository(this)
        SyncWorker.schedule(this)
    }
}
