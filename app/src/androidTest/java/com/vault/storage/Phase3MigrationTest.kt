package com.vault.storage

import androidx.room.testing.MigrationTestHelper
import androidx.test.platform.app.InstrumentationRegistry
import com.vault.data.local.VaultDatabase
import org.junit.*
import org.junit.Assert.*

class Phase3MigrationTest {
    @get:Rule
    val helper =
        MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), VaultDatabase::class.java)

    @Test
    fun v1ToV2PreservesEncryptedFieldsIdentifiersAndPreferences() {
        val name = "phase3-migration.db"
        helper.createDatabase(name, 1).use { db ->
            db.execSQL(
                "INSERT INTO vault_control (id,initialized,keyCheck,theme,layout,motion,sort) VALUES (1,1,X'010203','Dark','List','Reduced','Name')"
            )
            db.execSQL(
                "INSERT INTO collections (id,parentId,nameCipher,icon,color,position,created,modified,vaultId) VALUES ('other',NULL,X'040506','Folder','Sage',0,10,11,1)"
            )
            db.execSQL(
                "INSERT INTO batches (id,state,created,vaultId) VALUES ('batch','Ready',10,1)"
            )
            db.execSQL(
                "INSERT INTO documents (id,parentId,metadata,mime,originalSize,encryptedSize,pages,storageId,fingerprint,color,icon,pinned,position,created,modified,accessed,formatVersion,batchId,state,verifiedAt,vaultId) VALUES ('doc','other',X'ABCDEF','application/pdf',100,200,NULL,'storage',X'102030','Rose','Travel',1,7,10,11,12,1,'batch','Ready',13,1)"
            )
        }
        helper.runMigrationsAndValidate(name, 2, true, VaultDatabase.MIGRATION_1_2).use { db ->
            db.query(
                    "SELECT metadata,storageId,fingerprint,position,lastViewedPage,previewEnabled FROM documents WHERE id='doc'"
                )
                .use { c ->
                    assertTrue(c.moveToFirst())
                    assertArrayEquals(
                        byteArrayOf(0xAB.toByte(), 0xCD.toByte(), 0xEF.toByte()),
                        c.getBlob(0),
                    )
                    assertEquals("storage", c.getString(1))
                    assertArrayEquals(byteArrayOf(16, 32, 48), c.getBlob(2))
                    assertEquals(7, c.getInt(3))
                    assertEquals(0, c.getInt(4))
                    assertEquals(0, c.getInt(5))
                }
            db.query("SELECT theme,layout,motion,sort FROM vault_control").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals(
                    listOf("Dark", "List", "Reduced", "Name"),
                    (0..3).map { c.getString(it) },
                )
            }
        }
    }
}
