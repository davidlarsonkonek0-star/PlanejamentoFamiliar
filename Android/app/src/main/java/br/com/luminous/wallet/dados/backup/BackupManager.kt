package br.com.luminous.wallet.dados.backup

import android.content.Context
import androidx.room.withTransaction
import br.com.luminous.wallet.comum.SegurancaUtils
import br.com.luminous.wallet.dados.banco.LuminousWalletDatabase
import br.com.luminous.wallet.dados.entidade.*
import kotlinx.coroutines.CancellationException
import com.google.gson.JsonParser
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class DadosTabelas(
    val contas: List<ContaEntity>,
    val categorias: List<CategoriaEntity>,
    val lancamentos: List<LancamentoEntity>,
    val cartoes: List<CartaoEntity>,
    val faturas: List<FaturaEntity>,
    val planosParcelas: List<PlanoParcelasEntity>,
    val recorrencias: List<RecorrenciaEntity>,
    val orcamentos: List<OrcamentoEntity>,
    val metas: List<MetaEntity>,
    val aportesMeta: List<AporteMetaEntity>,
    val auditoria: List<AuditoriaEntity>,
    val backupsMetadados: List<BackupMetadadosEntity>
)

internal data class RestauracaoPreparada(val proprietarioId: String?, val dados: DadosTabelas)

class BackupManager(
    private val database: LuminousWalletDatabase,
    private val proprietarioId: String? = null
) {
    suspend fun exportarParaLwb(senha: String? = null): String {
        val dados = database.withTransaction {
            DadosTabelas(
                contas = database.contaDao().obterTodas(true, proprietarioId),
                categorias = database.categoriaDao().obterTodas(true, proprietarioId),
                lancamentos = database.lancamentoDao().obterTodos(true, proprietarioId),
                cartoes = database.cartaoDao().obterTodos(true, proprietarioId),
                faturas = database.faturaDao().obterTodas(proprietarioId),
                planosParcelas = database.planoParcelasDao().obterTodos(proprietarioId),
                recorrencias = database.recorrenciaDao().obterTodas(false, proprietarioId),
                orcamentos = database.orcamentoDao().obterTodos(proprietarioId),
                metas = database.metaDao().obterTodas(true, proprietarioId),
                aportesMeta = database.aporteMetaDao().obterTodos(proprietarioId),
                auditoria = database.auditoriaDao().obterTodos(proprietarioId),
                backupsMetadados = database.backupMetadadosDao().obterTodos(proprietarioId)
            )
        }
        val texto = BackupCodec.codificar(dados, proprietarioId)
        return if (senha == null) texto else BackupCriptografado.cifrar(texto, senha)
    }

    fun ler(conteudo: String, senha: String? = null): DadosTabelas =
        lerDados(conteudo, desproteger(conteudo, senha), proprietarioId)

    internal fun prepararRestauracao(conteudo: String, senha: String?): RestauracaoPreparada {
        val json = desproteger(conteudo, senha)
        val destino = if (BackupCriptografado.protegido(conteudo)) {
            val manifesto = JsonParser.parseString(json).asJsonObject.getAsJsonObject("manifesto")
            if (manifesto?.get("versaoEsquema")?.asInt == 2) {
                val dados = BackupCodec.decodificar(json)
                val donos = proprietarios(dados)
                require(donos.isNotEmpty() && donos.size == 1) { "O backup antigo deve conter registros de um único perfil." }
                return RestauracaoPreparada(donos.single(), dados)
            }
            manifesto?.takeIf { it.get("versaoEsquema")?.asInt == 3 }
                ?.get("perfilPessoal")?.takeUnless { it.isJsonNull }?.asString ?: proprietarioId
        } else proprietarioId
        return RestauracaoPreparada(destino, lerDados(conteudo, json, destino))
    }

    private fun desproteger(conteudo: String, senha: String?): String =
        if (BackupCriptografado.protegido(conteudo)) {
            BackupCriptografado.decifrar(conteudo, requireNotNull(senha) { "Informe a senha do backup." })
        } else conteudo

    private fun lerDados(conteudo: String, json: String, proprietarioId: String?): DadosTabelas {
        val dados = BackupCodec.decodificar(json, proprietarioId)
        if (proprietarioId != null) {
            val donos = proprietarios(dados)
            require(donos.all { it == proprietarioId }) { "O backup contém registros de outro perfil." }
            if (donos.isEmpty()) {
                require(BackupCriptografado.protegido(conteudo) &&
                    JsonParser.parseString(json).asJsonObject.getAsJsonObject("manifesto")
                        .get("versaoEsquema").asInt == 3) {
                    "Backup vazio sem identificação protegida do perfil."
                }
            }
        }
        return dados
    }

    private fun proprietarios(dados: DadosTabelas): Set<String> = buildSet {
        dados.contas.forEach { add(it.proprietarioId) }
        dados.categorias.forEach { add(it.proprietarioId) }
        dados.lancamentos.forEach { add(it.proprietarioId) }
        dados.cartoes.forEach { add(it.proprietarioId) }
        dados.faturas.forEach { add(it.proprietarioId) }
        dados.planosParcelas.forEach { add(it.proprietarioId) }
        dados.recorrencias.forEach { add(it.proprietarioId) }
        dados.orcamentos.forEach { add(it.proprietarioId) }
        dados.metas.forEach { add(it.proprietarioId) }
        dados.aportesMeta.forEach { add(it.proprietarioId) }
        dados.auditoria.forEach { add(it.proprietarioId) }
        dados.backupsMetadados.forEach { add(it.proprietarioId) }
    }

    suspend fun restaurarDeLwb(conteudoLwb: String, senha: String? = null): Result<Boolean> = try {
        substituir(ler(conteudoLwb, senha))
        Result.success(true)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    internal suspend fun recuperarPerfil(contexto: Context, dados: DadosTabelas, nome: String, pin: String) {
        val destino = requireNotNull(proprietarioId)
        recuperacao.withLock {
            require(SegurancaUtils.podeRecuperarPerfil(contexto, destino)) {
                "Abra o perfil original para restaurar este arquivo."
            }
            require(nome.trim().length in 1..120 && SegurancaUtils.pinNovoValido(pin))
            substituir(dados)
            SegurancaUtils.registrarPerfilRecuperado(contexto, destino, nome, pin)
        }
    }

    private companion object {
        val recuperacao = Mutex()
    }

    internal suspend fun substituir(dados: DadosTabelas) {
        if (proprietarioId != null) {
            require(proprietarios(dados).all { it == proprietarioId }) { "O backup contém registros de outro perfil." }
        }
        database.withTransaction {
            // Qualquer falha desfaz inclusive a limpeza; os bancos nunca são mesclados.
            database.limpezaDao().limpar(proprietarioId)
            dados.contas.forEach { database.contaDao().salvar(it, proprietarioId) }
            dados.categorias.forEach { database.categoriaDao().salvar(it, proprietarioId) }
            dados.cartoes.forEach { database.cartaoDao().salvar(it, proprietarioId) }
            dados.faturas.forEach { database.faturaDao().salvar(it, proprietarioId) }
            dados.planosParcelas.forEach { database.planoParcelasDao().salvar(it, proprietarioId) }
            dados.recorrencias.forEach { database.recorrenciaDao().salvar(it, proprietarioId) }
            dados.lancamentos.forEach { database.lancamentoDao().salvar(it, proprietarioId) }
            dados.orcamentos.forEach { database.orcamentoDao().salvar(it, proprietarioId) }
            dados.metas.forEach { database.metaDao().salvar(it, proprietarioId) }
            dados.aportesMeta.forEach { database.aporteMetaDao().salvar(it, proprietarioId) }
            dados.auditoria.forEach { database.auditoriaDao().registrar(it) }
            dados.backupsMetadados.forEach { database.backupMetadadosDao().registrar(it) }
        }
    }
}
