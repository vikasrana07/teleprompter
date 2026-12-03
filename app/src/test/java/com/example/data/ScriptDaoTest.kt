package com.example.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ScriptDaoTest {

    private lateinit var database: AppDatabase
    private lateinit var dao: ScriptDao

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dao = database.scriptDao()
    }

    @After
    fun teardown() {
        database.close()
    }

    @Test
    fun `insert and getScriptById returns persisted script`() = runTest {
        val id = dao.insertScript(Script(title = "Intro", content = "Hello world", lastUpdated = 100L))
        val loaded = dao.getScriptById(id.toInt())
        assertEquals("Intro", loaded?.title)
        assertEquals("Hello world", loaded?.content)
    }

    @Test
    fun `getAllScripts returns scripts ordered by lastUpdated descending`() = runTest {
        dao.insertScript(Script(title = "Older", content = "A", lastUpdated = 100L))
        dao.insertScript(Script(title = "Newer", content = "B", lastUpdated = 500L))

        val all = dao.getAllScripts().first()
        assertEquals(2, all.size)
        assertEquals("Newer", all[0].title)
        assertEquals("Older", all[1].title)
    }

    @Test
    fun `update and delete modify database state`() = runTest {
        val id = dao.insertScript(Script(title = "Draft", content = "V1", lastUpdated = 100L)).toInt()
        val inserted = dao.getScriptById(id)!!

        dao.updateScript(inserted.copy(title = "Final", content = "V2"))
        assertEquals("Final", dao.getScriptById(id)?.title)

        dao.deleteScript(inserted.copy(title = "Final", content = "V2"))
        assertNull(dao.getScriptById(id))
    }
}
