package com.lyldz.yekun.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.lyldz.yekun.domain.Tag
import com.lyldz.yekun.domain.TagKind
import com.lyldz.yekun.domain.Transaction
import com.lyldz.yekun.domain.TransactionType

@Entity(
    tableName = "tags",
    indices = [Index(value = ["name"], unique = true)]
)
data class TagEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val name: String,
    @ColumnInfo(name = "color_hex")
    val colorHex: Long,
    @ColumnInfo(name = "is_default")
    val isDefault: Boolean = false,
    @ColumnInfo(name = "sort_order")
    val sortOrder: Int = 0,
    @ColumnInfo(name = "kind")
    val kind: String = TagKind.EXPENSE.name
)

@Entity(
    tableName = "transactions",
    foreignKeys = [
        ForeignKey(
            entity = TagEntity::class,
            parentColumns = ["id"],
            childColumns = ["tag_id"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["uuid"], unique = true),
        Index(value = ["month_key"]),
        Index(value = ["timestamp_millis"]),
        Index(value = ["tag_id"])
    ]
)
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    @ColumnInfo(name = "uuid")
    val uuid: String,
    val type: String,
    @ColumnInfo(name = "amount_kurus")
    val amountKurus: Long,
    @ColumnInfo(name = "tag_id")
    val tagId: Long?,
    @ColumnInfo(name = "tag_name")
    val tagName: String,
    val note: String = "",
    @ColumnInfo(name = "timestamp_millis")
    val timestampMillis: Long,
    @ColumnInfo(name = "month_key")
    val monthKey: String
)

data class MonthAggregateRow(
    @ColumnInfo(name = "month_key")
    val monthKey: String,
    @ColumnInfo(name = "total_income")
    val totalIncome: Long,
    @ColumnInfo(name = "total_expense")
    val totalExpense: Long,
    @ColumnInfo(name = "tx_count")
    val txCount: Int
)

fun TagEntity.toDomain(): Tag = Tag(
    id = id,
    name = name,
    colorHex = colorHex,
    isDefault = isDefault,
    sortOrder = sortOrder,
    kind = TagKind.fromStorage(kind)
)

fun Tag.toEntity(): TagEntity = TagEntity(
    id = id,
    name = name,
    colorHex = colorHex,
    isDefault = isDefault,
    sortOrder = sortOrder,
    kind = kind.name
)

fun TransactionEntity.toDomain(): Transaction = Transaction(
    id = id,
    type = TransactionType.fromStorage(type),
    amountKurus = amountKurus,
    tagId = tagId,
    tagName = tagName,
    note = note,
    timestampMillis = timestampMillis,
    monthKey = monthKey,
    uuid = uuid
)

fun Transaction.toEntity(): TransactionEntity = TransactionEntity(
    id = id,
    uuid = uuid,
    type = type.storageValue,
    amountKurus = amountKurus,
    tagId = tagId,
    tagName = tagName,
    note = note,
    timestampMillis = timestampMillis,
    monthKey = monthKey
)
