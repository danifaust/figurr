# Idiomas do Figurr

O mesmo APK oferece **português, inglês e espanhol**. Por padrão usa o idioma do Android: variantes como en-US/en-GB usam inglês e es-ES/es-MX usam espanhol; idiomas não suportados usam português. Em **Sobre → Idioma do aplicativo**, é possível escolher um dos três ou voltar a **Usar idioma do sistema**. A preferência fica no armazenamento privado e é recuperada na próxima abertura. A seleção não muda o idioma do telefone ou do WhatsApp.

Foram localizados navegação, biblioteca, importação, editor, gravação, confirmações, erros, progresso e guia/gerador de prompts de IA. Valores de tamanho, duração e relógios de prévia usam o formato numérico do idioma escolhido. Os campos numéricos mantêm a representação interna exigida pelo HTML para não alterar corte ou duração.

Nomes, autores, descrições, arquivos e mídia existentes não são traduzidos. Ao mudar o idioma, os campos padrão do prompt só são adaptados enquanto não foram personalizados. Prompts novos pedem texto na arte em português, inglês ou espanhol conforme o idioma do app; o tema e o estilo digitados permanecem como estão. O formato `figurinhas-audio`, os nomes de campos JSON e os caminhos `assets/figurinhaNN.*` permanecem estáveis nos três idiomas.

Seletores do Android, controles multimídia fornecidos pelo WebView, licenças originais de terceiros e telas do WhatsApp têm seus próprios textos e regras de idioma. Não recebem uma tradução por substituição de elementos do Figurr. O manual da marca em `design/` continua em português.

## Organização

- `app/src/main/assets/i18n-data.json`: catálogo revisável de mensagens. As chaves são o texto de origem em português; `en` e `es` contêm traduções correspondentes.
- `tools/build-locales.mjs`: gera `i18n-data.js` a partir do JSON, sem dependências externas. Execute-o após editar o catálogo. Os testes verificam se a versão gerada coincide com o JSON.
- `i18n.js`: resolução de idioma, formatação de parâmetros e tradução de chamadas explícitas. Não percorre nem reescreve o DOM ou os dados do usuário.
- `UiText.java`: usa o mesmo JSON para mensagens e padrões nativos. Mantém a tradução fora dos identificadores de formato e das entradas de usuário.
- `/locale.js`: resposta local do WebView que informa idioma e preferência antes de carregar a interface. Não é uma solicitação a um servidor externo. Nenhuma permissão de internet ou dependência de runtime foi adicionada.

Para novas mensagens, adicione a mesma chave nos dois idiomas, use `tr(...)` nas telas (ou o helper `t(...)` local dos módulos) ou `UiText.t(...)` no Java e regenere o JavaScript. Preserve os parâmetros `{count}` e não traduza IDs, nomes de campos, MIME types, URLs ou caminhos de arquivo. Mensagens desconhecidas permanecem no texto de origem.

Os testes Node verificam variantes regionais, alternativa em português, integridade do catálogo, espaços de composição, parâmetros e pacotes/prompts nos dois idiomas. O teste instrumentado de idioma exercita o seletor real, ponte JavaScript, preferência privada, reabertura do WebView e erro nativo, restaurando a preferência anterior ao terminar. Resultados executados e limitações ficam em `VALIDATION.md`.
