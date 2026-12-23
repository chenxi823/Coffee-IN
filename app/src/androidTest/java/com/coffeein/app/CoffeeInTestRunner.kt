package com.coffeein.app

import android.app.Application
import android.content.Context
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.Room
import androidx.test.runner.AndroidJUnitRunner
import com.coffeein.app.data.local.CoffeeInDatabase
import com.coffeein.app.data.local.UserProfileDataStore
import com.coffeein.app.data.repository.CaffeineRepository

class CoffeeInTestRunner : AndroidJUnitRunner() {
    override fun newApplication(cl: ClassLoader, name: String, context: Context): Application =
        super.newApplication(cl, CoffeeInTestApp::class.java.name, context)
}

private val Context.testProfileDataStore by preferencesDataStore(name = "coffee_in_test_profile")

class CoffeeInTestApp : CoffeeInApp() {
    override fun createRepository() = CaffeineRepository(
        intakeDao = Room.inMemoryDatabaseBuilder(this, CoffeeInDatabase::class.java).build().intakeDao(),
        profileDataStore = UserProfileDataStore(this, testProfileDataStore)
    )
}
