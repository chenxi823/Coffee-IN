package com.coffeein.app.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.coffeein.app.domain.model.AbsorptionProfile
import com.coffeein.app.domain.model.CaffeineIntake

@Entity(tableName = "caffeine_intakes")
data class IntakeEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val doseMg: Double,
    val timestampEpochMillis: Long,
    val label: String,
    val absorptionProfileName: String
) {
    fun toDomain(): CaffeineIntake = CaffeineIntake(
        id = id,
        doseMg = doseMg,
        timestampEpochMillis = timestampEpochMillis,
        label = label,
        absorptionProfile = AbsorptionProfile.fromNameOrDefault(absorptionProfileName)
    )

    companion object {
        fun fromDomain(intake: CaffeineIntake): IntakeEntity = IntakeEntity(
            id = intake.id,
            doseMg = intake.doseMg,
            timestampEpochMillis = intake.timestampEpochMillis,
            label = intake.label,
            absorptionProfileName = intake.absorptionProfile.name
        )
    }
}
