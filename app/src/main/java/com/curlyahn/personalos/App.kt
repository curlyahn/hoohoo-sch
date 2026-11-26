package com.curlyahn.personalos

import android.app.Application
import com.curlyahn.personalos.data.Repository
import com.curlyahn.personalos.sync.Notifier
import com.curlyahn.personalos.sync.SyncScheduler

class App : Application() {
    lateinit var repo: Repository
        private set

    override fun onCreate() {
        super.onCreate()
        repo = Repository(this)
        Notifier.createChannel(this)
        SyncScheduler.schedulePeriodic(this)
    }
}
