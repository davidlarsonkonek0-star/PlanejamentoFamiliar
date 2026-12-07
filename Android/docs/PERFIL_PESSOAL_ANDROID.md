# Perfil pessoal e acesso no Android

O cadastro pessoal pede nome e PIN local. Apelido e foto são opcionais. O primeiro uso funciona offline. Um PIN novo tem de 4 a 128 dígitos, inclusive zeros à esquerda. O verificador é vinculado ao Android Keystore e o bloqueio por tentativas é progressivo por perfil.

Na homologação, o mesmo formulário permite criar ou usar uma conta Luminous já existente. O e-mail e a senha dessa conta servem para entrar no Android e no painel web. Quem usa um perfil offline pode vinculá-lo em **Perfil → Vincular conta Luminous**. [Conta Luminous no Android e no painel web](CONTA_LUMINOUS_ANDROID_WEB.md)

## Atualização de instalações anteriores

Perfis já protegidos continuam aceitando a credencial existente, inclusive senhas alfanuméricas antigas. Em **Perfil → Editar perfil pessoal**, a pessoa confirma a credencial atual e pode definir um PIN numérico. O mesmo `proprietario_id` continua identificando as contas, os lançamentos, os orçamentos e os backups daquele perfil. Outros perfis existentes aparecem no seletor quando já têm credencial. Um perfil adicional criado no novo fluxo recebe um identificador próprio.

Em uma instalação nova, abra **Mais → Restaurar backup** a partir de um perfil desbloqueado. Ao abrir um `.lwb` criptografado com a identificação de um perfil adicional que ainda não está cadastrado, informe um nome e confirme um novo PIN. A restauração mantém o identificador original dos registros. Abra o perfil recuperado pelo seletor. Se o perfil original já existir no aparelho, abra-o para restaurar o arquivo. O vínculo remoto e as credenciais devem ser configurados pelo fluxo normal de conta.

O seletor de fotos do Android concede acesso à imagem escolhida. O app prepara uma cópia privada reduzida e permite trocar ou remover a foto no perfil. [Android Photo Picker](https://developer.android.com/training/data-storage/shared/photo-picker)

## Digital

Em **Perfil → Ativar digital**, confirme a credencial local e conclua a autenticação do Android. Ao voltar para o app bloqueado, a digital aparece primeiro se estiver ativa e disponível. Sem digital, ou após tocar em **Usar PIN**, o campo recebe foco e abre o teclado numérico. Perfis com senha alfanumérica antiga continuam usando o teclado de texto. O Android Keystore autoriza a operação criptográfica vinculada ao perfil, com invalidação da chave após mudanças no cadastro biométrico. Em um aparelho com múltiplos perfis locais, cada pessoa desbloqueia com a própria credencial. [Biometria AndroidX](https://developer.android.com/jetpack/androidx/releases/biometric) · [Android Keystore](https://developer.android.com/reference/android/security/keystore/KeyGenParameterSpec.Builder)

## Rastreabilidade e acesso à Casa

O cadastro pessoal offline é o primeiro incremento aprovado para `SEG-01`, `FIN-F-01` e `AND-001`. A identidade remota passa a ser exigida quando a pessoa conecta a conta para usar a Casa. A troca protegida por credencial individual preserva a intenção de `F-06` e `AND-002`.

O incremento familiar 0.5 adiciona na homologação o pedido iniciado pelo integrante, a decisão auditada pelo administrador e o registro de pagamento doméstico à vista. O acesso à Casa depende do vínculo remoto e do papel autorizado pelo servidor. [Guia de entrada na família e despesas da Casa](FAMILIA_E_DESPESAS_DA_CASA.md)

## Verificação

- Em 12/11/2026, o emulador Android 15 confirmou a troca do PIN, o campo numérico, o desbloqueio com um PIN de seis dígitos começando por zero e a preservação da conta e do proprietário. Os 60 testes unitários passaram em cada variante de depuração.
- 60 testes unitários e 43 testes instrumentados aprovados. A suíte instrumentada usou o celular Android 15 por USB, com dados de teste. Um cenário de formulário perdeu o foco na primeira rodada e passou na repetição completa.
- O emulador Android 15 confirmou seleção e gravação de foto pelo seletor do Android, ativação de digital simulada com confirmação da senha e desbloqueio após enviar o aplicativo ao segundo plano.
- Foram compiladas as variantes `localDebug`, `remotoDebug` e `localRelease`. A versão `0.4-piloto`, código 5, foi instalada no celular por USB.
