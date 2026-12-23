package com.coffeein.app

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.coffeein.app.data.local.CoffeeInDatabase
import com.coffeein.app.data.local.IntakeEntity
import com.coffeein.app.domain.model.AbsorptionProfile
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DataPersistenceTest {

    private lateinit var db: CoffeeInDatabase

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, CoffeeInDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun roomDao_insertsUpdatesOrdersAndDeletesIntakes() = runBlocking {
        val dao = db.intakeDao()
        val t1 = 1_700_000_000_000L
        val t2 = t1 + 3_600_000L

        val id1 = dao.insert(IntakeEntity(doseMg = 80.0, timestampEpochMillis = t1, label = "拿铁", absorptionProfileName = AbsorptionProfile.NORMAL.name))
        val id2 = dao.insert(IntakeEntity(doseMg = 120.0, timestampEpochMillis = t2, label = "美式", absorptionProfileName = AbsorptionProfile.FASTING.name))

        val desc = dao.observeAllDesc().first()
        assertEquals(2, desc.size)
        assertEquals(id2, desc[0].id)
        assertEquals(id1, desc[1].id)
        assertEquals(AbsorptionProfile.FASTING, desc[0].toDomain().absorptionProfile)

        dao.update(desc[0].copy(doseMg = 135.0, label = "大杯美式"))
        val updated = dao.observeAllDesc().first().first { it.id == id2 }
        assertEquals(135.0, updated.doseMg, 0.01)
        assertEquals("大杯美式", updated.label)

        dao.deleteById(id1)
        val afterDelete = dao.observeAllDesc().first()
        assertEquals(1, afterDelete.size)
        assertEquals(id2, afterDelete[0].id)

        dao.deleteAll()
        assertTrue(dao.observeAllDesc().first().isEmpty())
    }
}
