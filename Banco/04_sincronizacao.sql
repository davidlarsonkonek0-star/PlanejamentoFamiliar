CREATE TABLE mudancas_lancamentos_pessoais (
    cursor BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    usuario_id UUID NOT NULL REFERENCES usuarios(id) ON DELETE CASCADE,
    lancamento_id UUID NOT NULL,
    dados JSONB NOT NULL
);
CREATE INDEX idx_mudancas_pessoais_usuario_cursor ON mudancas_lancamentos_pessoais(usuario_id, cursor);

CREATE FUNCTION registrar_mudanca_lancamento_pessoal() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    PERFORM pg_advisory_xact_lock(hashtextextended(NEW.usuario_id::text, 1087));
    INSERT INTO mudancas_lancamentos_pessoais(usuario_id, lancamento_id, dados)
    VALUES (NEW.usuario_id, NEW.id, jsonb_build_object(
        'id', NEW.id, 'contaId', NEW.conta_id, 'natureza', NEW.natureza,
        'valorCentavos', NEW.valor_centavos::text, 'competencia', NEW.competencia,
        'efetivacao', NEW.efetivacao, 'categoriaId', NEW.categoria_id,
        'observacao', NEW.observacao, 'motivo', NEW.motivo, 'autorId', NEW.autor_id,
        'vinculoOperacaoId', NEW.vinculo_operacao_id, 'excluido', NEW.excluido, 'revision', NEW.revisao));
    RETURN NEW;
END;
$$;

CREATE TRIGGER publicar_mudanca_lancamento_pessoal
AFTER INSERT OR UPDATE ON lancamentos
FOR EACH ROW WHEN (NEW.escopo_tipo = 'PESSOAL')
EXECUTE FUNCTION registrar_mudanca_lancamento_pessoal();

-- Inclui os lançamentos que já existiam antes da instalação da migração.
INSERT INTO mudancas_lancamentos_pessoais(usuario_id, lancamento_id, dados)
SELECT usuario_id, id, jsonb_build_object(
    'id', id, 'contaId', conta_id, 'natureza', natureza,
    'valorCentavos', valor_centavos::text, 'competencia', competencia,
    'efetivacao', efetivacao, 'categoriaId', categoria_id,
    'observacao', observacao, 'motivo', motivo, 'autorId', autor_id,
    'vinculoOperacaoId', vinculo_operacao_id, 'excluido', excluido, 'revision', revisao)
FROM lancamentos WHERE escopo_tipo = 'PESSOAL' ORDER BY criado_em, id;
