# Conta Luminous no Android e no painel web

Na homologação Android, o primeiro acesso oferece **Criar conta Luminous**, **Já tenho conta Luminous** e **Usar só neste aparelho**. O formulário reúne o perfil do aparelho e o acesso online. Quem já usa a carteira pode abrir **Perfil → Vincular conta Luminous** para aproveitar a conta criada no painel ou criar uma conta online para o perfil atual.

O e-mail e a senha da conta Luminous são os mesmos no app e no painel web. O PIN numérico e a digital são atalhos para desbloquear o perfil naquele aparelho. O desbloqueio pela senha da conta consulta a API. O PIN continua disponível sem internet. O app guarda o vínculo por ID da identidade e a sessão HTTPS no cofre do Android Keystore. A senha da conta fica apenas na memória durante a autenticação. Família usa a sessão do perfil vinculado.

Em um perfil vinculado, **Editar perfil pessoal** consulta nome, apelido e foto em `GET /api/v1/me/perfil`. Ao salvar, o app envia a revisão consultada em `PUT /api/v1/me/perfil`. Se houver conflito, a tela pede uma nova consulta. A opção **Consultar perfil do painel** recarrega os dados da API. Perfis usados só no aparelho continuam editáveis offline. O vínculo preserva o `proprietario_id` e os dados do Room.

**Esqueci meu PIN** redefine o PIN do perfil existente mediante a senha da conta já vinculada. **Esqueci minha senha** informa que a recuperação da senha online ainda não está disponível. Ao expirar a sessão de Família, o app mostra o e-mail vinculado e retoma a busca, o formulário de código ou a família selecionada após a reconexão. Operações pendentes exigem reenvio explícito e usam o mesmo identificador de idempotência.

Em homologação, o emulador Android confirmou o cadastro, o acesso à Família na sessão do perfil, o desbloqueio pela senha e a rejeição de outra identidade no mesmo perfil. Uma sessão HTTPS independente autenticou as mesmas credenciais e retornou o mesmo UUID em `GET /api/v1/me`.

## Para o chat do painel web

> Trabalhe somente no Luminous Dashboard. O Android já cria a conta Luminous na mesma API usada pelo painel. Revise o formulário em `src/main/resources/web/app.js` para deixar claro que quem criou conta no app pode usar **Entrar na conta** com o mesmo e-mail e senha. Preserve o cadastro para quem ainda não tem conta. Confira se o painel e o APK de homologação apontam para a mesma instância e base PostgreSQL. Valide uma conta criada no Android no painel e uma criada no painel no Android, conferindo o mesmo `identidade.id` e os mesmos vínculos familiares. A sessão do navegador deve continuar usando o cookie e CSRF existentes.

## Para o chat da API

> Trabalhe somente no BackendApi. O login único já usa o contrato publicado de `GET /api/v1/auth/csrf`, `POST /api/v1/auth/cadastros`, `POST /api/v1/auth/sessoes` e `GET /api/v1/me`. O Android vincula pelo UUID `identidade.id`. Valide em homologação que o mesmo cadastro pode abrir sessões independentes no Android e no painel com o mesmo UUID, que a revogação de uma sessão preserva a outra e que as permissões familiares dependem do vínculo ativo. O fluxo atual funciona com esses endpoints.
>
> O Android já usa o contrato publicado de `GET/PUT /api/v1/me/perfil`, com nome, apelido, foto opcional e `expectedRevision`. Falta combinar e publicar o fluxo de recuperação de senha da conta. Ele deve verificar a posse do e-mail por canal autorizado, limitar tentativas e consumo, usar uma credencial temporária de uso único e definir a revogação das sessões após a redefinição. O PIN e a digital permanecem no Android.
