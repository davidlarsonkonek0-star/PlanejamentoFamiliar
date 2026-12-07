package br.com.luminous.wallet.dados.repositorio

import androidx.room.withTransaction
import br.com.luminous.wallet.dados.banco.LuminousWalletDatabase
import br.com.luminous.wallet.dominio.repositorio.Transacao

class RoomTransacao(private val database: LuminousWalletDatabase) : Transacao {
    override suspend fun <T> executar(bloco: suspend () -> T): T = database.withTransaction { bloco() }
}
