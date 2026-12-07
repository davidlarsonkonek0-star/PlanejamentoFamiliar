package br.com.luminous.wallet.dominio.repositorio

/** Mantém as alterações financeiras e sua auditoria na mesma unidade atômica. */
interface Transacao {
    suspend fun <T> executar(bloco: suspend () -> T): T
}
