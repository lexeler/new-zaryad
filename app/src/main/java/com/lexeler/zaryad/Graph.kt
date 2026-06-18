package com.lexeler.zaryad

import android.content.Context
import com.lexeler.zaryad.data.db.ZaryadDatabase
import com.lexeler.zaryad.data.prefs.SettingsRepository
import com.lexeler.zaryad.data.repo.ZaryadRepository

/** Простой ручной DI: единые синглтоны на процесс. */
object Graph {
    lateinit var repository: ZaryadRepository
        private set
    lateinit var settings: SettingsRepository
        private set

    @Volatile private var initialized = false

    fun init(context: Context) {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            val app = context.applicationContext
            settings = SettingsRepository(app)
            repository = ZaryadRepository(app, ZaryadDatabase.get(app), settings)
            initialized = true
        }
    }
}
