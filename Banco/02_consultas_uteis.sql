-- ============================================================================
-- LUMINOUS WALLET - Dados de Exemplo (Opcional para testes locais)
-- ============================================================================
-- Os usuarios reais devem ser criados via POST /api/auth/cadastros para gerar
-- o hash de senha compativel com o PasswordHasher do .NET.
-- Este script apenas demonstra consultas uteis de conferencia do banco.

-- Conferir tabelas criadas:
SELECT tablename
FROM pg_tables
WHERE schemaname = 'public'
ORDER BY tablename;
