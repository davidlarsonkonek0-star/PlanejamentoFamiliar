-- ============================================================================
-- LUMINOUS WALLET - Schema Relacional PostgreSQL (Especificacao v2.2)
-- Modelo normalizado em portugues para atender Finanças Pessoais e Caixa da Casa
-- Valores monetarios sempre em BIGINT (centavos inteiros, sem ponto flutuante)
-- ============================================================================

CREATE EXTENSION IF NOT EXISTS "pgcrypto";

-- ----------------------------------------------------------------------------
-- 1. IDENTIDADE, PERFIL, DISPOSITIVOS E SESSOES
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS usuarios (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    email           VARCHAR(254) NOT NULL UNIQUE,
    senha_hash      TEXT NOT NULL,
    nome            VARCHAR(120),
    apelido         VARCHAR(60),
    foto_tipo       VARCHAR(30),
    foto_base64     TEXT,
    revisao         BIGINT NOT NULL DEFAULT 1 CHECK (revisao > 0),
    criado_em       TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS dispositivos (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    usuario_id      UUID NOT NULL REFERENCES usuarios(id) ON DELETE CASCADE,
    nome            VARCHAR(120) NOT NULL,
    criado_em       TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    revogado_em     TIMESTAMPTZ
);

CREATE TABLE IF NOT EXISTS sessoes (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    usuario_id      UUID NOT NULL REFERENCES usuarios(id) ON DELETE CASCADE,
    dispositivo_id  UUID NOT NULL REFERENCES dispositivos(id) ON DELETE CASCADE,
    criada_em       TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    expira_em       TIMESTAMPTZ NOT NULL,
    revogada_em     TIMESTAMPTZ
);

CREATE INDEX IF NOT EXISTS idx_dispositivos_usuario ON dispositivos(usuario_id);
CREATE INDEX IF NOT EXISTS idx_sessoes_usuario ON sessoes(usuario_id);

-- ----------------------------------------------------------------------------
-- 2. FAMILIAS, VINCULOS, DESCOBERTA, CONVITES, PEDIDOS E SUCESSAO
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS familias (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    nome                VARCHAR(120) NOT NULL,
    fuso_horario        VARCHAR(80) NOT NULL DEFAULT 'America/Sao_Paulo',
    responsavel_id      UUID NOT NULL REFERENCES usuarios(id),
    descoberta_ativa    BOOLEAN NOT NULL DEFAULT FALSE,
    apelido_descoberta  VARCHAR(60),
    revisao_descoberta  BIGINT NOT NULL DEFAULT 1 CHECK (revisao_descoberta > 0),
    revisao             BIGINT NOT NULL DEFAULT 1 CHECK (revisao > 0),
    criada_em           TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS vinculos_familiares (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    familia_id      UUID NOT NULL REFERENCES familias(id) ON DELETE CASCADE,
    usuario_id      UUID NOT NULL REFERENCES usuarios(id) ON DELETE CASCADE,
    papel           VARCHAR(20) NOT NULL CHECK (papel IN ('RESPONSAVEL', 'ADMINISTRADOR', 'INTEGRANTE')),
    ativo           BOOLEAN NOT NULL DEFAULT TRUE,
    revisao         BIGINT NOT NULL DEFAULT 1 CHECK (revisao > 0),
    criado_em       TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    UNIQUE (familia_id, usuario_id)
);

CREATE TABLE IF NOT EXISTS codigos_entrada (
    familia_id      UUID PRIMARY KEY REFERENCES familias(id) ON DELETE CASCADE,
    codigo_hash     VARCHAR(128) NOT NULL,
    expira_em       TIMESTAMPTZ NOT NULL,
    revisao         BIGINT NOT NULL DEFAULT 1 CHECK (revisao > 0),
    atualizado_em   TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS convites_familia (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    familia_id      UUID NOT NULL REFERENCES familias(id) ON DELETE CASCADE,
    email           VARCHAR(254) NOT NULL,
    papel           VARCHAR(20) NOT NULL CHECK (papel IN ('ADMINISTRADOR', 'INTEGRANTE')),
    codigo_hash     VARCHAR(128) NOT NULL,
    expira_em       TIMESTAMPTZ NOT NULL,
    usado_por_id    UUID REFERENCES usuarios(id),
    criado_em       TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS solicitacoes_entrada (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    familia_id      UUID NOT NULL REFERENCES familias(id) ON DELETE CASCADE,
    usuario_id      UUID NOT NULL REFERENCES usuarios(id) ON DELETE CASCADE,
    canal           VARCHAR(20) NOT NULL CHECK (canal IN ('DIRETA', 'CODIGO')),
    codigo_hash     VARCHAR(128),
    estado          VARCHAR(20) NOT NULL CHECK (estado IN ('PENDENTE', 'APROVADA', 'RECUSADA')),
    criada_em       TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    decidida_em     TIMESTAMPTZ,
    decidida_por_id UUID REFERENCES usuarios(id),
    revisao         BIGINT NOT NULL DEFAULT 1 CHECK (revisao > 0)
);

CREATE UNIQUE INDEX IF NOT EXISTS uq_solicitacao_pendente
    ON solicitacoes_entrada(familia_id, usuario_id)
    WHERE estado = 'PENDENTE';

CREATE TABLE IF NOT EXISTS sucessoes (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    familia_id      UUID NOT NULL REFERENCES familias(id) ON DELETE CASCADE,
    responsavel_id  UUID NOT NULL REFERENCES usuarios(id),
    sucessor_id     UUID NOT NULL REFERENCES usuarios(id),
    expira_em       TIMESTAMPTZ NOT NULL,
    confirmada      BOOLEAN NOT NULL DEFAULT FALSE,
    revisao_familia BIGINT NOT NULL,
    criada_em       TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- ----------------------------------------------------------------------------
-- 3. CONTAS, CATEGORIAS, PERMISSOES, LANCAMENTOS E COMENTARIOS
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS contas (
    id                      UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    escopo_tipo             VARCHAR(10) NOT NULL CHECK (escopo_tipo IN ('PESSOAL', 'CASA')),
    usuario_id              UUID REFERENCES usuarios(id) ON DELETE CASCADE,
    familia_id              UUID REFERENCES familias(id) ON DELETE CASCADE,
    nome                    VARCHAR(120) NOT NULL,
    tipo                    VARCHAR(20) NOT NULL CHECK (tipo IN ('CORRENTE', 'POUPANCA', 'CARTEIRA')),
    moeda                   VARCHAR(10) NOT NULL DEFAULT 'BRL',
    saldo_inicial_centavos  BIGINT NOT NULL DEFAULT 0,
    saldo_centavos          BIGINT NOT NULL DEFAULT 0,
    arquivada               BOOLEAN NOT NULL DEFAULT FALSE,
    revisao                 BIGINT NOT NULL DEFAULT 1 CHECK (revisao > 0),
    criada_em               TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CHECK (
        (escopo_tipo = 'PESSOAL' AND usuario_id IS NOT NULL AND familia_id IS NULL) OR
        (escopo_tipo = 'CASA' AND familia_id IS NOT NULL AND usuario_id IS NULL)
    )
);

CREATE TABLE IF NOT EXISTS permissoes_contas (
    id                      UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    familia_id              UUID NOT NULL REFERENCES familias(id) ON DELETE CASCADE,
    conta_id                UUID NOT NULL REFERENCES contas(id) ON DELETE CASCADE,
    titular_id              UUID NOT NULL REFERENCES usuarios(id) ON DELETE CASCADE,
    autorizado_id           UUID NOT NULL REFERENCES usuarios(id) ON DELETE CASCADE,
    vinculo_titular_id      UUID NOT NULL REFERENCES vinculos_familiares(id),
    vinculo_autorizado_id   UUID NOT NULL REFERENCES vinculos_familiares(id),
    acao                    VARCHAR(10) NOT NULL CHECK (acao IN ('LEITURA', 'EDICAO')),
    revogada_em             TIMESTAMPTZ,
    revisao                 BIGINT NOT NULL DEFAULT 1 CHECK (revisao > 0),
    criada_em               TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS categorias (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    escopo_tipo     VARCHAR(10) NOT NULL CHECK (escopo_tipo IN ('PESSOAL', 'CASA')),
    usuario_id      UUID REFERENCES usuarios(id) ON DELETE CASCADE,
    familia_id      UUID REFERENCES familias(id) ON DELETE CASCADE,
    nome            VARCHAR(120) NOT NULL,
    natureza        VARCHAR(20) NOT NULL CHECK (natureza IN ('RECEITA', 'DESPESA')),
    arquivada       BOOLEAN NOT NULL DEFAULT FALSE,
    revisao         BIGINT NOT NULL DEFAULT 1 CHECK (revisao > 0),
    CHECK (
        (escopo_tipo = 'PESSOAL' AND usuario_id IS NOT NULL AND familia_id IS NULL) OR
        (escopo_tipo = 'CASA' AND familia_id IS NOT NULL AND usuario_id IS NULL)
    )
);

CREATE TABLE IF NOT EXISTS lancamentos (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    escopo_tipo         VARCHAR(10) NOT NULL CHECK (escopo_tipo IN ('PESSOAL', 'CASA')),
    usuario_id          UUID REFERENCES usuarios(id) ON DELETE CASCADE,
    familia_id          UUID REFERENCES familias(id) ON DELETE CASCADE,
    conta_id            UUID NOT NULL REFERENCES contas(id),
    categoria_id        UUID REFERENCES categorias(id),
    natureza            VARCHAR(30) NOT NULL CHECK (natureza IN (
                            'RECEITA', 'DESPESA', 'AJUSTE',
                            'TRANSFERENCIA_SAIDA', 'TRANSFERENCIA_ENTRADA', 'TAXA_TRANSFERENCIA',
                            'PAGAMENTO_CASA', 'REEMBOLSO_SAIDA', 'REEMBOLSO_ENTRADA',
                            'FATURA_PRINCIPAL', 'FATURA_ENCARGOS'
                        )),
    valor_centavos      BIGINT NOT NULL,
    competencia         DATE NOT NULL,
    efetivacao          DATE,
    observacao          VARCHAR(2000),
    motivo              VARCHAR(2000),
    autor_id            UUID NOT NULL REFERENCES usuarios(id),
    vinculo_operacao_id UUID,
    excluido            BOOLEAN NOT NULL DEFAULT FALSE,
    revisao             BIGINT NOT NULL DEFAULT 1 CHECK (revisao > 0),
    criado_em           TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CHECK (
        (escopo_tipo = 'PESSOAL' AND usuario_id IS NOT NULL AND familia_id IS NULL) OR
        (escopo_tipo = 'CASA' AND familia_id IS NOT NULL AND usuario_id IS NULL)
    )
);

CREATE INDEX IF NOT EXISTS idx_lancamentos_conta ON lancamentos(conta_id, competencia DESC);
CREATE INDEX IF NOT EXISTS idx_lancamentos_pessoal ON lancamentos(usuario_id, competencia DESC) WHERE escopo_tipo = 'PESSOAL';
CREATE INDEX IF NOT EXISTS idx_lancamentos_casa ON lancamentos(familia_id, competencia DESC) WHERE escopo_tipo = 'CASA';

CREATE TABLE IF NOT EXISTS comentarios_lancamentos (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    lancamento_id   UUID NOT NULL REFERENCES lancamentos(id) ON DELETE CASCADE,
    autor_id        UUID NOT NULL REFERENCES usuarios(id),
    texto           VARCHAR(2000) NOT NULL,
    instante        TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- ----------------------------------------------------------------------------
-- 4. CARTOES PESSOAIS, COMPRAS, FATURAS, PARCELAS E EVENTOS
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS cartoes (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    usuario_id          UUID NOT NULL REFERENCES usuarios(id) ON DELETE CASCADE,
    nome                VARCHAR(120) NOT NULL,
    limite_centavos     BIGINT NOT NULL CHECK (limite_centavos > 0),
    em_aberto_centavos  BIGINT NOT NULL DEFAULT 0 CHECK (em_aberto_centavos >= 0),
    dia_fechamento      INT NOT NULL CHECK (dia_fechamento BETWEEN 1 AND 31),
    dia_vencimento      INT NOT NULL CHECK (dia_vencimento BETWEEN 1 AND 31),
    revisao             BIGINT NOT NULL DEFAULT 1 CHECK (revisao > 0),
    criado_em           TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS compras_cartao (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    cartao_id           UUID NOT NULL REFERENCES cartoes(id) ON DELETE CASCADE,
    usuario_id          UUID NOT NULL REFERENCES usuarios(id) ON DELETE CASCADE,
    descricao           VARCHAR(120) NOT NULL,
    principal_centavos  BIGINT NOT NULL CHECK (principal_centavos > 0),
    data_compra         DATE NOT NULL,
    qtd_parcelas        INT NOT NULL CHECK (qtd_parcelas BETWEEN 1 AND 120),
    familia_id          UUID REFERENCES familias(id),
    classificacao_casa  VARCHAR(20) CHECK (classificacao_casa IN ('CONTRIBUICAO', 'REEMBOLSAVEL')),
    criada_em           TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS faturas (
    id                      UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    cartao_id               UUID NOT NULL REFERENCES cartoes(id) ON DELETE CASCADE,
    fechamento              DATE NOT NULL,
    vencimento              DATE NOT NULL,
    encargos_centavos       BIGINT NOT NULL DEFAULT 0 CHECK (encargos_centavos >= 0),
    encargos_pagos_centavos BIGINT NOT NULL DEFAULT 0 CHECK (encargos_pagos_centavos >= 0),
    snapshot_json           JSONB,
    snapshot_hash           VARCHAR(128),
    revisao                 BIGINT NOT NULL DEFAULT 1 CHECK (revisao > 0),
    UNIQUE (cartao_id, fechamento)
);

CREATE TABLE IF NOT EXISTS parcelas_fatura (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    fatura_id           UUID NOT NULL REFERENCES faturas(id) ON DELETE CASCADE,
    compra_id           UUID NOT NULL REFERENCES compras_cartao(id) ON DELETE CASCADE,
    numero              INT NOT NULL CHECK (numero > 0),
    descricao           VARCHAR(120) NOT NULL,
    principal_centavos  BIGINT NOT NULL CHECK (principal_centavos > 0),
    pago_centavos       BIGINT NOT NULL DEFAULT 0 CHECK (pago_centavos >= 0),
    estornado_centavos  BIGINT NOT NULL DEFAULT 0 CHECK (estornado_centavos >= 0)
);

CREATE TABLE IF NOT EXISTS eventos_fatura (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    fatura_id           UUID NOT NULL REFERENCES faturas(id) ON DELETE CASCADE,
    parcela_id          UUID REFERENCES parcelas_fatura(id),
    tipo                VARCHAR(20) NOT NULL CHECK (tipo IN ('ENCARGO', 'ESTORNO', 'PAGAMENTO')),
    descricao           VARCHAR(120),
    principal_centavos  BIGINT NOT NULL DEFAULT 0,
    encargos_centavos   BIGINT NOT NULL DEFAULT 0,
    data_evento         DATE NOT NULL,
    alocacoes_json      JSONB,
    criado_em           TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- ----------------------------------------------------------------------------
-- 5. CAIXA DOMESTICO: RECORRENCIAS, COMPROMISSOS, PAGAMENTOS E REEMBOLSOS
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS recorrencias (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    familia_id      UUID NOT NULL REFERENCES familias(id) ON DELETE CASCADE,
    nome            VARCHAR(120) NOT NULL,
    dia_ancora      INT NOT NULL CHECK (dia_ancora BETWEEN 1 AND 31),
    cancelada       BOOLEAN NOT NULL DEFAULT FALSE,
    revisao         BIGINT NOT NULL DEFAULT 1 CHECK (revisao > 0),
    criada_em       TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS compromissos (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    familia_id          UUID NOT NULL REFERENCES familias(id) ON DELETE CASCADE,
    recorrencia_id      UUID REFERENCES recorrencias(id) ON DELETE SET NULL,
    ordem_recorrencia   INT,
    nome                VARCHAR(120) NOT NULL,
    valor_centavos      BIGINT NOT NULL CHECK (valor_centavos > 0),
    pago_centavos       BIGINT NOT NULL DEFAULT 0 CHECK (pago_centavos >= 0),
    vencimento_original DATE NOT NULL,
    vencimento          DATE NOT NULL,
    atribuido_id        UUID REFERENCES usuarios(id),
    motivo_cancelamento VARCHAR(2000),
    revisao             BIGINT NOT NULL DEFAULT 1 CHECK (revisao > 0),
    criado_em           TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS pagamentos_casa (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    familia_id          UUID NOT NULL REFERENCES familias(id) ON DELETE CASCADE,
    compromisso_id      UUID NOT NULL REFERENCES compromissos(id),
    autor_id            UUID NOT NULL REFERENCES usuarios(id),
    classificacao       VARCHAR(20) NOT NULL CHECK (classificacao IN ('CONTRIBUICAO', 'REEMBOLSAVEL', 'CAIXA')),
    valor_centavos      BIGINT NOT NULL CHECK (valor_centavos > 0),
    data_pagamento      DATE NOT NULL,
    reembolso_id        UUID,
    criado_em           TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS reembolsos (
    id                          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    familia_id                  UUID NOT NULL REFERENCES familias(id) ON DELETE CASCADE,
    beneficiario_id             UUID NOT NULL REFERENCES usuarios(id),
    pagamento_casa_id           UUID NOT NULL REFERENCES pagamentos_casa(id),
    conta_destino_pessoal_id    UUID REFERENCES contas(id),
    principal_centavos          BIGINT NOT NULL CHECK (principal_centavos > 0),
    quitado_centavos            BIGINT NOT NULL DEFAULT 0 CHECK (quitado_centavos >= 0),
    revisao                     BIGINT NOT NULL DEFAULT 1 CHECK (revisao > 0),
    criado_em                   TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS devolucoes_reembolso (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    reembolso_id    UUID NOT NULL REFERENCES reembolsos(id) ON DELETE CASCADE,
    conta_casa_id   UUID NOT NULL REFERENCES contas(id),
    valor_centavos  BIGINT NOT NULL CHECK (valor_centavos > 0),
    data_devolucao  DATE NOT NULL,
    criado_em       TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- ----------------------------------------------------------------------------
-- 6. PLANEJAMENTO: METAS, APORTES E ORCAMENTOS (PESSOAL E CASA)
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS metas (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    escopo_tipo         VARCHAR(10) NOT NULL CHECK (escopo_tipo IN ('PESSOAL', 'CASA')),
    usuario_id          UUID REFERENCES usuarios(id) ON DELETE CASCADE,
    familia_id          UUID REFERENCES familias(id) ON DELETE CASCADE,
    nome                VARCHAR(120) NOT NULL,
    alvo_centavos       BIGINT NOT NULL CHECK (alvo_centavos > 0),
    guardado_centavos   BIGINT NOT NULL DEFAULT 0 CHECK (guardado_centavos >= 0),
    data_alvo           DATE,
    modalidade          VARCHAR(20) NOT NULL CHECK (modalidade IN ('RESERVA_LOGICA', 'TRANSFERENCIA')),
    revisao             BIGINT NOT NULL DEFAULT 1 CHECK (revisao > 0),
    criada_em           TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CHECK (
        (escopo_tipo = 'PESSOAL' AND usuario_id IS NOT NULL AND familia_id IS NULL) OR
        (escopo_tipo = 'CASA' AND familia_id IS NOT NULL AND usuario_id IS NULL)
    )
);

CREATE TABLE IF NOT EXISTS aportes_metas (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    meta_id             UUID NOT NULL REFERENCES metas(id) ON DELETE CASCADE,
    valor_centavos      BIGINT NOT NULL CHECK (valor_centavos > 0),
    data_aporte         DATE NOT NULL,
    transferencia_id    UUID,
    criado_em           TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS orcamentos (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    escopo_tipo         VARCHAR(10) NOT NULL CHECK (escopo_tipo IN ('PESSOAL', 'CASA')),
    usuario_id          UUID REFERENCES usuarios(id) ON DELETE CASCADE,
    familia_id          UUID REFERENCES familias(id) ON DELETE CASCADE,
    categoria_id        UUID NOT NULL REFERENCES categorias(id) ON DELETE CASCADE,
    mes                 DATE NOT NULL,
    limite_centavos     BIGINT NOT NULL CHECK (limite_centavos > 0),
    alerta_percentual   INT NOT NULL CHECK (alerta_percentual BETWEEN 1 AND 100),
    revisao             BIGINT NOT NULL DEFAULT 1 CHECK (revisao > 0),
    CHECK (
        (escopo_tipo = 'PESSOAL' AND usuario_id IS NOT NULL AND familia_id IS NULL) OR
        (escopo_tipo = 'CASA' AND familia_id IS NOT NULL AND usuario_id IS NULL)
    )
);

CREATE UNIQUE INDEX IF NOT EXISTS uq_orcamento_pessoal
    ON orcamentos(usuario_id, categoria_id, mes)
    WHERE escopo_tipo = 'PESSOAL';

CREATE UNIQUE INDEX IF NOT EXISTS uq_orcamento_casa
    ON orcamentos(familia_id, categoria_id, mes)
    WHERE escopo_tipo = 'CASA';

-- ----------------------------------------------------------------------------
-- 7. AUDITORIA E IDEMPOTENCIA OPCIONAL
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS auditoria (
    id              BIGSERIAL PRIMARY KEY,
    escopo          VARCHAR(100) NOT NULL,
    usuario_id      UUID NOT NULL,
    chave_comando   UUID,
    acao            VARCHAR(100) NOT NULL,
    detalhes_json   JSONB NOT NULL DEFAULT '{}'::jsonb,
    ocorrido_em     TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_auditoria_escopo ON auditoria(escopo, id DESC);

CREATE TABLE IF NOT EXISTS idempotencia_comandos (
    usuario_id          UUID NOT NULL,
    chave_comando       UUID NOT NULL,
    impressao_digital   VARCHAR(128) NOT NULL,
    resposta_json       JSONB NOT NULL,
    criado_em           TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    PRIMARY KEY (usuario_id, chave_comando)
);
