package com.coffeein.app

import android.app.Application
import com.coffeein.app.data.local.CoffeeInDatabase
import com.coffeein.app.data.local.UserProfileDataStore
import com.coffeein.app.data.repository.CaffeineRepository

open class CoffeeInApp : Application() {

    lateinit var repository: CaffeineRepository
        private set

    override fun onCreate() {
        super.onCreate()
        repository = createRepository()
    }

    protected open fun createRepository() = CaffeineRepository(
        intakeDao = CoffeeInDatabase.getInstance(this).intakeDao(),
        profileDataStore = UserProfileDataStore(this)
    )
}
