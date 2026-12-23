package com.coffeein.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [IntakeEntity::class],
    version = 1,
    exportSchema = false
)
abstract class CoffeeInDatabase : RoomDatabase() {

    abstract fun intakeDao(): IntakeDao

    companion object {
        @Volatile
        private var instance: CoffeeInDatabase? = null

        fun getInstance(context: Context): CoffeeInDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    CoffeeInDatabase::class.java,
                    "coffee_in.db"
                ).build().also { instance = it }
            }
        }
    }
}
