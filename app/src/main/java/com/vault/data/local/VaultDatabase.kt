package com.vault.data.local

import android.content.Context
import androidx.room.*
import java.io.File
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "vault_control")
data class VaultControl(
    @PrimaryKey val id: Int = 1,
    val initialized: Boolean = false,
    val keyCheck: ByteArray,
    val theme: String = "System",
    val layout: String = "Grid",
    val motion: String = "System",
    val sort: String = "Custom",
)

@Entity(
    tableName = "collections",
    foreignKeys =
        [
            ForeignKey(
                entity = CollectionEntity::class,
                parentColumns = ["id"],
                childColumns = ["parentId"],
                onDelete = ForeignKey.RESTRICT,
            )
        ],
    indices = [Index("parentId"), Index("vaultId")],
)
data class CollectionEntity(
    @PrimaryKey val id: String,
    val parentId: String?,
    val nameCipher: ByteArray,
    val icon: String,
    val color: String,
    val position: Int,
    val created: Long,
    val modified: Long,
    val vaultId: Int = 1,
)

@Entity(tableName = "batches", indices = [Index("vaultId")])
data class BatchEntity(
    @PrimaryKey val id: String,
    val state: String,
    val created: Long,
    val vaultId: Int = 1,
)

@Entity(
    tableName = "documents",
    foreignKeys =
        [
            ForeignKey(
                entity = CollectionEntity::class,
                parentColumns = ["id"],
                childColumns = ["parentId"],
                onDelete = ForeignKey.RESTRICT,
            ),
            ForeignKey(
                entity = BatchEntity::class,
                parentColumns = ["id"],
                childColumns = ["batchId"],
                onDelete = ForeignKey.RESTRICT,
            ),
        ],
    indices =
        [
            Index("parentId"),
            Index("batchId"),
            Index("fingerprint"),
            Index(value = ["storageId"], unique = true),
            Index("state"),
            Index("vaultId"),
        ],
)
data class DocumentEntity(
    @PrimaryKey val id: String,
    val parentId: String,
    val metadata: ByteArray,
    val mime: String = "application/pdf",
    val originalSize: Long,
    val encryptedSize: Long = 0,
    val pages: Int? = null,
    val storageId: String,
    val fingerprint: ByteArray? = null,
    val color: String,
    val icon: String,
    val pinned: Boolean,
    val position: Int,
    val created: Long,
    val modified: Long,
    val accessed: Long? = null,
    val formatVersion: Int = 1,
    val batchId: String,
    val state: String = "Importing",
    val verifiedAt: Long? = null,
    @ColumnInfo(defaultValue = "0") val lastViewedPage: Int = 0,
    @ColumnInfo(defaultValue = "0") val previewEnabled: Boolean = false,
    val vaultId: Int = 1,
)

@Entity(tableName = "recovery_notices", indices = [Index("vaultId")])
data class RecoveryNotice(@PrimaryKey val id: String, val code: String, val vaultId: Int = 1)

data class DatabaseVault(
    @Embedded val control: VaultControl,
    @Relation(parentColumn = "id", entityColumn = "vaultId")
    val collections: List<CollectionEntity>,
    @Relation(parentColumn = "id", entityColumn = "vaultId") val documents: List<DocumentEntity>,
    @Relation(parentColumn = "id", entityColumn = "vaultId") val batches: List<BatchEntity>,
    @Relation(parentColumn = "id", entityColumn = "vaultId") val notices: List<RecoveryNotice>,
)

@Dao
interface VaultDao {
    @Transaction
    @Query("SELECT * FROM vault_control WHERE id=1")
    fun observe(): Flow<DatabaseVault?>

    @Transaction @Query("SELECT * FROM vault_control WHERE id=1") suspend fun read(): DatabaseVault?

    @Query("SELECT * FROM documents") suspend fun documents(): List<DocumentEntity>

    @Query("SELECT * FROM batches") suspend fun batches(): List<BatchEntity>

    @Query("SELECT COUNT(*) FROM collections") suspend fun collectionCount(): Int

    @Upsert suspend fun control(value: VaultControl)

    @Upsert suspend fun collections(values: List<CollectionEntity>)

    @Upsert suspend fun document(value: DocumentEntity)

    @Upsert suspend fun batch(value: BatchEntity)

    @Upsert suspend fun notice(value: RecoveryNotice)

    @Query("DELETE FROM documents WHERE id=:id") suspend fun deleteDocument(id: String)

    @Query("DELETE FROM batches WHERE id=:id") suspend fun deleteBatch(id: String)

    @Query("DELETE FROM collections WHERE id=:id") suspend fun deleteCollection(id: String)
}

@Database(
    entities =
        [
            VaultControl::class,
            CollectionEntity::class,
            DocumentEntity::class,
            BatchEntity::class,
            RecoveryNotice::class,
        ],
    version = 2,
    exportSchema = true,
)
abstract class VaultDatabase : RoomDatabase() {
    abstract fun dao(): VaultDao

    companion object {
        val MIGRATION_1_2 =
            object : androidx.room.migration.Migration(1, 2) {
                override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                    db.execSQL(
                        "ALTER TABLE documents ADD COLUMN lastViewedPage INTEGER NOT NULL DEFAULT 0"
                    )
                    db.execSQL(
                        "ALTER TABLE documents ADD COLUMN previewEnabled INTEGER NOT NULL DEFAULT 0"
                    )
                }
            }

        fun open(context: Context, root: File): VaultDatabase =
            Room.databaseBuilder(
                    context,
                    VaultDatabase::class.java,
                    File(root, "vault.db").absolutePath,
                )
                .addMigrations(MIGRATION_1_2)
                .addCallback(
                    object : Callback() {
                        override fun onOpen(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                            db.execSQL("PRAGMA synchronous=FULL")
                        }
                    }
                )
                .build()
    }
}
