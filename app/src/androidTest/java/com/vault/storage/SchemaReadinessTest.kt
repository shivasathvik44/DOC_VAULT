package com.vault.storage

import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.vault.data.local.VaultDatabase
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith

/** First persistent schema is v1: there was no Phase 1 database to migrate. */
@RunWith(AndroidJUnit4::class)
class SchemaReadinessTest {
    @get:Rule
    val migrations =
        MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), VaultDatabase::class.java)

    @Test
    fun exportedSchemaCreatesAndValidatesWithoutDestructiveFallback() {
        val name = "schema-readiness.db"
        migrations.createDatabase(name, 1).use { db ->
            db.query("PRAGMA foreign_key_list(documents)").use { assertTrue(it.count >= 2) }
            db.query("PRAGMA table_info(documents)").use { assertTrue(it.count > 15) }
        }
        migrations.runMigrationsAndValidate(name, 1, true).close()
    }
}
