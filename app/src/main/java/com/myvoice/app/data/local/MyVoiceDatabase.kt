package com.myvoice.app.data.local

import android.content.Context
import androidx.room3.Database
import androidx.room3.Room
import androidx.room3.RoomDatabase
import androidx.room3.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.sqlite.execSQL

@Database(
    entities = [DumpEntity::class, ItemEntity::class, ItemTagEntity::class, SectionEntity::class],
    version = 3,
)
abstract class MyVoiceDatabase : RoomDatabase() {
    abstract fun dumpDao(): DumpDao

    companion object {
        fun open(context: Context, name: String = "myvoice.db"): MyVoiceDatabase =
            Room.databaseBuilder<MyVoiceDatabase>(context, name)
                .setDriver(AndroidSQLiteDriver())
                .addMigrations(AddSections, AddColors)
                .build()
    }
}

/** Version 2: the owner's own sections. */
private object AddSections : Migration(1, 2) {
    override suspend fun migrate(connection: SQLiteConnection) {
        connection.execSQL(
            "CREATE TABLE IF NOT EXISTS `sections` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`name` TEXT NOT NULL COLLATE NOCASE, `position` INTEGER NOT NULL)",
        )
        connection.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_sections_name` ON `sections` (`name`)")
        connection.execSQL(
            "ALTER TABLE `items` ADD COLUMN `sectionId` INTEGER " +
                "REFERENCES `sections`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL",
        )
        connection.execSQL("CREATE INDEX IF NOT EXISTS `index_items_sectionId` ON `items` (`sectionId`)")
    }
}

/** Version 3: the colour of a note. */
private object AddColors : Migration(2, 3) {
    override suspend fun migrate(connection: SQLiteConnection) =
        connection.execSQL("ALTER TABLE `items` ADD COLUMN `color` TEXT")
}
