package com.sujith.sharedialog

import android.app.Application
import com.sujith.sharedialog.data.database.DbHelper
import com.sujith.sharedialog.data.repository.ShareRepository
import com.sujith.sharedialog.data.repository.ShareRepositoryImpl

class ShareApplication : Application() {

    lateinit var shareRepository: ShareRepository
        private set

    override fun onCreate() {
        super.onCreate()
        val dbHelper = DbHelper(this)
        shareRepository = ShareRepositoryImpl(dbHelper)
    }
}
