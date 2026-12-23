package com.coffeein.app.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.coffeein.app.domain.model.BiologicalSex
import com.coffeein.app.domain.model.ThemePreference
import com.coffeein.app.domain.model.UserProfile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.profileDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "coffee_in_user_profile"
)

class UserProfileDataStore(
    context: Context,
    private val dataStore: DataStore<Preferences> = context.profileDataStore
) {

    private object Keys {
        val WEIGHT_KG = doublePreferencesKey("weight_kg")
        val HEIGHT_CM = doublePreferencesKey("height_cm")
        val AGE_YEARS = intPreferencesKey("age_years")
        val SEX = stringPreferencesKey("sex")
        val HALF_LIFE_HOURS = doublePreferencesKey("half_life_hours")
        val BEDTIME_HOUR = intPreferencesKey("bedtime_hour")
        val BEDTIME_MINUTE = intPreferencesKey("bedtime_minute")
        val BEDTIME_TARGET_MG_PER_L = doublePreferencesKey("bedtime_target_mg_per_l")
        val COMFORT_CEILING_MG_PER_L = doublePreferencesKey("comfort_ceiling_mg_per_l")
        val HARD_STOP_MG_PER_L = doublePreferencesKey("hard_stop_mg_per_l")
        val REFERENCE_DOSE_MG = doublePreferencesKey("reference_dose_mg")
        val CUSTOM_DAILY_LIMIT_MG = doublePreferencesKey("custom_daily_limit_mg")
        val CUSTOM_SINGLE_LIMIT_MG = doublePreferencesKey("custom_single_limit_mg")
        val THEME_PREFERENCE = stringPreferencesKey("theme_preference")
    }

    private val defaults = UserProfile()

    val profileFlow: Flow<UserProfile> = dataStore.data.map { readProfile(it) }

    private fun readProfile(prefs: Preferences): UserProfile {
        val sex = prefs[Keys.SEX]?.let { name ->
            BiologicalSex.entries.firstOrNull { it.name == name }
        } ?: defaults.sex

        return UserProfile(
            weightKg = prefs[Keys.WEIGHT_KG] ?: defaults.weightKg,
            heightCm = prefs[Keys.HEIGHT_CM] ?: defaults.heightCm,
            ageYears = prefs[Keys.AGE_YEARS] ?: defaults.ageYears,
            sex = sex,
            halfLifeHours = prefs[Keys.HALF_LIFE_HOURS] ?: defaults.halfLifeHours,
            bedtimeHour = prefs[Keys.BEDTIME_HOUR] ?: defaults.bedtimeHour,
            bedtimeMinute = prefs[Keys.BEDTIME_MINUTE] ?: defaults.bedtimeMinute,
            bedtimeTargetMgPerL = prefs[Keys.BEDTIME_TARGET_MG_PER_L] ?: defaults.bedtimeTargetMgPerL,
            comfortCeilingMgPerL = prefs[Keys.COMFORT_CEILING_MG_PER_L] ?: defaults.comfortCeilingMgPerL,
            hardStopMgPerL = prefs[Keys.HARD_STOP_MG_PER_L] ?: defaults.hardStopMgPerL,
            referenceDoseMg = prefs[Keys.REFERENCE_DOSE_MG] ?: defaults.referenceDoseMg,
            customDailyLimitMg = prefs[Keys.CUSTOM_DAILY_LIMIT_MG],
            customSingleLimitMg = prefs[Keys.CUSTOM_SINGLE_LIMIT_MG],
            themePreference = ThemePreference.fromNameOrDefault(prefs[Keys.THEME_PREFERENCE])
        )
    }

    suspend fun updateProfile(transform: (UserProfile) -> UserProfile) {
        dataStore.edit { prefs ->
            // 在同一事务中读取和修改，避免连续操作用旧界面快照覆盖其他字段。
            val profile = transform(readProfile(prefs))
            prefs[Keys.WEIGHT_KG] = profile.weightKg.coerceIn(UserProfile.weightRangeKg)
            prefs[Keys.HEIGHT_CM] = profile.heightCm.coerceIn(UserProfile.heightRangeCm)
            prefs[Keys.AGE_YEARS] = profile.ageYears.coerceIn(UserProfile.ageRangeYears)
            prefs[Keys.SEX] = profile.sex.name
            prefs[Keys.HALF_LIFE_HOURS] = profile.halfLifeHours.coerceIn(2.0, 12.0)
            prefs[Keys.BEDTIME_HOUR] = profile.bedtimeHour.coerceIn(0, 23)
            prefs[Keys.BEDTIME_MINUTE] = profile.bedtimeMinute.coerceIn(0, 59)
            prefs[Keys.BEDTIME_TARGET_MG_PER_L] = profile.bedtimeTargetMgPerL.coerceIn(0.2, 3.0)
            prefs[Keys.COMFORT_CEILING_MG_PER_L] = profile.comfortCeilingMgPerL.coerceIn(2.0, 8.0)
            prefs[Keys.HARD_STOP_MG_PER_L] = profile.hardStopMgPerL.coerceIn(4.0, 12.0)
            prefs[Keys.REFERENCE_DOSE_MG] = profile.referenceDoseMg.coerceIn(20.0, 200.0)
            if (profile.customDailyLimitMg != null) {
                prefs[Keys.CUSTOM_DAILY_LIMIT_MG] = profile.customDailyLimitMg
            } else {
                prefs.remove(Keys.CUSTOM_DAILY_LIMIT_MG)
            }
            if (profile.customSingleLimitMg != null) {
                prefs[Keys.CUSTOM_SINGLE_LIMIT_MG] = profile.customSingleLimitMg
            } else {
                prefs.remove(Keys.CUSTOM_SINGLE_LIMIT_MG)
            }
            prefs[Keys.THEME_PREFERENCE] = profile.themePreference.name
        }
    }

    suspend fun resetToDefaults() {
        dataStore.edit { it.clear() }
    }
}
