package br.com.luminous.wallet.dominio.casodeuso

import br.com.luminous.wallet.comum.LogUtils
import br.com.luminous.wallet.dominio.modelo.*
import br.com.luminous.wallet.dominio.repositorio.*

class GerenciarCadastrosUseCase(
    private val contas: ContaRepositorio,
    private val categorias: CategoriaRepositorio,
    private val cartoes: CartaoRepositorio,
    private val auditoria: AuditoriaRepositorio,
    private val transacao: Transacao
) {
    private fun normalizarNome(texto: String) = texto.trim().replace(Regex("\\s+"), " ")

    suspend fun salvarConta(id: String?, nome: String, tipo: TipoConta, saldoInicial: Long, idNovo: String? = null): Result<Conta> = transacao.executar operacao@{
        LogUtils.i("GerenciarCadastros", "salvarConta: id=$id, nome=$nome, tipo=$tipo")
        val limpo = normalizarNome(nome)
        if (limpo.isBlank()) return@operacao Result.failure(IllegalArgumentException("Informe o nome da conta."))
        if (id == null && idNovo != null) contas.obterPorId(idNovo)?.let { return@operacao Result.success(it) }
        val antes = id?.let { contas.obterPorId(it) }
        if (id != null && antes == null) return@operacao Result.failure(IllegalArgumentException("Conta não encontrada."))
        if (contas.obterTodas(false).any { it.id != id && normalizarNome(it.nome).equals(limpo, true) }) {
            return@operacao Result.failure(IllegalArgumentException("Já existe uma conta ativa com esse nome."))
        }
        val depois = antes?.copy(nome = limpo, tipo = tipo) ?: Conta(id = idNovo ?: java.util.UUID.randomUUID().toString(), nome = limpo, tipo = tipo, saldoInicial = saldoInicial)
        if (antes != depois) {
            contas.salvar(depois)
            auditoria.registrar(EventoAuditoria(entidade = "Conta", entidadeId = depois.id,
                operacao = if (antes == null) "CRIACAO" else "EDICAO", antes = antes?.toString(), depois = depois.toString()))
        }
        Result.success(depois)
    }

    suspend fun salvarCategoria(id: String?, nome: String, tipo: TipoCategoria, idNovo: String? = null): Result<Categoria> = transacao.executar operacao@{
        LogUtils.i("GerenciarCadastros", "salvarCategoria: id=$id, nome=$nome, tipo=$tipo")
        val limpo = normalizarNome(nome)
        if (limpo.isBlank()) return@operacao Result.failure(IllegalArgumentException("Informe o nome da categoria."))
        if (id == null && idNovo != null) categorias.obterPorId(idNovo)?.let { return@operacao Result.success(it) }
        val antes = id?.let { categorias.obterPorId(it) }
        if (id != null && antes == null) return@operacao Result.failure(IllegalArgumentException("Categoria não encontrada."))
        if (antes != null && antes.tipo != tipo) return@operacao Result.failure(IllegalArgumentException("O tipo de uma categoria existente é preservado."))
        if (categorias.obterPorTipo(tipo).any { it.id != id && normalizarNome(it.nome).equals(limpo, true) }) {
            return@operacao Result.failure(IllegalArgumentException("Já existe uma categoria ativa com esse nome e tipo."))
        }
        val depois = antes?.copy(nome = limpo) ?: Categoria(id = idNovo ?: java.util.UUID.randomUUID().toString(), nome = limpo, tipo = tipo)
        if (antes != depois) {
            categorias.salvar(depois)
            auditoria.registrar(EventoAuditoria(entidade = "Categoria", entidadeId = depois.id,
                operacao = if (antes == null) "CRIACAO" else "EDICAO", antes = antes?.toString(), depois = depois.toString()))
        }
        Result.success(depois)
    }

    suspend fun arquivarConta(id: String, arquivada: Boolean): Result<Unit> = transacao.executar operacao@{
        LogUtils.i("GerenciarCadastros", "arquivarConta: id=$id, arquivada=$arquivada")
        val conta = contas.obterPorId(id) ?: return@operacao Result.failure(IllegalArgumentException("Conta não encontrada."))
        if (conta.arquivada == arquivada) return@operacao Result.success(Unit)
        val ativas = contas.obterTodas(false)
        if (arquivada && ativas.size <= 1) return@operacao Result.failure(IllegalArgumentException("Cadastre outra conta antes de arquivar a última conta ativa."))
        if (!arquivada && ativas.any { normalizarNome(it.nome).equals(normalizarNome(conta.nome), true) }) return@operacao Result.failure(IllegalArgumentException("Renomeie a conta: já existe outra ativa com esse nome."))
        contas.arquivar(id, arquivada)
        auditoria.registrar(EventoAuditoria(entidade = "Conta", entidadeId = id, operacao = if (arquivada) "ARQUIVAMENTO" else "REATIVACAO", antes = conta.toString(), depois = conta.copy(arquivada = arquivada).toString()))
        Result.success(Unit)
    }

    suspend fun arquivarCategoria(id: String, arquivada: Boolean): Result<Unit> = transacao.executar operacao@{
        LogUtils.i("GerenciarCadastros", "arquivarCategoria: id=$id, arquivada=$arquivada")
        val cat = categorias.obterPorId(id) ?: return@operacao Result.failure(IllegalArgumentException("Categoria não encontrada."))
        if (cat.arquivada == arquivada) return@operacao Result.success(Unit)
        if (!arquivada && categorias.obterPorTipo(cat.tipo).any { normalizarNome(it.nome).equals(normalizarNome(cat.nome), true) }) return@operacao Result.failure(IllegalArgumentException("Renomeie a categoria: já existe outra ativa com esse nome e tipo."))
        categorias.arquivar(id, arquivada)
        auditoria.registrar(EventoAuditoria(entidade = "Categoria", entidadeId = id, operacao = if (arquivada) "ARQUIVAMENTO" else "REATIVACAO", antes = cat.toString(), depois = cat.copy(arquivada = arquivada).toString()))
        Result.success(Unit)
    }

    suspend fun arquivarCartao(id: String, arquivado: Boolean): Result<Unit> = transacao.executar operacao@{
        LogUtils.i("GerenciarCadastros", "arquivarCartao: id=$id, arquivado=$arquivado")
        val cartao = cartoes.obterPorId(id) ?: return@operacao Result.failure(IllegalArgumentException("Cartão não encontrado."))
        if (cartao.arquivado == arquivado) return@operacao Result.success(Unit)
        if (!arquivado && cartoes.obterTodos(false).any { normalizarNome(it.nome).equals(normalizarNome(cartao.nome), true) }) {
            return@operacao Result.failure(IllegalArgumentException("Renomeie o cartão: já existe outro ativo com esse nome."))
        }
        cartoes.arquivar(id, arquivado)
        auditoria.registrar(EventoAuditoria(entidade = "Cartao", entidadeId = id, operacao = if (arquivado) "ARQUIVAMENTO" else "REATIVACAO", antes = cartao.toString(), depois = cartao.copy(arquivado = arquivado).toString()))
        Result.success(Unit)
    }
}
