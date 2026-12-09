package org.scent.project

import android.app.Application
import org.koin.android.ext.koin.androidContext
import org.koin.android.ext.koin.androidLogger
import org.koin.core.logger.Level
import org.scent.project.data.local.TokenStorageFactory
import org.scent.project.data.local.db.ScentDatabaseFactory
import org.scent.project.di.initKoin

class ScentApplication : Application() {
    override fun onCreate() {
        super.onCreate()

        initKoin(
            baseUrl = BuildConfig.API_BASE_URL,
            isDebug = BuildConfig.DEBUG,
            tokenStorageFactory = TokenStorageFactory(this),
            databaseFactory = ScentDatabaseFactory(this),
        ) {
            androidContext(this@ScentApplication)
            androidLogger(if (BuildConfig.DEBUG) Level.DEBUG else Level.NONE)
        }
    }
}
