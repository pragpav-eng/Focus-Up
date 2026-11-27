package com.dailyflow.data

import android.content.ContentValues
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import com.dailyflow.data.local.MIGRATION_1_2
import com.dailyflow.data.local.MIGRATION_2_3
import com.dailyflow.data.local.MIGRATION_3_4
import com.dailyflow.data.local.MIGRATION_4_5
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** Builds a version-1 routine_executions table (SQL copied from schemas/1.json), migrates it, and checks data survives. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class MigrationTest {
    private fun v1Helper() = FrameworkSQLiteOpenHelperFactory().create(
        SupportSQLiteOpenHelper.Configuration.builder(RuntimeEnvironment.getApplication())
            .name(null) // in-memory
            .callback(object : SupportSQLiteOpenHelper.Callback(1) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    db.execSQL("CREATE TABLE IF NOT EXISTS `routines` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL)")
                    db.execSQL(
                        "CREATE TABLE IF NOT EXISTS `routine_executions` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                            "`routineId` INTEGER NOT NULL, `scheduledAtEpochMs` INTEGER NOT NULL, `startedAtEpochMs` INTEGER, " +
                            "`completedAtEpochMs` INTEGER, `status` TEXT NOT NULL, " +
                            "FOREIGN KEY(`routineId`) REFERENCES `routines`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
                    )
                }
                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            })
            .build(),
    )

    @Test fun `migration 1 to 2 adds a nullable snooze column and keeps existing rows`() {
        val db = v1Helper().writableDatabase
        db.insert("routines", 0, ContentValues().apply { put("id", 1) })
        db.insert("routine_executions", 0, ContentValues().apply {
            put("routineId", 1); put("scheduledAtEpochMs", 100L); put("status", "COMPLETED")
        })

        MIGRATION_1_2.migrate(db)

        db.query("SELECT status, snoozedUntilEpochMs FROM routine_executions").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("COMPLETED", c.getString(0))
            assertTrue("existing rows get NULL", c.isNull(1))
        }
        db.execSQL("UPDATE routine_executions SET snoozedUntilEpochMs = 42")
        db.query("SELECT snoozedUntilEpochMs FROM routine_executions").use { c ->
            c.moveToFirst(); assertEquals(42L, c.getLong(0))
        }
        db.close()
    }

    @Test fun `migration 2 to 3 adds blockMode defaulting to 0 and keeps existing routines`() {
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(RuntimeEnvironment.getApplication())
                .name(null)
                .callback(object : SupportSQLiteOpenHelper.Callback(2) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL("CREATE TABLE `routines` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `title` TEXT NOT NULL)")
                    }
                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build(),
        )
        val db = helper.writableDatabase
        db.insert("routines", 0, ContentValues().apply { put("title", "Old routine") })

        MIGRATION_2_3.migrate(db)

        db.query("SELECT title, blockMode FROM routines").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("Old routine", c.getString(0))
            assertEquals(0, c.getInt(1))
        }
        db.close()
    }

    @Test fun `migration 3 to 4 adds a nullable remindedAt column and keeps rows`() {
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(RuntimeEnvironment.getApplication())
                .name(null)
                .callback(object : SupportSQLiteOpenHelper.Callback(3) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL("CREATE TABLE `routine_executions` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `status` TEXT NOT NULL, `snoozedUntilEpochMs` INTEGER)")
                    }
                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build(),
        )
        val db = helper.writableDatabase
        db.insert("routine_executions", 0, ContentValues().apply { put("status", "REMINDED") })

        MIGRATION_3_4.migrate(db)

        db.query("SELECT status, remindedAtEpochMs FROM routine_executions").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("REMINDED", c.getString(0))
            assertTrue(c.isNull(1))
        }
        db.close()
    }

    @Test fun `migration 4 to 5 creates the tasks table`() {
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(RuntimeEnvironment.getApplication())
                .name(null)
                .callback(object : SupportSQLiteOpenHelper.Callback(4) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL("CREATE TABLE `routines` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL)")
                    }
                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build(),
        )
        val db = helper.writableDatabase
        MIGRATION_4_5.migrate(db)
        db.insert("tasks", 0, ContentValues().apply {
            put("title", "t"); put("note", ""); put("category", "WORK"); put("priority", 2); put("done", 0); put("createdAtEpochMs", 1L)
        })
        db.query("SELECT title, priority, completedAtEpochMs FROM tasks").use { c ->
            assertTrue(c.moveToFirst()); assertEquals("t", c.getString(0)); assertEquals(2, c.getInt(1)); assertTrue(c.isNull(2))
        }
        db.close()
    }
}
