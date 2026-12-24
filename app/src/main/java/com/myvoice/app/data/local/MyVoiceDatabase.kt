package com.myvoice.app.data.local

import android.content.Context
import androidx.room3.Database
import androidx.room3.Room
import androidx.room3.RoomDatabase
import androidx.sqlite.driver.AndroidSQLiteDriver

@Database(
    entities = [DumpEntity::class, ItemEntity::class, ItemTagEntity::class],
    version = 1,
)
abstract class MyVoiceDatabase : RoomDatabase() {
    abstract fun dumpDao(): DumpDao

    companion object {
        fun open(context: Context): MyVoiceDatabase =
            Room.databaseBuilder<MyVoiceDatabase>(context, "myvoice.db")
                .setDriver(AndroidSQLiteDriver())
                .build()
    }
}
