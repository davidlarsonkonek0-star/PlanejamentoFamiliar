package br.com.luminous.wallet.dados.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import br.com.luminous.wallet.dados.entidade.SyncStateEntity

@Dao
interface SyncStateDao {
    @Query("SELECT * FROM sync_state WHERE id = 'default_sync_state'")
    suspend fun obterEstado(): SyncStateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun salvar(state: SyncStateEntity)
}
