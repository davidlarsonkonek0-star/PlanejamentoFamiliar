package br.com.luminous.wallet.dados.entidade

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "sync_state")
data class SyncStateEntity(
    @PrimaryKey
    val id: String = "default_sync_state",
    @ColumnInfo(name = "area_id")
    val areaId: String,
    @ColumnInfo(name = "device_id")
    val deviceId: String,
    @ColumnInfo(name = "write_generation")
    val writeGeneration: Long,
    @ColumnInfo(name = "last_financial_revision")
    val lastFinancialRevision: Long,
    @ColumnInfo(name = "changelog_cursor")
    val changelogCursor: Long
)
