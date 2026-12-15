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
os artefatos expiram em sete dias. A versão atual é `1.0.0`, código `18`;
aumente `versionCode` antes de reenviar um código já aceito pela Play.

## Publicação automática posterior no teste interno

Após o primeiro envio manual, configure uma conta de serviço exclusiva para o
Figurr, no projeto Google Cloud que você administra. Não precisa criar chave
JSON nem ampliar as permissões da conta usada pelo Rapid Gym.

1. Ative Google Play Android Developer API, IAM, IAM Credentials e Security
   Token Service nesse projeto.
2. Em **IAM → Service Accounts**, crie `figurr-play`, sem chave de acesso.
3. Na Play Console, em **Usuários e permissões**, adicione o e-mail dessa conta
   e dê acesso apenas ao Figurr, para visualizar o app e publicar em faixas de
   teste. Não conceda publicação em produção ou administração da conta.
4. Em **IAM → Workload Identity Federation**, crie o pool `figurr-ci`, provedor
   `github`, tipo OIDC, issuer `https://token.actions.githubusercontent.com`.
   Use este mapeamento:

   | Atributo Google | Atributo do token |
   |---|---|
   | `google.subject` | `assertion.sub` |
   | `attribute.repository_id` | `assertion.repository_id` |

   Condição do provedor:

   ```text
   assertion.repository_owner_id=='52764616' && assertion.repository_id=='1496801215' && assertion.workflow_ref=='danifaust/figurr/.github/workflows/android.yml@refs/heads/main' && assertion.event_name=='workflow_dispatch'
   ```

5. Na conta `figurr-play`, conceda **Workload Identity User** ao principal
   abaixo, substituindo `PROJECT_NUMBER` pelo número do projeto:

   ```text
   principalSet://iam.googleapis.com/projects/PROJECT_NUMBER/locations/global/workloadIdentityPools/figurr-ci/attribute.repository_id/1496801215
   ```

6. Em [Variables do Figurr](https://github.com/danifaust/figurr/settings/variables/actions),
   configure:

   | Variável | Valor |
   |---|---|
   | `PLAY_SERVICE_ACCOUNT` | `figurr-play@PROJECT_ID.iam.gserviceaccount.com` |
   | `PLAY_WORKLOAD_IDENTITY_PROVIDER` | `projects/PROJECT_NUMBER/locations/global/workloadIdentityPools/figurr-ci/providers/github` |
   | `PLAY_UPLOAD_KEY_ALIAS` | Opcional; padrão `cadimia-upload` |

7. Execute o workflow na `main` com somente **Only verify the upload key and
   Google Play access** (`verify_play`). Ele assina um JAR descartável e faz
   uma consulta de leitura ao teste interno; não envia AAB. Essa opção tem
   prioridade quando combinada com as demais.
8. Para os próximos envios, aumente o código, aguarde os testes e execute com
   **Publish to Google Play internal testing** (`publish_internal`). Notas
   pt-BR opcionais podem ser fornecidas no formulário; por padrão são usados
   os textos versionados nos três idiomas.

Se o envio parar durante o commit, confira a faixa na Play Console antes de
repetir. O script não tenta novamente um commit de resultado incerto. Não há
opção de publicação em produção neste workflow.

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
