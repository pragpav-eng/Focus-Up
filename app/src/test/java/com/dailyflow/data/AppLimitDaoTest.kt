package com.dailyflow.data

import com.dailyflow.data.local.entity.AppLimitEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AppLimitDaoTest : DaoTestBase() {
    private fun limit(pkg: String, minutes: Int = 60, id: Long = 0) =
        AppLimitEntity(id = id, packageName = pkg, dailyLimitMinutes = minutes, warningThresholdPercent = 80, enabled = true)

    @Test fun `upsert and fetch by id and package`() = runTest {
        val id = db.appLimitDao().upsert(limit("com.a"))
        assertEquals("com.a", db.appLimitDao().getById(id)?.packageName)
        assertEquals(id, db.appLimitDao().getByPackage("com.a")?.id)
        assertNull(db.appLimitDao().getByPackage("com.missing"))
    }

    @Test fun `upserting with the same id updates the row`() = runTest {
        val id = db.appLimitDao().upsert(limit("com.a", 30))
        db.appLimitDao().upsert(limit("com.a", 45, id = id))
        val all = db.appLimitDao().observeAll().first()
        assertEquals(1, all.size)
        assertEquals(45, all.single().dailyLimitMinutes)
    }

    @Test fun `package name is unique across limits`() = runTest {
        db.appLimitDao().upsert(limit("com.a", 30))
        db.appLimitDao().upsert(limit("com.a", 90))
        assertEquals(listOf(90), db.appLimitDao().observeAll().first().map { it.dailyLimitMinutes })
    }

    @Test fun `delete removes only the targeted limit`() = runTest {
        val a = db.appLimitDao().upsert(limit("com.a"))
        db.appLimitDao().upsert(limit("com.b"))
        db.appLimitDao().delete(a)
        assertEquals(listOf("com.b"), db.appLimitDao().observeAll().first().map { it.packageName })
    }
}
