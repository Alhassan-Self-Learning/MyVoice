package com.myvoice.app.data.local

import android.content.Context
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.sqlite.execSQL
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.myvoice.app.domain.NoteColor
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

/** Opens a database as an earlier version of the app left it. */
@RunWith(AndroidJUnit4::class)
class MigrationTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    /** Creates a database from the schema file that was committed with [version]. */
    private fun createOld(version: Int, vararg content: String) {
        val file = context.getDatabasePath(NAME).apply { parentFile!!.mkdirs() }
        val schema = Json.parseToJsonElement(File("schemas/${MyVoiceDatabase::class.qualifiedName}/$version.json").readText())
            .jsonObject.getValue("database").jsonObject
        fun JsonObject.sql(table: String) = getValue("createSql").jsonPrimitive.content.replace("\${TABLE_NAME}", table)
        val connection = AndroidSQLiteDriver().open(file.path)
        schema.getValue("entities").jsonArray.map { it.jsonObject }.forEach { entity ->
            val table = entity.getValue("tableName").jsonPrimitive.content
            connection.execSQL(entity.sql(table))
            entity["indices"]?.jsonArray?.forEach { connection.execSQL(it.jsonObject.sql(table)) }
        }
        schema.getValue("setupQueries").jsonArray.forEach { connection.execSQL(it.jsonPrimitive.content) }
        content.forEach(connection::execSQL)
        connection.execSQL("PRAGMA user_version = $version")
        connection.close()
    }

    @Test
    fun `everything caught with version 1 is still there, and can go in a section and get a color`() = runBlocking {
        createOld(
            1,
            "INSERT INTO dumps (id, transcript, source, status, createdAt, updatedAt) VALUES (1, 'milk', 'VOICE', 'ORGANIZED', 1, 1)",
            "INSERT INTO items (id, dumpId, kind, text, position, pinned, createdAt, updatedAt) VALUES (7, 1, 'TASK', 'Milk', 0, 1, 1, 1)",
            "INSERT INTO item_tags (itemId, tag) VALUES (7, 'home')",
        )

        // Room checks here that the result is exactly the current schema.
        val database = MyVoiceDatabase.open(context, NAME)
        val dao = database.dumpDao()

        val saved = dao.allDumps().single()
        assertEquals("Milk", saved.items.single().text)
        assertNull(saved.items.single().sectionId)
        assertEquals(listOf("home"), saved.tagsOf(saved.items.single()))

        val section = dao.addSection("Home")
        dao.setSection(7, section, now = 5)
        assertEquals("Milk", dao.observeSectionItems(section).first().single().text)
        dao.setColor(7, NoteColor.BLUE, now = 6)
        assertEquals(NoteColor.BLUE, dao.allDumps().single().items.single().color)
        dao.deleteSection(section)
        assertNull(dao.allDumps().single().items.single().sectionId)
        database.close()
    }

    @Test
    fun `everything caught with version 2 is still there, in its section`() = runBlocking {
        createOld(
            2,
            "INSERT INTO dumps (id, transcript, source, status, createdAt, updatedAt) VALUES (1, 'milk', 'VOICE', 'ORGANIZED', 1, 1)",
            "INSERT INTO sections (id, name, position) VALUES (3, 'Home', 1)",
            "INSERT INTO items (id, dumpId, kind, text, position, pinned, createdAt, updatedAt, sectionId) " +
                "VALUES (7, 1, 'NOTE', 'Milk', 0, 0, 1, 1, 3)",
        )

        val database = MyVoiceDatabase.open(context, NAME)
        val item = database.dumpDao().observeSectionItems(3).first().single()

        assertEquals("Milk", item.text)
        assertNull(item.color)
        database.close()
    }

    private companion object {
        // Not the usual name, because the app itself opens that one as it starts.
        const val NAME = "old.db"
    }
}
