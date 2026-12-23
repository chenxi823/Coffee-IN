package com.coffeein.app

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.coffeein.app.domain.model.ThemePreference
import com.coffeein.app.domain.model.UserProfile
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ProfileUpdatesTest {
    @Test
    fun concurrentUpdates_useLatestValuesAndPreserveUnrelatedFields() = runBlocking {
        val repository = ApplicationProvider.getApplicationContext<CoffeeInTestApp>().repository
        val initial = UserProfile(halfLifeHours = 4.0, customDailyLimitMg = 230.0)
        repository.saveProfile(initial)
        try {
            coroutineScope {
                repeat(4) {
                    launch { repository.updateProfile { it.copy(halfLifeHours = it.halfLifeHours + 0.5) } }
                }
                launch { repository.updateProfile { it.copy(themePreference = ThemePreference.DARK) } }
                launch { repository.updateProfile { it.copy(bedtimeHour = 23, bedtimeMinute = 30) } }
            }
            assertEquals(
                initial.copy(
                    halfLifeHours = 6.0,
                    themePreference = ThemePreference.DARK,
                    bedtimeHour = 23,
                    bedtimeMinute = 30
                ),
                repository.userProfileFlow.first()
            )
        } finally {
            repository.resetProfileToDefaults()
        }
    }
}
