# Figurr — identidade e design system 1.0

**Crie do seu jeito.** Identidade criada em 14/12/2026 para um estúdio de figurinhas gratuito e sem anúncios. O nome e o símbolo não dependem de áudio, inteligência artificial ou de uma função específica.

Abra **index.html** nesta pasta para consultar o guia visual offline. Mantenha `assets/`, `fonts/`, `tokens.css` e `guide.css` junto do HTML. O guia contém componentes demonstrativos; os botões de criar/importar não executam operações reais. Campos, seleção, slider e disclosure têm os comportamentos nativos do navegador.

## Marca

O símbolo é um **F de formas suaves dentro de uma superfície com dobra**. Os arquivos SVG são vetoriais próprios, sem imagens de terceiros. O lettering usa Manrope ExtraBold, convertido em contornos nos arquivos da marca.

- Em texto: **Figurr**. Na assinatura: **figurr**, sempre com dois r.
- Assinatura horizontal principal: `assets/figurr-lockup.svg`.
- Assinatura branca: `assets/figurr-lockup-inverse.svg`.
- Lettering isolado: `assets/figurr-wordmark.svg` e variante inversa.
- Símbolo: `assets/figurr-symbol.svg`, variante inversa e `figurr-symbol-mono.svg`.
- Monocromático: usa `currentColor` e F vazado. Ao inserir como `<img>`, a cor padrão é preta; para outra cor, incorpore o SVG ou substitua `currentColor` pela cor de produção.
- Fundo quadrado completo: `assets/figurr-icon.svg`. Não usar como assinatura horizontal.
- Área livre mínima: uma largura de haste do F em todos os lados. Não esticar, redesenhar letras, adicionar contorno ou sombra ao logo.
- Símbolo isolado ≥ 24 px; assinatura ≥ 128 px. Para o launcher, usar o ícone adaptativo Android; o sistema aplica a máscara.

## Paleta e contraste

| Papel | Cor |
|---|---|
| Ação principal | Púrpura `#7138D3` |
| Pressionado | `#5925B4` |
| Superfície inversa | Ameixa `#32164F` |
| Seleção e apoio | Lavanda `#EEE7FC` / texto `#4D258A` |
| Destaque | Damasco `#FFB773` / texto `#58311E` |
| Fundo / superfície | `#F8F6FC` / `#FFFFFF` |
| Texto / texto secundário | `#281B3A` / `#6D617A` |
| Sucesso | `#1F6B51` sobre `#E4F4EB` |
| Atenção | `#805014` sobre `#FFF2D9` |
| Erro / exclusão / gravação ativa | `#AE3050` sobre `#FFE8EF` |

Usar púrpura nas ações e seleções, sem tingir fotos, vídeos ou figurinhas do usuário. Sucesso continua verde; não transformar todo feedback em cor de marca. Toda mensagem combina texto com cor e, quando útil, ícone.

`contrast.json` registra onze pares ≥ 4,5:1 para texto normal: branco/púrpura 6,55:1; texto/fundo 14,97:1; secundário/fundo 5,38:1. São medidas dos pares definidos, não uma certificação de acessibilidade de todas as telas. Bordas de inputs usam `outline-strong`; a linha tênue serve para separação decorativa.

## Tipo, ritmo e estados

Manrope variável, incorporada localmente sob [SIL OFL 1.1](https://github.com/google/fonts/blob/main/ofl/manrope/OFL.txt). Licença integral em `fonts/OFL.txt`; origem e SHA-256 em `font-provenance.json`. Não há requisição de fontes em tempo de execução.

| Nível | Tamanho / peso | Entrelinha |
|---|---|---|
| Destaque de marca | 48 px / 800 | 1,12 |
| Título principal | 32 px / 800 | 1,16 |
| Seção | 22 px / 700 | 1,25 |
| Corpo | 14 px / 400 | 1,6 |
| Botão / rótulo | 13 px / 650 | 1,4 |
| Apoio | 12 px / 500 | 1,5 |

O app usa variações compactas em métricas, pequenos badges e na navegação existente. O guia apresenta a escala de referência para novas telas. O título de destaque se adapta às larguras pequenas.

- Base espacial de 4 px; escala 4, 8, 12, 16, 20, 24, 32, 40, 48 e 64.
- Raios: 8 px em detalhes, 14 em controles, 20 em cards, 28 em destaque. Pills usam 999.
- Alvo mínimo de 44 px; ação principal de 48 px. Elementos numéricos pequenos devem manter espaço de toque ao redor.
- Botão primário: branco/púrpura; pressionado usa púrpura mais escuro. Secundário: superfície com borda. Desabilitado: superfície suave e texto secundário, sem ação.
- Foco visível de 2 px em púrpura, afastado 4 px. No tema inverso, usar um anel claro com contraste contra o fundo.
- Transições de cor em 140 ms; respeitar `prefers-reduced-motion`. A prévia não toca sozinha. Microfone só por iniciativa explícita.
- Avisos ocupam uma faixa própria, fecham ao toque e expiram; não cobrem controles nem editor.
- Manter a área segura das barras do Android. O conteúdo rola; controles principais permanecem acessíveis.
- Esta entrega aplica **tema claro**. A versão inversa do logo não significa que o app já tenha tema escuro.

## Tokens e manutenção

`tokens.json` é a fonte dos papéis de cor, escala tipográfica, espaçamentos, raios, alvos, duração e sombras. `generate.py` produz `tokens.css`, os arquivos da marca, exportações PNG e os recursos Android correspondentes. Os estilos do app consomem esses tokens; as cores nativas vêm dos mesmos valores gerados. A geometria dos componentes continua em `app/src/main/assets/style.css`.

O gerador é ferramenta de autoria opcional. Usa Python, Pillow e fonttools; a fonte já acompanha esta pasta. Pode ser executado sem rede com essas ferramentas instaladas. Nenhuma dessas bibliotecas entra no APK e o build Android usa os arquivos já gerados. Alterações editoriais em `index.html`, `guide.css` e este guia permanecem manuais. Ao mudar um token usado em copy do guia (por exemplo, a anotação de contraste), atualizar também a amostra legível.

Na migração Android, o nome visível passou a **Figurr**, versão **1.7.0 / 16**. O identificador do aplicativo e a autoridade do provedor foram preservados para atualizar a instalação e manter a biblioteca existente. Nenhuma nova permissão, dependência de runtime ou acesso à rede foi adicionado.

## Arquivos para a loja

- `assets/figurr-play-icon-512.png`: 512×512, PNG RGBA, fundo opaco, sem máscara ou sombra externa incorporada.
- `assets/figurr-play-feature-1024x500.png`: 1024×500, PNG RGB, sem canal alfa. Arte de apresentação, não captura de uma tela real. As figuras usadas são próprias.
- `assets/figurr-identity-board.png`: prancha de apresentação da identidade; **não** usar no lugar do banner da loja.

Dimensões e formatos seguem a [documentação de recursos gráficos da Play Console](https://support.google.com/googleplay/android-developer/answer/9866151?hl=en), consultada em 14/12/2026. O banner não inclui preço ou selo de “grátis”; o posicionamento gratuito/sem anúncios aparece no guia e na descrição do produto. Esta entrega não publica o app nem substitui ficha da loja, capturas reais ou revisão de publicação.

Texto alternativo sugerido para o banner: **“Figurr: ideias viram figurinhas. Crie, edite e expresse com uma interface púrpura e formas suaves.”**
