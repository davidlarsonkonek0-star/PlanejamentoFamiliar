package br.com.luminous.wallet.dados.entidade

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "outbox_commands")
data class OutboxEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    @ColumnInfo(name = "idempotency_key")
    val idempotencyKey: String,
    @ColumnInfo(name = "local_number")
    val localNumber: Long,
    @ColumnInfo(name = "command_json")
    val commandJson: String,
    val state: String = "PENDING"
)
