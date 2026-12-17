# Figurr: AAB e Google Play pelo GitHub

O workflow **Android** segue a metodologia do Rapid Gym: testes e bundle sem
assinatura separados da assinatura, chave de upload guardada em Secrets, e
acesso temporário ao Google por Workload Identity Federation (OIDC), sem chave
JSON de conta de serviço. O app é `com.danifaust.figurr`.

## Primeiro AAB assinado

1. Abra [Secrets do Figurr](https://github.com/danifaust/figurr/settings/secrets/actions).
   Cadastre os mesmos valores da chave de upload do Rapid Gym, recuperados do
   seu cofre. Os Secrets existentes no outro repositório não podem ser lidos ou
   copiados pela API do GitHub.

   | Secret | Conteúdo |
   |---|---|
   | `PLAY_UPLOAD_KEYSTORE_B64` | Arquivo PKCS#12 de upload codificado em Base64 |
   | `PLAY_UPLOAD_KEYSTORE_PASSWORD` | Senha desse PKCS#12, não a senha-mestra do cofre |

   O alias padrão é `cadimia-upload`, como no Rapid Gym. Se sua chave usa outro
   alias, cadastre `PLAY_UPLOAD_KEY_ALIAS` em **Variables**. A reutilização da
   chave foi escolhida pelo titular; o cofre e a chave não entram no Git ou nos
   artefatos distribuídos.
2. Em [Actions → Android](https://github.com/danifaust/figurr/actions/workflows/android.yml),
   escolha **Run workflow**, branch `main`, e marque somente
   **Generate a signed AAB for manual Play Console upload** (`sign_bundle`).
3. Após o sucesso, baixe **figurr-assinado** em Artifacts. Dentro do ZIP está
   `figurr-signed.aab`, o arquivo para enviar à Play Console. Não envie o ZIP ou
   o artefato **figurr-sem-assinatura**.
4. Crie o Figurr na Play Console e envie o AAB à faixa **Teste interno**.
   Configure Play App Signing, com a chave de assinatura do app gerenciada pelo
   Google. A chave compartilhada é a chave de upload. Complete as declarações,
   política de privacidade, contato e recursos gráficos antes da publicação.

Para esse primeiro AAB manual, não são necessárias as variáveis Google abaixo.
Um push na `main` também guarda o bundle **sem assinatura** para inspeção. Todos
os artefatos expiram em sete dias. O primeiro bundle foi `1.0.0`, código `18`.
Cada novo envio precisa de um código ainda não usado na Play.

## Publicação automática posterior no teste interno

A configuração foi validada em **15/12/2026**. O projeto, as APIs, o pool e o
provedor OIDC do Rapid Gym são compartilhados. Cada app usa sua própria conta
de serviço e um vínculo limitado ao ID do seu repositório; não há chave JSON.

| Recurso | Configuração atual |
|---|---|
| Projeto Google Cloud | `rapidgym` — número `370499428887` |
| Pool compartilhado | `rapid-gym-ci` |
| Provedor compartilhado | `github` |
| Emissor | `https://token.actions.githubusercontent.com` |
| Conta de serviço do Figurr | `figurr-play@rapidgym.iam.gserviceaccount.com` |

### Restrições do provedor compartilhado

O mapeamento continua `google.subject = assertion.sub` e
`attribute.repository_id = assertion.repository_id`. A condição aceita apenas
os dois workflows exatos, na `main`, por execução manual:

```text
assertion.repository_owner_id=='52764616' &&
assertion.event_name=='workflow_dispatch' &&
((assertion.repository_id=='1480058365' &&
  assertion.workflow_ref=='danifaust/rapid-gym/.github/workflows/android.yml@refs/heads/main') ||
 (assertion.repository_id=='1496801215' &&
  assertion.workflow_ref=='danifaust/figurr/.github/workflows/android.yml@refs/heads/main'))
```

Ao manter essa condição, preserve o par repositório/workflow de cada app.
Outros proprietários, repositórios, branches e eventos não são aceitos.

### Isolamento das contas de serviço

Na conta `figurr-play`, o papel **Workload Identity User** é concedido somente a:

```text
principalSet://iam.googleapis.com/projects/370499428887/locations/global/workloadIdentityPools/rapid-gym-ci/attribute.repository_id/1496801215
```

A conta `rapid-gym-play` mantém seu vínculo separado ao repositório
`1480058365`. Compartilhar o provedor não permite que o workflow de um app
assuma a identidade do outro. A conta do Figurr foi criada sem papéis de
projeto e sem criar chaves de conta de serviço.

Na Play Console, `figurr-play` está ativo com acesso apenas a
`com.danifaust.figurr`: **Ver informações do app (somente leitura)** e
**Liberar apps para as faixas de teste**, com o acesso de qualidade somente
leitura herdado. Não há acesso administrativo, financeiro, de produção ou a
outros apps. A permissão do Google abrange as faixas de teste do app; o script
do workflow limita a publicação à faixa **interna**.

### Variáveis e uso do workflow

Estas [Variables do Figurr](https://github.com/danifaust/figurr/settings/variables/actions)
já estão cadastradas:

| Variável | Valor |
|---|---|
| `PLAY_SERVICE_ACCOUNT` | `figurr-play@rapidgym.iam.gserviceaccount.com` |
| `PLAY_WORKLOAD_IDENTITY_PROVIDER` | `projects/370499428887/locations/global/workloadIdentityPools/rapid-gym-ci/providers/github` |
| `PLAY_UPLOAD_KEY_ALIAS` | Opcional; padrão `cadimia-upload` |

Os dois Secrets de upload descritos acima também estão configurados. Não é
necessário criar outra chave de upload ou uma chave JSON de conta de serviço.

1. Para conferir o acesso, execute na `main` somente **Only verify the upload
   key and Google Play access** (`verify_play`). Ele assina um JAR descartável
   e consulta a faixa interna; não envia AAB. Essa opção tem prioridade quando
   combinada com as demais.
2. Para um novo envio, aumente `versionCode` acima do maior código já aceito na
   Play Console. O Figurr 1.0.3 usou o código **21**. O Figurr 1.0.4 usa o
   código **22**.
3. Após os testes, execute na `main` **Publish to Google Play internal testing**
   (`publish_internal`). O CI compila, testa, assina e envia à faixa interna.
   Notas pt-BR opcionais podem ser fornecidas no formulário; por padrão são
   usados os textos versionados nos três idiomas. Pushes comuns continuam
   executando validação sem publicar.

A [verificação de acesso aprovada](https://github.com/danifaust/figurr/actions/runs/49549196438)
confirmou assinatura e autenticação OIDC, além da leitura do código 18 na faixa
interna. Nenhum AAB ou nova versão foi enviado nessa verificação.

Se o envio parar durante o commit, confira a faixa na Play Console antes de
repetir. Na versão 1.0.1, a API rejeitou o parâmetro que preserva as mudanças
pendentes de revisão. Nesse caso, use o AAB assinado pelo CI e publique pela
tela **Teste interno**. Use o botão de publicação da própria versão para manter
as demais mudanças na fila da Play Console.

## Validações e isolamento

PRs/pushes executam testes Python, Node, JUnit, lint, testes Android 16 e builds
dos APKs e do AAB sem assinatura. O Bundletool oficial tem versão/SHA-256 fixos
e valida pacote, API 36+, release não depurável, idiomas offline e alinhamento
nativo de 16 KB. Dependências e binários de ferramentas ficam em cache, fora
do Git. As Actions são fixadas por commit.

O Gradle usa o [cache público de Maven Central mantido pelo Google](https://cloud.google.com/docs/buildpacks/java#google-hosted_maven_central_mirror)
antes de consultar Central diretamente, além do cache do setup-gradle. Isso
reduz os downloads diretos em runners com saída compartilhada; não troca
versões de dependências nem desabilita HTTPS.

A assinatura só roda por execução manual na `main`. O arquivo temporário da
chave é privado, removido ao sair e nunca incluído no artefato. Somente o job
manual tem permissão de pedir token OIDC; só solicita o token Google quando
for verificar acesso ou publicar. Secrets não são disponibilizados aos testes
de PR. Assinatura sozinha funciona antes de configurar a federação.

Referências: [CI do Rapid Gym](https://github.com/danifaust/rapid-gym/blob/main/.github/workflows/android.yml),
[Secrets do GitHub](https://docs.github.com/actions/security-for-github-actions/security-guides/using-secrets-in-github-actions),
[federação do Google Cloud](https://cloud.google.com/iam/docs/workload-identity-federation-with-deployment-pipelines),
[API do Google Play](https://developers.google.com/android-publisher/getting_started).
