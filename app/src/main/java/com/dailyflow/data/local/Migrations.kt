package com.dailyflow.data.local

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/** v2: adds snooze support ("Remind later") to routine executions. Existing rows keep NULL. */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE routine_executions ADD COLUMN snoozedUntilEpochMs INTEGER")
    }
}

/** v3: per-routine reminder style (full-screen block). Existing routines keep the small card (0). */
val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE routines ADD COLUMN blockMode INTEGER NOT NULL DEFAULT 0")
    }
}

/** v4: remembers when the first reminder of an occurrence was shown (start of its blockade period). */
val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE routine_executions ADD COLUMN remindedAtEpochMs INTEGER")
    }
}

/** v5: adds the tasks table (task / note list with category and priority). */
val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        // Same SQL Room exports in schemas/5.json, so the migrated table matches a fresh install exactly.
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `tasks` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `title` TEXT NOT NULL, " +
                "`note` TEXT NOT NULL, `category` TEXT NOT NULL, `priority` INTEGER NOT NULL, `done` INTEGER NOT NULL, " +
                "`createdAtEpochMs` INTEGER NOT NULL, `completedAtEpochMs` INTEGER)",
        )
    }
}
