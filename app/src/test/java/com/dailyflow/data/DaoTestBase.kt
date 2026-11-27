package com.dailyflow.data

import androidx.room.Room
import com.dailyflow.data.local.DailyFlowDatabase
import org.junit.After
import org.junit.Before
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.junit.runner.RunWith

/** Runs Room against a real in-memory SQLite on the JVM via Robolectric. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
abstract class DaoTestBase {
    protected lateinit var db: DailyFlowDatabase

    @Before fun createDb() {
        db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), DailyFlowDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After fun closeDb() = db.close()
}
