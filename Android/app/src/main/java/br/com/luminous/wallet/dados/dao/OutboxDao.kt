package br.com.luminous.wallet.dados.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import br.com.luminous.wallet.dados.entidade.OutboxEntity

@Dao
interface OutboxDao {
    @Insert
    suspend fun inserir(command: OutboxEntity)

    @Query("SELECT * FROM outbox_commands WHERE state = :state")
    suspend fun obterPorEstado(state: String): List<OutboxEntity>

    @Query("UPDATE outbox_commands SET state = :newState WHERE id = :id")
    suspend fun atualizarEstado(id: Long, newState: String)
}
