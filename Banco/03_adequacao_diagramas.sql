ALTER TABLE cartoes ADD COLUMN IF NOT EXISTS arquivado BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE comentarios_lancamentos ADD COLUMN IF NOT EXISTS editado_em TIMESTAMPTZ;

ALTER TABLE solicitacoes_entrada DROP CONSTRAINT solicitacoes_entrada_estado_check;
ALTER TABLE solicitacoes_entrada ADD CONSTRAINT solicitacoes_entrada_estado_check
    CHECK (estado IN ('PENDENTE', 'APROVADA', 'RECUSADA', 'CANCELADA'));

-- Preserva compras antigas com mais de 48 parcelas. A restrição vale para novas gravações.
ALTER TABLE compras_cartao ADD CONSTRAINT compras_cartao_limite_diagrama
    CHECK (qtd_parcelas BETWEEN 1 AND 48) NOT VALID;
ALTER TABLE aportes_metas ADD COLUMN IF NOT EXISTS estornado_em TIMESTAMPTZ;
