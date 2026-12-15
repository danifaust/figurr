# Figurr 1.0.0 — guia da Play Console

Preparado em 14/12/2026. Este documento orienta o preenchimento; não representa envio para análise ou aprovação pela Google Play.

## Textos prontos

[Abra as descrições completas nos três idiomas](play-console/DESCRICOES.md). Há também arquivos `.txt` separados por campo em [pt-BR](play-console/pt-BR/), [en-US](play-console/en-US/) e [es-ES](play-console/es-ES/), além do [JSON consolidado](play-console/listing.json).

Nome: **Figurr**. Idioma principal sugerido: **Português (Brasil)**. Acrescente **English (United States)** e **Spanish (Spain)** à ficha principal. O APK já suporta os três idiomas; traduzir a ficha da loja é uma configuração separada. Os textos respeitam os limites de 30 caracteres no nome, 80 na descrição curta e 4.000 na completa. [Referência oficial](https://support.google.com/googleplay/android-developer/answer/9859152?hl=en).

## Cadastro e ficha

| Campo | Preenchimento proposto |
|---|---|
| Nome | Figurr |
| Tipo | Aplicativo |
| Preço | Gratuito |
| Anúncios | Não contém anúncios |
| Categoria | Arte e design, se disponível e adequada à ficha final |
| Identificador atual | `br.com.figurinhas.audio` |
| Versão pública | `1.0.0` |
| Código interno | `18`, acima dos builds privados anteriores |
| Website | `https://github.com/danifaust/figurr` |
| E-mail de suporte | Definir o endereço público de atendimento antes de publicar; não usar o e-mail noreply do Git |

O identificador é o que está no código. Não criar o app no Console com outro pacote sem antes alinhar o projeto: o nome de pacote publicado é permanente. A confirmação dos termos, assinatura e declarações deve ser feita pelo titular da conta. [Cadastro e App Bundles](https://support.google.com/googleplay/android-developer/answer/9859152?hl=en).

## Imagens

- Ícone: [`figurr-play-icon-512.png`](../design/assets/figurr-play-icon-512.png), 512×512, PNG RGBA.
- Banner: [`figurr-play-feature-1024x500.png`](../design/assets/figurr-play-feature-1024x500.png), 1024×500, PNG RGB. A arte atual contém texto em português; localizar para as demais fichas se necessário.
- Capturas: preparar pelo menos duas capturas reais do app, com mídia sintética ou própria autorizada. Mostrar biblioteca, corte/enquadramento, áudio/gravação e importação. A prancha de marca não substitui capturas reais.
- Evitar logos de terceiros, mensagens particulares, afirmações de ranking e selos promocionais de preço nas artes.

[Formatos e regras oficiais de recursos gráficos](https://support.google.com/googleplay/android-developer/answer/9866151?hl=en).

## Acesso para análise

O Figurr não tem conta, login, assinatura, convite ou pareamento. Indicar que não há acesso especial ao editor. Para a dependência externa de WhatsApp, anexar/fornecer as [instruções em inglês para a equipe de análise](play-console/reviewer-instructions.en.txt) no campo que o Console disponibilizar. Não inventar credenciais: adicionar um pacote depende da instalação do WhatsApp e da conta de teste do próprio avaliador.

A avaliação do editor, importação e exportação pode ocorrer sem WhatsApp. O microfone é opcional e exige autorização somente ao iniciar a gravação. [Acesso e declarações de conteúdo](https://support.google.com/googleplay/android-developer/answer/9859455?hl=en).

## Segurança dos dados

Com base no código atual: fotos, vídeos e áudio são processados localmente, sem servidores, telemetria, SDK de anúncios ou permissão INTERNET. Isso sustenta **não coletar dados fora do aparelho**. Exportações e entrega ao WhatsApp são ações explícitas esperadas pelo usuário; considerar a exceção de compartilhamento iniciado pelo usuário ao preencher o formulário. A ausência de INTERNET, sozinha, não basta para avaliar compartilhamento entre apps.

Não declarar microfone como coleta remota apenas pela permissão, nem alegar criptografia de trânsito feita pelo Figurr. Não há conta no app; perguntas sobre criação/exclusão de contas não se aplicam a esse fluxo. Rever as respostas se entrar algum SDK, nuvem, IA integrada ou transmissão automática. [Definições oficiais de coleta local e compartilhamento](https://support.google.com/googleplay/android-developer/answer/10787469?hl=en).

## Política de privacidade

Antes da publicação, disponibilizar uma política em URL pública ativa, sem PDF, e também dentro do app por texto ou link. Deve identificar Figurr/desenvolvedor, explicar mídia e microfone, armazenamento local, retenção/exclusão, exportações e contato de privacidade. A licença de uso não substitui a política de privacidade. O texto curto da tela Sobre não foi tratado aqui como uma política completa.

Pendências: definir o contato, publicar a política e adicioná-la ao app. Não cadastrar uma URL de GitHub Pages antes de habilitar e verificar essa página. [Política oficial de dados do usuário](https://support.google.com/googleplay/android-developer/answer/10144311?hl=en).

## Público e classificação

Definir o público-alvo real e responder ao questionário IARC; não pré-fixar uma classificação “Livre” sem o resultado. O app edita mídia local escolhida pelo usuário e não oferece feed público, chat, catálogo remoto ou rede social própria. Declarar os recursos existentes conforme as perguntas exibidas, incluindo importação e exportação para outro app. Se a escolha de público incluir crianças, aplicar as exigências correspondentes antes de enviar. [Público e classificação](https://support.google.com/googleplay/android-developer/answer/9859455?hl=en).

## Bundle, assinatura e primeira versão

Há um bloqueio técnico conhecido: o projeto atualmente usa `compileSdk 35` e `targetSdk 35`. Em 14/12/2026, novos apps de celular precisam mirar **Android 16 / API 36**. Migrar SDK/ferramentas, verificar as mudanças de comportamento e repetir os testes antes de enviar à loja. Esta preparação de textos não realizou essa migração. [Requisito oficial de API](https://support.google.com/googleplay/android-developer/answer/11926878?hl=en).

Depois da migração, gerar um **Android App Bundle de release assinado** com chave de upload sob controle do titular e usar Play App Signing. O APK debug desta pasta não é um bundle pronto para a Play Console. O projeto ainda não contém chave de produção nem workflow de publicação. Não reutilizar automaticamente a chave ou o acesso de outro app.

Começar por Teste interno, usar as notas 1.0.0 nos três idiomas e conferir instalação, importação, gravação, biblioteca e adição ao WhatsApp. Cumprir as etapas de teste e acesso à produção exigidas para a conta exibidas no Console. Não presumir que requisitos específicos de contas pessoais se aplicam igualmente a toda conta. [Fluxo oficial de criação e publicação](https://support.google.com/googleplay/android-developer/answer/9859152?hl=en).

## Checklist antes do envio

- [ ] Migrar e validar API 36 ou superior conforme a exigência vigente.
- [ ] Confirmar pacote definitivo, e-mail público e público-alvo.
- [ ] Publicar política de privacidade e disponibilizá-la dentro do app.
- [ ] Completar ficha nos três idiomas, capturas reais e declarações.
- [ ] Configurar assinatura de produção e gerar o AAB assinado.
- [ ] Conferir limites de 16 KB e resultados do pré-lançamento com o bundle final.
- [ ] Validar pelo teste interno e completar os requisitos da conta.
- [ ] Revisar e enviar para análise no Console, sem prometer aprovação antecipada.
