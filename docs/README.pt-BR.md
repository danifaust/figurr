# Figurr — Android

App local em português, inglês e espanhol para criar, importar, editar e organizar pacotes pela integração oficial do WhatsApp. Android 9+ (API 28); arm64-v8a e x86_64. Versão 1.0.4, com distribuição de teste interno pela Play Store. Não há servidor, Baileys, QR ou pareamento no APK.

Identidade Figurr: púrpura, Manrope e um F dentro de uma superfície dobrada. [Guia visual offline](../design/index.html), [regras de uso e arquivos](../design/README.md) e [tokens](../design/tokens.json). Nome, ícone adaptativo, abertura e telas usam o mesmo sistema. O identificador público é `com.danifaust.figurr`. Ele cria uma instalação separada do protótipo privado; exporte os pacotes do app antigo e importe-os no Figurr para transferir a biblioteca. A marca não depende de áudio ou de um recurso específico. App gratuito, sem anúncios.

O cabeçalho exibe apenas a marca, sem a frase do canto superior direito. O idioma segue o Android, com português como alternativa para idiomas não suportados. Para escolher manualmente, use **Sobre → Idioma do aplicativo**. Em **Sobre → Aparência**, escolha o tema do dispositivo, claro ou escuro. Não altera o idioma do WhatsApp nem os nomes e arquivos dos pacotes existentes. [Detalhes de localização](../LOCALIZATION.md).

O código próprio está disponível sob a [Licença Figurr de Uso Não Comercial e Distribuição Gratuita](../LICENSE), nos mesmos termos do Rapid Gym. [Tradução pt-BR](../LICENSE.pt-BR). Componentes de terceiros mantêm suas próprias licenças.

## Uso

1. Instale o APK no Android. Abra **Figurr**.
2. Toque em **Importar** e escolha ZIP, arquivos avulsos ou imagem em grade. No compartilhamento do gerenciador de arquivos, escolha este app como destino.
3. Vídeos são carregados como rascunhos, com uma prévia do original, sem codificar WebP nem áudio ou testar FPS. Ao importar um vídeo avulso, **Criar automaticamente** usa até os primeiros 10 segundos e ajusta a qualidade para o limite de 512.000 bytes. **Editar corte e ajustes** abre os controles manuais. Na aba Imagem, **Desfazer** reverte o último ajuste de enquadramento, corte ou qualidade. Revise as figurinhas. Em **Editar**, as abas **Imagem**, **Arte**, **Áudio** e **Detalhes** separam enquadramento/corte/FPS, edição visual, som e organização. Na aba Áudio, escolha um arquivo ou use **Gravar minha voz**. Salve para converter e confira em **Ver e ouvir**.
4. Mantenha pelo menos três figurinhas do mesmo tipo no pacote. Escolha capa, nome, autor, emojis e ordem.
5. Toque em **Adicionar ao WhatsApp**, escolha WhatsApp ou Business e confirme no aplicativo. Envie pelo seletor de figurinhas do WhatsApp. Na integração oficial, o som toca quando a pessoa toca na figurinha.
6. Exporte o ZIP para guardar uma cópia e compartilhar o pacote. A desinstalação remove a biblioteca interna.

Sons oficiais exigem WhatsApp Android **2.26.48.10 ou superior**. O usuário confirmou animação e áudio funcionando no WhatsApp em 11/12/2026. A validação realizada está em [VALIDATION.md](../VALIDATION.md).

## Editar texto, desenho e transparência

Na aba **Arte**, selecione **Texto** e toque no ponto da imagem onde quer escrever. **Opções** abre os controles da ferramenta, mantendo a imagem e a reprodução do trecho na tela. Arraste textos e carimbos no quadro para reposicioná-los ou selecione uma camada para ajustar tamanho, rotação, opacidade e ordem. Use **Desenhar** para traçar com pincel sólido, marca-texto ou neon. A **Borracha** pode apagar rabiscos ou abrir áreas transparentes na imagem de base. **Fundo** remove uma cor escolhida no quadro, com tolerância ajustável, e funciona melhor em fundos uniformes.

Em **Carimbo**, escolha uma imagem, GIF ou figurinha da biblioteca. Em figurinhas animadas, GIFs e WebP animados se repetem ao longo do trecho; em figurinhas estáticas, é usado o primeiro quadro. **Desfazer** e **Refazer** funcionam durante a edição. Ao salvar, as camadas ficam disponíveis para editar novamente na biblioteca local. O ZIP compartilhável inclui a figurinha renderizada.

Em figurinhas animadas, escolha **Definir intervalo no trecho** na camada de texto ou carimbo para ajustar a entrada e a saída. Arraste a barra de quadros para conferir o intervalo. Em **Fundo → Recorte guiado**, marque partes do assunto com **Manter** e cores do fundo com **Remover**. Confira o resultado em outros quadros antes de salvar vídeos. Use **Contorno da silhueta** para realçar a borda do recorte ou de uma imagem que já tem transparência.

### Tamanho na importação rápida

Em um ensaio local com o vídeo de exemplo, o WebP padrão de 9,99 s teve 831.194 bytes. O ajuste automático gerou 447.226 bytes com os 12 FPS solicitados, qualidade 20 e detalhe interno de 448 px. A saída permaneceu em 512 × 512, com o áudio fora dessa conta. O perfil de qualidade fixa foi escolhido nesse trecho. O ajuste compara perfis WebP de qualidade fixa e por cena e verifica o trecho completo antes de salvar. A busca prioriza preservar os FPS escolhidos, inclusive quando precisa ajustar a compressão ou o detalhe interno. A qualidade por cena usa diferenças de movimento e detalhe das amostras e só é usada quando o perfil comparado é adequado.

## Salvar sem reconverter o que não mudou

Em figurinhas já convertidas, **Salvar alterações** reutiliza os arquivos prontos:

| Mudança | Trabalho necessário |
|---|---|
| Nome, descrição ou emojis | Só os dados do pacote; imagem e áudio preservados. |
| Novo áudio, bitrate, normalização ou corte do áudio externo | Apenas o áudio. |
| Desativar áudio | Remove a associação do som, sem codificar a imagem. |
| FPS, qualidade, zoom, posição ou detalhe | Apenas a imagem; áudio preservado se seu corte/origem não mudou. |
| Corte do vídeo com áudio original | Imagem e som original, que acompanha o corte. |
| Corte do vídeo com som externo independente | Imagem; o som externo permanece se seu próprio corte não mudou. |

A comparação usa as entradas efetivas dos encoders e a origem da mídia. Mantém os mesmos arquivos, sem copiar/recomprimir a imagem a cada salvamento nem refazer a capa por uma mudança só de áudio ou nome. Também vale para imagens estáticas. Um rascunho ainda precisa da primeira conversão; se um arquivo pronto estiver indisponível ou inválido, pode precisar ser gerado novamente.

## Avisos e tela do WhatsApp

Os avisos ficam em uma faixa própria no topo, sem cobrir botões ou o editor. Toque no texto ou no **×** para fechar. Avisos curtos somem em cerca de três segundos; mensagens longas ficam um pouco mais para permitir a leitura.

No pacote, abra **A tela do WhatsApp apareceu em inglês?** para ler a tradução das mensagens informadas. A tela aberta por Adicionar ao WhatsApp pertence ao próprio WhatsApp; seu idioma e suas traduções não são controlados por este app. Nenhum idioma do telefone ou de outro aplicativo é alterado automaticamente.

## Renomear e reproduzir

Toque no título de uma figurinha no pacote, no topo da prévia ou no topo do editor. Digite o novo nome e toque em **Salvar nome**. Isso altera apenas o nome, sem converter novamente a imagem ou o áudio. Cancelar mantém o nome e os ajustes abertos no editor. A edição por Detalhes continua disponível.

A prévia da figurinha salva abre **pausada no primeiro quadro**. Toque em **Reproduzir com áudio** para começar imagem e som juntos. O relógio do áudio escolhe o quadro da animação; o vídeo não continua rodando mudo antes do toque. Pausar congela ambos; reproduzir novamente começa do início. Fechar a prévia ou sair do app interrompe a reprodução. Na prévia de Ajustar para caber, a animação também começa só por um toque, ainda sem áudio, conforme a indicação na tela.

O editor do vídeo original abre pausado e rejeita reprodução espontânea. Seu áudio original acompanha o corte no próprio player. Arquivos ou gravações externas continuam com corte independente na aba Áudio e são associados ao salvar. O resultado salvo usa a prévia conjunta descrita acima.

A animação controlada usa ImageDecoder do Android System WebView. Em WebViews antigos sem esse recurso, aparece o primeiro quadro e uma orientação para atualizar o WebView; a prévia animada não começa em modo mudo como alternativa. Os pacotes, a conversão e os arquivos exportados não mudaram por causa da prévia.

## Excluir uma figurinha

Abra o pacote e toque na **lixeira ao lado de Editar/Ajustar**. Também há **Excluir figurinha do pacote** na prévia e em Editar → Detalhes. Confira a figurinha e o pacote na confirmação e toque em **Excluir do pacote**. Cancelar ou voltar preserva os ajustes do editor. A exclusão remove a imagem e o áudio daquele pacote no app; não apaga mensagens já enviadas no WhatsApp. Se a figurinha era a capa, outra é escolhida. O pacote pode ficar com menos de três itens, mas precisa de pelo menos três para adicionar ao WhatsApp.

## Pedir pacotes a uma IA

Abra **Adicionar → Montar prompt de IA**. Informe tema, estilo, quantidade (3–30), tipo e entrega (ZIP ou grade). O app monta um prompt completo, incluindo o manifesto e os nomes das mídias, e oferece **Copiar prompt**. Cole em uma ferramenta que consiga gerar imagens e anexos reais. Depois baixe o resultado e importe. O guia explica como lidar com arquivos faltando, uma folha em vez de imagens separadas e limitações para gerar animação ou áudio. O app não chama nenhuma IA nem pede API key. Veja [IMPORT-FORMAT.md](../IMPORT-FORMAT.md) para o passo a passo detalhado e exemplos.

## Cortar e enquadrar no player

No editor do vídeo, arraste as duas pontas da linha do tempo para escolher início/fim. Arraste o trecho púrpura para movê-lo sem mudar sua duração. Toque fora do trecho para buscar no original e use **Início aqui** ou **Fim aqui**. **Ouvir e ver corte** reproduz só a seleção. Buscas rápidas são agrupadas; se a prévia entrar em erro, o próximo toque em Recarregar e reproduzir reinicia o player mantendo os ajustes. Os campos numéricos e sliders abaixo ficam sincronizados com a linha do tempo. O limite continua sendo dez segundos pela integração oficial.

Arraste a imagem dentro do quadro para posicionar. Use dois dedos para zoom ou os botões +/−; zoom e posição também têm sliders. O gesto altera o enquadramento da figurinha; o zoom da página inteira está desativado no WebView. O botão ↺ ou dois toques no quadro redefinem o enquadramento.

O som do próprio vídeo usa o mesmo início e duração do corte. Arquivo de áudio escolhido ou voz gravada usa início/duração independentes na aba **Áudio**. **Ouvir corte do áudio** reproduz essa seleção; os controles do arquivo original continuam identificados como prévia completa. O áudio exportado acompanha as regras de corte, não a posição em que a prévia foi pausada.

## Tamanho e ajuste automático

Um WebP já pronto, em 512×512 e dentro dos limites do pacote, preserva os bytes e os tempos dos quadros na importação quando os ajustes visuais são os padrão. O editor usa a quantidade de quadros e a duração do WebP para sugerir o FPS inicial, limitado à faixa disponível nos controles. Se apenas o enquadramento de uma figurinha salva for alterado e a nova codificação exceder os 512.000 bytes, o ajuste automático é executado ao salvar. O áudio e o corte permanecem associados aos ajustes escolhidos. Se a estimativa sugerir reduzir o detalhe, a busca também verifica a resolução selecionada em qualidade mínima no FPS solicitado, comparando a qualidade visual de ambos os resultados checados.

Em um teste local de reenquadramento com WebP pronto de 5 s e 40 quadros, a importação preservou os 492.214 bytes originais. Com zoom de 110% e deslocamento de −4/+4, a versão anterior codificava 574.024 bytes. A busca revisada salvou 495.004 bytes, com os 40 quadros, 512×512 pixels e o áudio de 27.531 bytes preservado.

O vídeo abre primeiro como rascunho. Depois de uma pausa de 1,4 segundo nos ajustes, a análise mede pequenas amostras com o encoder de produção e mede o áudio separadamente. Não há botão Refinar estimativa. Os controles continuam disponíveis; editar os valores cancela a análise anterior e agenda os novos. Reproduzir o vídeo adia a análise para evitar disputar o decoder com o player. Ela também para ao sair do app ou fechar o editor. Uma falha não inicia tentativas repetidas sem mudar os ajustes ou retomar o app.

Uma conversão anterior com os mesmos ajustes aparece como **medido**. Amostras mostram valor e margem, com piso de ±10%, ampliada quando variam muito. A margem é heurística: cenas fora das amostras podem causar erro maior. Apenas a codificação completa mede exatamente um ajuste desconhecido. O áudio usa assinatura independente, para reaproveitar sua medida ao mudar apenas a imagem.

Toque em **Ajustar para caber em 512 KB**, na aba Imagem. A busca compara compressão direta e níveis de detalhe (redução seguida de ampliação), usando amostras reutilizadas e uma comparação visual local. Mantém o FPS escolhido quando encontra uma opção viável; reduz FPS como último recurso. Mantém início, duração, enquadramento e configurações de áudio. Os valores escolhidos aparecem nos controles. É uma busca limitada, sem promessa de qualidade ótima para todo vídeo.

A imagem final continua em **512×512**. Reduzir para 256 px e ampliar para 512 px suaviza detalhes; o upscale não recupera informação. Esse filtro pode economizar bytes, mas nem sempre supera a compressão direta. O seletor **Detalhe antes de ampliar para 512 px** também permite escolher manualmente.

Antes de indicar sucesso, o app codifica o trecho completo e verifica **até 512.000 bytes** e animação válida. Se não conseguir, pede um trecho menor. **Ver resultado ajustado** mostra a animação real em cache; volte ao editor e salve se gostar. Essa prévia é visual; o áudio escolhido é associado ao salvar. Salvar reutiliza a imagem verificada quando os ajustes visuais coincidem, evitando outra codificação. Alterar a imagem invalida essa reutilização; mudar apenas o áudio não a invalida. O áudio tem seu próprio limite, separado dos 512 KB.

Há no máximo duas imagens ajustadas em cache privado. As seis últimas medições e até três análises por original ficam em preferências privadas, fora dos pacotes/exportações. Ajustar não salva na biblioteca nem envia para o WhatsApp. O ajuste completo pode levar dezenas de segundos; o progresso e Cancelar ficam nos controles de qualidade.

## Gravar sua voz

No pacote, toque em **Editar** em uma figurinha → **Áudio** → **Gravar minha voz** → **Começar a gravar**. Autorize o microfone na solicitação do Android. Toque em **Parar gravação** ou aguarde o limite de dez segundos. Ouça o rascunho e escolha **Usar esta gravação**, **Gravar novamente** ou **Descartar**. Depois toque em **Salvar figurinha**. A taxa de áudio escolhida no editor vale para a conversão final para Opus.

A captura usa MediaRecorder nativo, mono AAC/M4A em cache privado, e só começa por uma ação explícita. Não há gravação em segundo plano: sair do app descarta uma captura ou rascunho ainda não aceito. Fechar o editor descarta um som novo ainda não salvo. O áudio aceito só é associado à biblioteca ao salvar. Ele não é enviado automaticamente a ninguém.

O visual claro tem navegação inferior, filtros de pacotes, prévias e botão fixo para adicionar ao WhatsApp. Capa, exportação, nome/autor e remoção ficam em **Opções do pacote**. A prévia de cada figurinha permite ouvir, escolher a capa e reordenar.

## Importações implementadas

| Entrada | Como usar |
|---|---|
| ZIP com `manifest.json` | Um pacote ou objeto com `packs: [...]`; mídias relativas ao manifesto. |
| ZIP com `contents.json` oficial | Objeto `sticker_packs`, `image_file`, `sound_file` opcional, capa `tray_image_file`. Arquivos ao lado do JSON ou em pasta com o `identifier`. |
| ZIP sem manifesto | Imagens, animações e vídeos; áudio associado pelo nome-base, sem diferenciar maiúsculas. Evite nomes-base duplicados em pastas diferentes. |
| Arquivos avulsos | Seleção múltipla de imagens/vídeos e sons. `oi.png` + `oi.mp3` forma uma figurinha com áudio. Uma imagem e um único som também são associados. |
| Imagem em grade | Linhas/colunas, margem, intervalo e seleção de células no tamanho original. Até 30 células. Remoção de branco é opcional e também remove detalhes brancos internos. |
| Compartilhamento Android | ZIP, imagens e vídeos enviados pelo menu Compartilhar de outro app. Som avulso é escolhido dentro do editor de uma figurinha. |

Imagens: PNG, JPEG, WebP, GIF, BMP e, conforme os codecs do aparelho, HEIC/HEIF/AVIF. Vídeos: MP4, MOV, MKV, WebM, 3GP e M4V. Sons: MP3, WAV, Ogg/Opus, M4A/AAC e FLAC, conforme os decodificadores do Android. Extensão reconhecida não garante que todo codec interno será aceito. URLs, arquivos proprietários de outros apps e arquivos de projeto de editores não são importados.

O app separa estáticas e animadas automaticamente em novos pacotes. Ao adicionar a um pacote existente, exige o mesmo tipo. O ZIP sempre é importado como novos pacotes. Falhas de uma operação restauram o catálogo anterior; arquivos internos sem referência são removidos. Vídeos ficam como rascunhos persistentes antes da conversão; imagens e GIF/WebP continuam sendo normalizados na importação. Um vídeo tem um corte inicial sugerido de até dez segundos, mas só é convertido por uma ação explícita no editor. Converta os vídeos pendentes antes de exportar ou adicionar o pacote ao WhatsApp. Rascunhos nunca são publicados pelo ContentProvider; um pacote já adicionado continua expondo somente suas figurinhas prontas.

## Limites e conversão

- Até dez pacotes, de três a 30 figurinhas para adicionar ao WhatsApp. Rascunhos podem ter menos de três.
- Imagem sempre 512 × 512, com proporção preservada, transparência nas bordas e zoom/posição. Estáticas até 100.000 bytes; animadas até 512.000 bytes.
- Corte animado de 0,5 a 10 segundos; saída máxima de 9,99 segundos por margem do contêiner. FPS de 1 a 30. Cada tentativa usa o FPS e a qualidade escolhidos (20–90), sem busca automática ou redução silenciosa. Se a animação passar de 512.000 bytes, o editor mostra o tamanho medido e permite reduzir FPS, duração ou qualidade. Os atalhos só ajustam os controles; a nova tentativa exige outro toque em Converter e salvar. A resolução permanece em 512 pixels. Pode rejeitar um trecho sem movimento.
- Vídeos compatíveis são decodificados em sequência pelo MediaCodec, com uma busca no início do trecho. Os quadros usados são reamostrados para o FPS escolhido; o deslocamento visual pode chegar a um quadro da fonte. Não há lista de todos os bitmaps em memória. Codecs sem saída YUV flexível e HDR usam a extração compatível anterior. O encoder WebP mantém o modo compacto e a qualidade escolhida. Durante a operação, a tela permanece acesa enquanto o app está visível.
- A conversão pode ser cancelada. O vídeo e os valores no editor continuam disponíveis. Em caso de erro/excesso/cancelamento, a última figurinha válida e o áudio novo ainda não salvo são preservados para nova tentativa. O tamanho do vídeo original não permite afirmar se o WebP caberá; o tamanho é medido após uma tentativa. A cópia do arquivo e a leitura da prévia ainda dependem do armazenamento e do codec.
- Áudio mono Opus/Ogg em arquivo separado `.opus`, até 9,99 segundos e 1.000.000 bytes. O tamanho do áudio não consome os 512 KB da imagem. Normalização limita pico e amplifica no máximo 2×. A taxa menor reduz tamanho e detalhes.
- Áudio do vídeo segue o corte do vídeo. Um som externo tem corte independente. Reprodução de GIF/WebP no editor é a prévia do original; confira o corte convertido após salvar.
- ZIP até 100 MiB; expandido até 200 MiB; no máximo mil entradas. Vídeo avulso até 200 MiB. GIF até 2048 pixels; WebP animado até 2048 pixels/600 quadros; arquivo WebP até 20 MiB. Imagens estáticas podem ter até 20.000 pixels, decodificadas com amostragem para edição.
- Importação e reimportação normalizam a mídia: um ZIP exportado não é um backup sem perdas dos originais. Exporte o pacote e guarde os vídeos/fontes separadamente se precisar da qualidade original.

## Privacidade e integração

O Manifest solicita apenas RECORD_AUDIO, para a gravação opcional iniciada pelo usuário. A permissão é solicitada ao tocar em Começar a gravar; não é exigida para importar ou converter arquivos. O app não pede INTERNET, contatos, mensagens, mídia geral ou credenciais. A seleção usa o seletor Android de documentos. Biblioteca e originais ficam no armazenamento privado; exportações só vão ao destino escolhido. Backup em nuvem e transferência automática estão desativados. Não há telemetria ou anúncio. As credenciais do PoC Windows nunca foram copiadas.

O provedor `com.danifaust.figurr.stickers` publica somente capa, imagens, sons e metadados de pacotes, como exige a integração oficial. É somente leitura, protegido pela permissão `com.whatsapp.sticker.READ`. Não lê conversas. Não envia mensagens; a confirmação para adicionar o pacote e o envio ocorrem no WhatsApp. Remover um pacote não revoga mensagens já enviadas.

## Compilar

Abra esta pasta no Android Studio, com JDK 17, SDK 35, Build Tools 35.0.0, NDK 27.0.12077973 e CMake 3.22.1. O wrapper usa Gradle 8.9 e AGP 8.7.3. Execute a tarefa `assembleDebug` pelo IDE ou wrapper; `testDebugUnitTest` e `lintDebug` verificam regras e análise estática. `assembleDebugAndroidTest` gera a suíte instrumentada; `connectedDebugAndroidTest` requer um dispositivo/emulador. A primeira compilação baixa ferramentas/dependências oficiais.

A assinatura padrão é a chave de desenvolvimento do Android Studio. Para CI isolado, `FIGURINHAS_DEBUG_KEYSTORE` pode apontar para um keystore debug padrão (alias androiddebugkey/senha android). Nenhuma chave acompanha o código-fonte. Atualizações do APK instalado exigem a mesma chave de assinatura; não desinstale sem exportar a biblioteca. Publicação na Play Store e assinatura de produção não foram realizadas.

WebP e Opus são obtidos pelo CMake durante a primeira compilação, com versões, URLs e SHA-256 fixos em `DEPENDENCY-SOURCES.json`. O cache `.native-deps/` fica fora do Git e é reutilizado em compilações posteriores. O primeiro build exige internet; o app instalado processa tudo localmente. Consulte `cmake/README.md`. As licenças ficam em `third-party/`. Dependência Java de produção: apenas APIs do Android; JUnit é usado somente nos testes. Código próprio principal: Activity/WebView, Store, Importer, MediaEngine, ContentProvider e JNI. `tests/host` testa o mesmo JNI no Windows com um adaptador de Bitmap para testes. Na versão 1.7.0 (Figurr), passaram 16 JUnit, 47 Node e 39 instrumentados no celular Android 16 arm64; a conferência direcionada de fonte/ícone/layout no emulador API 30 também passou. Na versão 1.6.4, passaram 16 JUnit, 47 testes Node e 39 testes instrumentados no emulador API 30. A versão 1.6.3 foi instalada e teve 38 testes aprovados no celular Android 16 arm64, incluindo ImageDecoder/relógio do áudio e reutilização seletiva de mídia. A versão 1.6.4 foi instalada por atualização e seus 39 testes instrumentados passaram no celular Android 16 arm64. A versão 1.3.0 também teve dezessete testes aprovados no emulador API 30. A 1.2.0 também teve quatorze testes aprovados em Android 16 (aparelho). Ela inclui rascunho sem codificação, tentativa única acima do limite, cancelamento, provedor, área segura e fronteiras de permissão. O usuário confirmou que a gravação funciona; o resultado da figurinha com sua voz no WhatsApp continua pendente. Veja VALIDATION.md.

## Referências

Contrato oficial consultado em 11/12/2026: [README Android](https://raw.githubusercontent.com/WhatsApp/stickers/main/Android/README.md), [StickerContentProvider](https://raw.githubusercontent.com/WhatsApp/stickers/main/Android/app/src/main/java/com/example/samplestickerapp/StickerContentProvider.java), [validador](https://raw.githubusercontent.com/WhatsApp/stickers/main/Android/app/src/main/java/com/example/samplestickerapp/StickerPackValidator.java). Consulte [THIRD-PARTY-NOTICES.md](../THIRD-PARTY-NOTICES.md) para bibliotecas e licenças.

## Medição local opcional

A classe de teste ConversionBenchmark usa exclusivamente cache privado do app, com uma cópia fornecida explicitamente como benchmark-input.mp4. Nunca inclua vídeos privados em androidTest/assets ou exemplos. O projeto Gradle aceita a propriedade benchmarkRunner para selecionar esse runner só no APK de teste; por padrão continua usando InstrumentationTestRunner. Ele cria uma biblioteca isolada no cache e não publica pacotes nem envia ao WhatsApp. Os resultados medidos com o vídeo fornecido pelo usuário estão em VALIDATION.md. A biblioteca real é preservada durante instalações com atualização.

A versão definitiva 1.3.0 foi instalada no aparelho por atualização, preservando a biblioteca. No mesmo aparelho e com o mesmo vídeo, corte 0–9,99 s, 12 FPS e qualidade 50, o tempo caiu de 68,471 s para 7,439 s; as duas imagens ficaram acima do limite. Com ajuste explícito para 6 FPS e qualidade 35, a conversão completa levou 6,142 s e produziu imagem de 352.838 bytes e áudio separado de 54.455 bytes. Isso mede esse arquivo/trecho no aparelho testado; outros conteúdos e dispositivos variam. O áudio no aparelho também foi decodificado independentemente em 9,99 s. A pinça física ainda aguarda conferência do usuário.
