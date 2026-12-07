# Banco de Dados — Luminous Wallet

- `01_schema.sql` contém o schema inicial PostgreSQL com tabelas, chaves estrangeiras, restrições e índices.
- `02_consultas_uteis.sql` reúne consultas para conferir dados e relacionamentos.

O projeto .NET local incorpora e aplica `01_schema.sql` na inicialização, registrando a versão em `historico_migracoes`. O banco padrão desta versão é `luminous_simples`. O [guia de execução](../LEIA-ME.md) descreve a configuração local.

O schema agrupa usuários, dispositivos e sessões, famílias e permissões, contas, categorias e lançamentos, cartões e faturas, compromissos e reembolsos, metas e orçamentos, auditoria e idempotência. Os valores monetários são armazenados em centavos inteiros.
