package com.lyldz.yekun.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.lyldz.yekun.domain.DefaultTags
import java.util.UUID

@Database(
    entities = [TagEntity::class, TransactionEntity::class],
    version = 3,
    exportSchema = true
)
abstract class YekunDatabase : RoomDatabase() {

    abstract fun yekunDao(): YekunDao

    companion object {
        private const val DB_NAME = "yekun.db"

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE transactions ADD COLUMN uuid TEXT NOT NULL DEFAULT ''"
                )
                val idsToAssign = mutableListOf<Long>()
                db.query("SELECT id FROM transactions WHERE uuid = ''").use { cursor ->
                    while (cursor.moveToNext()) {
                        idsToAssign.add(cursor.getLong(0))
                    }
                }
                idsToAssign.forEach { id ->
                    db.execSQL(
                        "UPDATE transactions SET uuid = ? WHERE id = ?",
                        arrayOf<Any>(UUID.randomUUID().toString(), id)
                    )
                }
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS index_transactions_uuid " +
                        "ON transactions(uuid)"
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE tags ADD COLUMN kind TEXT NOT NULL DEFAULT 'EXPENSE'"
                )
                // Existing installs get the new default income tags; names already
                // used by a user tag are left untouched (unique name index).
                db.execSQL(
                    "INSERT OR IGNORE INTO tags (name, color_hex, is_default, sort_order, kind) " +
                        "VALUES (?, ?, ?, ?, ?)",
                    arrayOf<Any>("Maaş", 0xFF2DD4BFL, 1, 8, "INCOME")
                )
                db.execSQL(
                    "INSERT OR IGNORE INTO tags (name, color_hex, is_default, sort_order, kind) " +
                        "VALUES (?, ?, ?, ?, ?)",
                    arrayOf<Any>("Ek Gelir", 0xFFA3E635L, 1, 9, "INCOME")
                )
                db.execSQL(
                    "INSERT OR IGNORE INTO tags (name, color_hex, is_default, sort_order, kind) " +
                        "VALUES (?, ?, ?, ?, ?)",
                    arrayOf<Any>("Diğer Gelir", 0xFF94A3B8L, 1, 10, "INCOME")
                )
            }
        }

        @Volatile
        private var instance: YekunDatabase? = null

        fun getInstance(context: Context): YekunDatabase {
            return instance ?: synchronized(this) {
                instance ?: buildDatabase(context.applicationContext).also { instance = it }
            }
        }

        private fun buildDatabase(context: Context): YekunDatabase {
            return Room.databaseBuilder(context, YekunDatabase::class.java, DB_NAME)
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                .addCallback(object : Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        super.onCreate(db)
                        DefaultTags.list.forEach { tag ->
                            db.execSQL(
                                """
                                INSERT OR IGNORE INTO tags (name, color_hex, is_default, sort_order, kind)
                                VALUES (?, ?, ?, ?, ?)
                                """.trimIndent(),
                                arrayOf<Any>(
                                    tag.name,
                                    tag.colorHex,
                                    if (tag.isDefault) 1 else 0,
                                    tag.sortOrder,
                                    tag.kind.name
                                )
                            )
                        }
                    }
                })
                .build()
        }
    }
}
