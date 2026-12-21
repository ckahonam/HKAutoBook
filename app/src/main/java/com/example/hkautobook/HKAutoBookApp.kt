package com.example.hkautobook

import android.app.Application
import com.example.hkautobook.data.local.AppDatabase
import com.example.hkautobook.data.preferences.UserPreferences
import com.example.hkautobook.data.repository.TransactionRepository

class HKAutoBookApp : Application() {

    lateinit var database: AppDatabase
        private set

    lateinit var userPreferences: UserPreferences
        private set

    lateinit var repository: TransactionRepository
        private set

    override fun onCreate() {
        super.onCreate()
        database = AppDatabase.getInstance(this)
        userPreferences = UserPreferences(this)
        repository = TransactionRepository(database.transactionDao())
    }
}
