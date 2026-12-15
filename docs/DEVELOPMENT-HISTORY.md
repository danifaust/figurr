# Private development history

The version numbers below identify internal development builds, not public releases. The first public Figurr release is **1.0.0**. Measurements and observations are preserved as recorded; local debugging addresses have been redacted.

# Validação observada — 11/12/2026

## Compilação e verificações estáticas

- Gradle 8.9 / AGP 8.7.3 / JDK 17 / SDK 35 / NDK 27.0.12077973: assembleDebug, assembleDebugAndroidTest, testDebugUnitTest e lintDebug concluídos com sucesso.
- Dez testes JUnit executados, zero falhas, zero ignorados: contenção de caminhos, ZIP malicioso, extração aninhada, caminhos duplicados, cópia limitada, geometria da grade, nomes/extensões e rejeição de nomes inseguros. Regressão de reamostragem a 44,1/48/96/192 kHz, com 9,99 s, e normalização de pico também passaram.
- Lint: zero erros; um aviso SetJavaScriptEnabled. O JavaScript é necessário para a interface local; navegação/recursos externos são bloqueados, CSP restringe o conteúdo, dados de usuário são escapados, file/content access estão desativados e o app não tem INTERNET.
- APK: assinatura v2 validada por apksigner; alinhamento ZIP para páginas de 16 KB validado por zipalign. As duas bibliotecas ELF, arm64-v8a e x86_64, têm segmentos de carga alinhados para pelo menos 16 KB.
- Até a 1.0.2, aapt confirmou ausência de permissões solicitadas. Na 1.1.0 foi adicionada somente RECORD_AUDIO, solicitada em tempo de execução ao iniciar uma gravação. Provedor externo é somente leitura e protegido por com.whatsapp.sticker.READ. Capa/imagem/som são limitados aos arquivos cadastrados.

## Conversores nativos executados

O mesmo media.c do APK foi compilado no Windows contra libwebp e Opus a partir das mesmas fontes verificadas. O adaptador de Bitmap usado pelo teste é exclusivo do host; ele não entra no APK.

- Codificação WebP animado com dez quadros em 512×512, duração de 1 s; inspeção e decodificação pelo JNI passaram. Transparência de 50% e canais premultiplicados foram conferidos.
- Opus de 9,99 s em 16, 32 e 64 kbps: 32.624, 54.689 e 94.770 bytes no sinal sintético deste teste. O tamanho varia conforme o conteúdo.
- FFprobe reconheceu Opus; FFmpeg decodificou cada saída para exatamente 479.520 amostras mono a 48 kHz (9,99 s). Sinal audível/não silencioso conferido por RMS. Rejeição de áudio acima do limite também passou.
- Exemplos: ZIP sem erro de integridade; referências locais de imagens/sons existem; WebP em 512×512 dentro dos limites; os áudios dos exemplos foram decodificados independentemente.

## Interface conferida

Navegador local com a mesma interface do WebView e uma ponte de dados sintética, em viewport de 393×852. Biblioteca, pacote, editor e grade foram observados. Zoom para 150%, taxa de áudio para 16 kbps e troca de som preservaram a descrição e os ajustes. Grade 2×2 alinhada ao desenho e seleção de células conferidas. Nenhum erro de console observado. A ponte simulada não testa o seletor nativo, MediaCodec, ContentProvider nem o WhatsApp.

## Execução no aparelho Android 16

Conexão ADB Wi-Fi autorizada pelo usuário. APK 1.0.1 instalado com sucesso, preservando os dados. Os oito testes instrumentados foram executados no aparelho e passaram: arquivos avulsos/persistência/associação de som pelo nome, manifesto próprio com áudio/exportação/reimportação, contents.json oficial com áudio, ZIP sem manifesto, grade no tamanho original, JNI WebP/Opus, corte/zoom/áudio de vídeo e rotas/colunas/restrição de arquivos do provedor. Tempo da suíte final: 6,06 segundos.

A primeira execução encontrou overflow de inteiro ao calcular a posição das amostras de áudio. A versão 1.0.1 converte o índice para double antes da multiplicação; o cálculo foi separado em Pcm.java e coberto por testes de regressão até 192 kHz/9,99 s. A suíte Android foi repetida após a correção. O decoder Opus do aparelho mantém até um pacote de 20 ms de padding de fim em clipes curtos; o teste de duração permite essa margem, e a saída do app continua limitada a 9,99 s.

O arquivo Opus de 1 segundo produzido pelo JNI arm64 no aparelho foi recuperado e decodificado independentemente pelo FFmpeg: exatamente 48.000 amostras mono a 48 kHz. Somente arquivos sintéticos próprios foram usados pelos testes. Nenhuma conversa ou credencial do WhatsApp foi acessada. A versão instalada do WhatsApp, consultada apenas em metadados do pacote, é 2.26.48.78.

O usuário confirmou em 11/12/2026 que importou o pacote, enviou a figurinha no WhatsApp e a animação e o áudio funcionaram. Essa é a confirmação do fluxo oficial Android na versão 1.0.1. WhatsApp Business ainda não foi testado. As confirmações antigas de 5/10/20/29 s referem-se ao PoC Windows.

## Correção de área segura — versão 1.0.2

O usuário observou o topo do app sobre a barra de status. Um novo teste de layout no aparelho reproduziu o problema na 1.0.1: o WebView ocupava (0,0)–(1220,2712), enquanto a área segura era (0,120)–(1220,2570).

A 1.0.2 aplica os recuos de barras, recorte da câmera e teclado a um FrameLayout externo, redimensionando fisicamente o WebView. Os recuos tratados são zerados antes de chegar ao conteúdo web, evitando espaço duplicado. No Android 9/10 usa as APIs de insets compatíveis com essas versões. A abordagem segue a [documentação Android/WebView](https://developer.android.com/develop/ui/views/layout/webapps/understand-window-insets).

A atualização foi instalada com adb install -r, preservando a biblioteca. Dez testes JUnit e lintDebug passaram; os nove testes instrumentados passaram no Android 16 em 7,37 segundos. O teste novo confirmou WebView (0,120)–(1220,2570), exatamente dentro da área segura. A geometria de topo, base e laterais foi validada. O usuário confirmou que o topo ficou correto após a 1.0.2; teclado e rotação não tiveram testes específicos naquele ajuste.

## Primeiro teste no aparelho

O APK 1.1.0 já está instalado no aparelho conectado. Em outros aparelhos, instale em Android 9+ de 64 bits. Importe Pacote-demo-animado.zip (ou manifesto-estaticas.zip dos exemplos), confira os três itens e seus tons sintéticos, adicione ao WhatsApp atualizado e envie uma figurinha para a própria conversa. Toque nela para testar o som. O limite oficial deste fluxo é dez segundos; o comportamento de 29 s do PoC antigo não se aplica. Se o WhatsApp recusar o pacote, informe a mensagem exibida; não repita uma tentativa de envio de resultado incerto.

Nenhum servidor de prévia ou emulador ficou ligado. A conexão ADB Wi-Fi autorizada fica disponível durante a conferência no celular. Código e distribuição não incluem credenciais, QR, keystore, mídias privadas ou dados de teste de uma conta real.


## Novo layout e gravação opcional — versão 1.1.0

Interface clara com botões e ícones maiores, biblioteca filtrável, grade de prévias, ação fixa de adicionar ao WhatsApp e editor dividido em Imagem/Áudio/Detalhes. O tratamento de área segura nativa da 1.0.2 foi preservado; as cores das barras e ícones do sistema acompanham o tema claro.

Revisão visual no navegador com ponte sintética, em 393×852 e 320×640: biblioteca, pacote, abas do editor e gravação simulada. Zoom de 150% e descrição foram preservados após troca de abas e uso do áudio. Os estados começar/parar/ouvir/usar da gravação foram conferidos com mídia sintética; não houve captura de microfone nessa revisão. Nenhum erro de console observado.

MediaRecorder nativo grava AAC/M4A mono, 48 kHz/64 kbps como entrada para a conversão final a Opus. Limite de captura de dez segundos/1 MB; rascunhos no cache privado. Permissão de microfone somente após ação explícita. Cancelamento, saída do app e limites liberam o recorder. A [documentação Android de captura](https://developer.android.com/media/platform/mediarecorder) orientou a implementação. Nenhuma permissão de microfone foi concedida automaticamente pelo ADB.

Compilação assembleDebug/assembleDebugAndroidTest, dez testes JUnit e lintDebug passaram. Dois testes instrumentados novos verificam negação de permissão antes da captura e escopo de permissões (apenas RECORD_AUDIO), sem abrir o microfone. A versão 1.1.0 foi instalada com -r após reconectar a depuração Wi-Fi. Os onze testes instrumentados passaram no Android 16 em 7,018 segundos, incluindo os dois testes novos de permissão e o teste de área segura (viewport de (0,120) a (1220,2570)). O teste de permissão negada usa ContextWrapper negando a permissão, sem abrir o microfone; o outro inspeciona as permissões do APK instalado. O usuário confirmou em 11/12/2026 que o layout melhorou e a gravação funcionou. Ele está testando o envio da figurinha com a própria voz ao WhatsApp; esse resultado ainda não foi confirmado. Nenhum áudio ambiente foi gravado automaticamente. A revisão de interface usou somente a ponte sintética e arquivos próprios de demonstração.


## Guia e gerador de prompts — versão 1.1.1

Adicionado guia no app em Criar e importar/Sobre, com tema, estilo, quantidade, estática/animada, ZIP/grade e voz própria/sons opcionais. A saída tem estrutura de manifesto completa ou geometria da grade, regras de entrega de arquivos reais, instruções de importação e alternativas para limitações da IA. A cópia usa ClipboardManager do Android somente após tocar em Copiar prompt. Nenhuma IA é chamada pelo aplicativo.

Seis testes JavaScript do gerador passaram: manifesto/caminhos estáticos e JSON, animação sem grade, sons opcionais, dimensões/células da grade, limites de quantidade e limite do texto para copiar. O guia foi revisado via navegador a 393×852 com ponte sintética: tema personalizado, cinco células em grade 2×3, troca para animação retomando ZIP, conteúdo do prompt e ação de cópia foram conferidos, sem erro de console. A ponte de teste não altera a área de transferência real.

Na preparação da 1.1.1 a conexão Wi-Fi interrompeu a instalação. O guia foi incluído na 1.2.0 e seu módulo JavaScript foi carregado no WebView Android durante os testes desta versão. A cópia nativa da área de transferência não teve automação de escrita; a revisão visual usou ponte sintética. Nenhum teste de geração externa de IA foi realizado.


## Carregar vídeo antes de converter — versão 1.2.0, 13/12/2026

A importação de vídeo agora copia a fonte, lê seus metadados e gera apenas uma miniatura estática. O registro é persistido como rascunho; não gera WebP animado nem Opus e não faz busca de FPS/qualidade. Um vídeo avulso abre o editor depois de carregar. Vídeos dentro de ZIP também ficam pendentes de conversão. GIF e WebP continuam sendo convertidos na importação, com uma tentativa de animação.

A conversão de animação usa exatamente um FPS e uma qualidade escolhidos, inclusive se settings antigos contiverem autoFps:true. Acima de 500.000 bytes retorna um aviso estruturado com o tamanho, FPS e qualidade medidos, antes de salvar arquivos de saída ou comprimir o áudio. O catálogo anterior é restaurado e o editor permanece aberto. Os atalhos de redução não iniciam outra conversão; só alteram os controles. A imagem continua em 512×512. Há cancelamento cooperativo entre quadros e etapas de áudio. Fontes e áudios novos pendentes continuam disponíveis para tentar novamente; a última figurinha válida não é substituída em caso de falha.

Rascunhos são bloqueados na exportação de pacotes e filtrados pelo ContentProvider. Se um pacote já contém três figurinhas válidas e recebe um vídeo pendente, o provedor ainda retorna as três válidas, e recusa o acesso ao arquivo de miniatura do rascunho. O botão Adicionar ao WhatsApp só é habilitado após converter os itens pendentes.

Verificações executadas:

- assembleDebug, assembleDebugAndroidTest, dez testes JUnit e lintDebug passaram (sem erros; aviso conhecido de JavaScriptEnabled).
- Seis testes Node do gerador de prompt continuaram passando.
- Quatorze testes instrumentados passaram em Android API 30 x86_64 no emulador acelerado WHPX: 5,228 s. O emulador agora iniciou com aceleração e permissões normais; a falha de inicialização anterior permanece apenas como histórico.
- Os mesmos quatorze testes passaram no aparelho Android 16 arm64: 9,832 s. Instalação com -r preservou a biblioteca, sem conceder novas permissões.
- Novos casos: três vídeos carregados como rascunhos persistentes sem arquivos WebP/Opus nem eventos de codificação; exportação/publicação bloqueadas; animação sintética de alta entropia ultrapassando o limite com exatamente uma tentativa, sem arquivo parcial; cancelamento entre quadros; figurinha válida com autoFps:true legado ainda usa uma tentativa; provedor preserva os prontos e recusa a miniatura de um vídeo pendente.
- Revisão de UI em 393×852 no navegador, com ponte sintética: abertura direta do vídeo sem conversão, tamanho original separado do WebP, aviso de 834,8 KB contra limite de 500 KB, redução de 12 para 8 FPS sem conversão automática, cancelamento e nova tentativa. Zoom de 150% e os controles permaneceram no editor. Conclusão exibe imagem/áudio e fecha o editor. Nenhum erro de console observado. Essa ponte não mede o tempo de processamento real.

Os testes usam vídeo de dois segundos e animações sintéticas. Não foi medido o tempo de importação de um vídeo privado grande do usuário. A cópia do arquivo e a extração de uma prévia ainda podem demorar conforme origem/armazenamento/codec. A confirmação do novo fluxo com o vídeo do usuário e do envio de sua voz no WhatsApp continua pendente. Nenhuma conversa, voz ou credencial foi copiada para os testes ou a distribuição.


## Player, conversão sequencial e áudio — versão 1.3.0

Implementado corte por alças diretamente no player, arraste do trecho inteiro, busca no original, marcação de início/fim e reprodução limitada à seleção. Campos e sliders refletem os mesmos valores. Arraste/pinça/botões ajustam zoom e posição, também sincronizados com sliders. O zoom da página é bloqueado pelo viewport e WebSettings; gestos do quadro têm tratamento próprio. Campos numéricos normalizam ao confirmar a edição, permitindo digitar decimais. Alças ficam para fora da seleção para continuarem utilizáveis em trechos curtos.

A conversão de vídeo usa MediaExtractor/MediaCodec em sequência a partir do keyframe anterior ao início; seleciona um quadro no instante pedido ou no primeiro instante seguinte. O JNI converte planos YUV420 flexíveis respeitando crop, row/pixel strides distintos, BT.601/709 e faixa cheia/limitada. Rotação é aplicada antes do enquadramento. HDR/formatos sem planos suportados usam o retriever anterior. Nenhuma dependência foi adicionada. O WebP final mantém minimize_size e method=4, em vez do encoder rápido avaliado e descartado. Tela acesa somente durante uma operação com o app visível, sem nova permissão.

Medições com o vídeo anexado pelo usuário, processado localmente: MP4 de 3.686.212 bytes, 47,1365 s, H.264 480×854 a 30000/1001 FPS, AAC estéreo 44,1 kHz. Entrada e saídas privadas não acompanham fontes, APK ou exemplos.

| Execução | Ambiente | Trecho / FPS / qualidade | Tempo | Imagem |
|---|---|---|---|---|
| Conversor 1.2.0 | Celular Android 16 arm64 | 0–9,99 s / 12 / 50 | 68,471 s | 833.098 bytes, acima do limite |
| Experimento com encoder rápido, descartado | Mesmo celular | 0–9,99 s / 12 / 50 | 3,917 s | 1.152.426 bytes, acima do limite |
| Conversor final, encoder compacto preservado | Emulador API 30 x86_64 | 0–9,99 s / 12 / 50 | 2,878 s | 831.194 bytes, acima do limite |
| Conversor final, ajuste explícito | Mesmo emulador | 0–9,99 s / 6 / 35 | 3,398 s, inclui áudio | 352.838 bytes, dentro do limite |
| Corte para validar som | Mesmo emulador | 7,3–10,5 s / 6 / 35 | 1,303 s, inclui áudio | 119.074 bytes |
| Conversor definitivo | Celular Android 16 arm64, mesmo aparelho do baseline | 0–9,99 s / 12 / 50 | 7,439 s | 831.194 bytes, acima do limite |
| Conversor definitivo, ajuste explícito | Mesmo celular | 0–9,99 s / 6 / 35 | 6,142 s, inclui áudio | 352.838 bytes, dentro do limite |

O celular entrou em repouso na primeira tentativa de benchmark; essa execução foi interrompida e excluída. O runner passou a manter sua Activity visível e a tela acesa para medir. Os números da tabela são execuções completas. A comparação entre celular e emulador não é uma medição direta de ganho de velocidade. Após a reconexão Wi-Fi, o APK definitivo foi instalado com atualização, preservando a biblioteca. A compilação experimental anterior foi substituída. As duas linhas finais medem o mesmo aparelho usado no baseline: 68,471 s → 7,439 s, cerca de 9,2× mais rápido nesta execução, com os mesmos corte/FPS/qualidade e encoder compacto. Essa comparação termina antes do áudio porque a imagem ultrapassa 500 KB. O teste a 6 FPS/qualidade 35 completou imagem e áudio em 6,142 s, dentro dos limites. Nenhum dos benchmarks finais informou fallback.

Áudio conferido independentemente: a saída do corte 7,3–10,5 s foi recuperada do cache isolado e decodificada por FFmpeg. Exatamente 153.600 amostras mono a 48 kHz (3,2 s), assim como o corte de referência feito no original. Correlação normalizada 0,9887, melhor alinhamento em −1 amostra (−0,021 ms), compatível com compressão Opus e reamostragem. Isso confirma conteúdo e duração do trecho, não apenas o metadado. O corte 0–9,99 s produziu Opus de 54.455 bytes, decodificado em 479.520 amostras (9,99 s). Inspeção independente dos chunks RIFF do WebP confirmou 512×512, 60 ANMF e 9.990 ms. O som do vídeo segue o corte visual; áudio externo/gravado continua com corte independente. A nova prévia do áudio distingue o original inteiro e o trecho salvo.

Verificações da 1.3.0:

- assembleDebug, assembleDebugAndroidTest, dez JUnit e lintDebug passaram; zero erros e o único aviso conhecido SetJavaScriptEnabled.
- Treze testes Node passaram: os seis do prompt e sete de limites de corte, alças, marcação fora da seleção, deslocamento, zoom e âncora da pinça.
- Dezessete testes instrumentados passaram em API 30 x86_64, 5,092 s. Os dois novos comparam quadros sequenciais com o retriever em quatro instantes e verificam conversão YUV com strides distintos/crop/faixas/bounds inválidos. O teste de layout também verifica zoom de página desativado e carregamento dos dois módulos do editor pelo servidor interno do WebView. Nenhum teste foi ignorado.
- JNI exato recompilado no host Windows: animação/transparência/decodificação/Opus em três taxas/limite passaram.
- APK: assinatura v2 e alinhamento ZIP para páginas de 16 KB validados.
- Interface no navegador com fonte de vídeo local e ponte simulada, 393×852 e 320×640: arrastar enquadramento alterou os sliders; alça mudou duração; mover janela preservou duração; slider/campo atualizaram o player; busca em 29,54 s e Início aqui selecionaram 29,54–39,53 s. Aba Áudio mostrou o comportamento de corte. Nenhum erro de console ou overflow horizontal observado. A pinça física de dois dedos no Android ainda aguarda conferência no aparelho; a geometria tem teste unitário. A ponte não mede conversão nem publica pacotes.

A suíte completa de dezessete testes foi executada no celular Android 16 arm64 e passou em 9,544 s, sem testes ignorados, incluindo extração sequencial, planos de cor, layout/zoom, rejeição de ajuste malformado e permissões. O áudio de 54.455 bytes gerado no teste privado do aparelho foi recuperado e decodificado por FFmpeg em exatamente 479.520 amostras mono a 48 kHz (9,99 s). O runner padrão de testes foi restaurado e o app foi aberto para conferência do usuário. A pinça física e a experiência dos controles no celular ainda aguardam essa confirmação. Não houve envio ao WhatsApp, leitura de conversas, gravação ambiente ou cópia de credenciais. Servidor QA, emulador e daemon Gradle foram encerrados.

A importação de rascunhos também converte ajustes do manifesto para números/booleanos conhecidos e rejeita valores inválidos antes de abrir o editor. O editor normaliza valores numéricos legados ao exibir campos. Um teste instrumentado novo verifica a rejeição de um zoom malformado no manifesto de vídeo.


## Reprodução depois de mover o início — correção 1.3.1 incluída na 1.4.0

O player do usuário foi inspecionado somente para diagnóstico local. No corte iniciado em 27,4 s, estava paused=true, seeking=true, readyState=1 e com erro de decodificação AAC PIPELINE_ERROR_DECODE. Os ajustes numéricos observados eram início 27,4 s, duração 10 s, zoom 2, posição central, 12 FPS, qualidade 50 e áudio 32 kbps. O arquivo original foi decodificado por FFmpeg local sem avisos.

A causa principal foi o duplo deslocamento de bytes. O app já posicionava o InputStream no início de Range, e o WebView aplicava o offset novamente. O comportamento consta no [InputStreamReader do Chromium](https://chromium.googlesource.com/chromium/src/+/main/components/embedder_support/android/util/input_stream_reader.cc) e no [AndroidStreamReaderURLLoader](https://chromium.googlesource.com/chromium/src/+/main/components/embedder_support/android/util/android_stream_reader_url_loader.cc). MediaResponse.java passa um stream a partir de zero, limitado ao fim solicitado, e mantém os cabeçalhos 206/Content-Range para o WebView. Não se trata de um servidor HTTP genérico. Range é lido sem diferenciar maiúsculas; suffix range, limites, skip e available foram cobertos. Um teste faz fetch pelo próprio WebView e compara exatamente os bytes 20–29 de um arquivo sintético, além de simular o skip interno. A versão que entregava uma fatia HTTP convencional ainda falhou com o vídeo real e foi corrigida antes da conclusão.

ClipPlayback agrupa buscas de prévia, conserva apenas o destino mais recente e espera seeked antes de outra busca. Eventos antigos de posição não encerram o novo corte enquanto ele está buscando. play() continua dentro da ação de clique; erro fatal só provoca reload quando o usuário toca novamente, sem repetição automática em loop. Timers/listeners são encerrados ao fechar ou reconstruir o editor. A [documentação de load()](https://developer.mozilla.org/en-US/docs/Web/API/HTMLMediaElement/load) orientou a recuperação do elemento após falha.

O teste opt-in com o vídeo privado, em cache isolado, reproduziu os trechos iniciados em 27,4 s, 3 s e 30 s e conferiu a pausa no fim. Passou em 3,930 s na correção 1.3.1 e em 3,714 s na 1.4.0. Os testes programáticos liberam gesto de mídia apenas na instância de teste e usam volume zero no elemento, preservando o volume do sistema. O app normal continua exigindo ação do usuário. Nenhum envio ao WhatsApp ou gravação de microfone foi feito.

A tentativa inicial de deixar o editor aberto por um método de instrumentação não persistiu após o processo de teste terminar. Foi adicionado um mecanismo de manutenção de consumo único, só em APK debuggable e cache privado: valida pacote/item/ajustes e reabre a interface sem converter nem salvar. O snapshot completo inicial deixou de estar disponível; os ajustes numéricos conhecidos foram recompostos. Havia duas cópias do mesmo vídeo, verificadas por SHA-256; a cópia mais recente foi reaberta, com nome/emojis do cadastro salvo. Não foi recuperada a rolagem anterior. O catálogo não foi alterado para restaurar o editor.

Na execução normal final da 1.4.0, a inspeção somente de leitura confirmou início 27,40 s, duração 10 s, zoom 2, currentTime=27.4, readyState=4, seeking=false, paused=true e error=null. A página ficou aberta para o usuário testar o toque real no botão. O áudio não foi iniciado automaticamente.

## Estimativa anterior à conversão — versão 1.4.0

Modelo local e próprio em size-estimate.js. Usa quantidade de quadros, qualidade, interseção da mídia com o quadro 512×512 e um indicador simples de textura. Esse indicador lê três patches 48×48 do quadro que o player já decodificou; não faz seeks, não lê o vídeo inteiro e não usa encoder. O valor inicial é deliberadamente aproximado. Com medições do mesmo original, escala por número de quadros, qualidade e área visível; mudanças de trecho/enquadramento ampliam a incerteza. As faixas são heurísticas, não limites garantidos ou intervalos estatísticos. Nenhuma precisão geral foi estabelecida em um corpus de vídeos.

O áudio considera bitrate alvo, duração e overhead de páginas Ogg de 20 ms, com margem para VBR. É estimado separadamente dos 500 KB da imagem. A previsão não modifica FPS, resolução, qualidade ou áudio e não dispara ações da ponte Android. O resumo permanece visível junto ao botão de salvar; o cartão completo fica nos controles de FPS/qualidade.

SizeHistory guarda no máximo seis medições por original em SharedPreferences privadas, com bytes e ajustes numéricos. Resultados bem-sucedidos e acima do limite são registrados depois de uma tentativa explícita. Não altera metadados/exportação dos pacotes para guardar essas medições. Preferências não acompanham o APK ou as fontes. Nome, descrição, pixels, áudio e conversas não fazem parte do histórico.

Validação efetivamente executada:

- assembleDebug/assembleDebugAndroidTest, dez JUnit e lintDebug passaram: zero erros e o aviso conhecido SetJavaScriptEnabled.
- 28 testes Node passaram: seis do prompt, sete de geometria, seis de reprodução e nove de estimativa. Incluem coalescência/buscas em voo, evento antigo de posição, reload após erro, descarte, redução de FPS/qualidade/duração, áudio independente, enquadramento, dados inválidos e incerteza ao mudar o trecho.
- Regressão numérica com duas medições anteriores do vídeo autorizado: a previsão calibrada usando 831.194 bytes em 12 FPS/qualidade 50 ficou a menos de 10% dos 352.838 bytes medidos em 6 FPS/qualidade 35, com o mesmo trecho/enquadramento. É um exemplo de calibração usado no desenvolvimento, não um teste estatístico cego ou garantia para outros arquivos.
- 21 testes instrumentados passaram no celular Android 16 arm64 em 14,239 s. Os dois novos de histórico verificam persistência, limite de seis amostras, separação de originais, ausência de rótulos e tolerância a entradas inválidas. Os demais incluem reprodução, fetch por faixa, decoder, cancelamento, importação/provedor e permissões.
- Depois do ajuste final do cartão/resumo, o teste de layout/carregamento dos módulos foi repetido e passou em 0,951 s. WebView dentro da área segura: (0,120)–(1220,2570). O teste de vídeo privado passou em 3,714 s antes desse ajuste visual; o caminho de reprodução não foi alterado depois.
- Navegador com ponte de teste, 393×852 e 320×640: estimativa inicial, atualização de 12→11 FPS sem conversão, medição simulada de 834,8 KB tornando-se referência, redução para 7 FPS atualizando a previsão e mudança de 32→16 kbps reduzindo a previsão de áudio no rodapé. Cartão e sliders na mesma tela; resumo sempre visível. Nenhum erro de console ou overflow horizontal observado. A ponte não mede conversão real.
- APK final: assinatura v2 e alinhamento ZIP de 16 KB validados. Instalado por atualização, preservando a biblioteca. Módulos de estimativa/reprodução carregaram pelo interceptador de recursos do WebView.

A confirmação manual do botão de reprodução e da pinça física continua pendente. A estimativa ainda precisa de uso com conteúdos variados para avaliar e melhorar a calibração. O resultado exato continua sendo medido na conversão. O app foi deixado aberto, sem servidor de prévia ou emulador; nenhuma mídia privada ou recuperação do editor acompanha a distribuição.


## Precisão por amostragem real — versão 1.5.0

O usuário observou que as faixas iniciais da 1.4.0 eram amplas demais. O refinamento novo mede dados do encoder, em vez de apenas estreitar a faixa anterior. A prévia imediata foi mantida com indicação de baixa precisão; o botão Refinar estimativa executa a análise explicitamente, sem bloquear os controles ou converter/salvar uma figurinha.

MediaEngine.probeSize usa o mesmo FrameSource, enquadramento em 512×512, FPS, qualidade e encoder WebP de produção. Cinco janelas uniformemente distribuídas têm entre quatro e oito quadros consecutivos cada. SizeProbe inspeciona os chunks ANMF, separa primeiro quadro/contêiner e estima o custo marginal por quadro. A média ponderada das janelas projeta o trecho; a variabilidade entre elas determina a margem (piso de 10%, teto de 35%). Não é um intervalo estatístico validado. Trechos com até 32 quadros ou amostras quase sem movimento usam medição completa da imagem para evitar extrapolação frágil. Os bitmaps são liberados a cada quadro; não se mantém o vídeo inteiro em memória.

O áudio é codificado integralmente para um Opus temporário pelo mesmo caminho da conversão, inclusive normalização/corte/bitrate; mede seus bytes e apaga o arquivo. O corte do som original usa o mesmo arredondamento em milissegundos do corte visual. Isso é medição de áudio, não previsão por bitrate. Nenhum microfone é aberto.

Valores de conversões anteriores com imagem/configuração exatamente coincidentes são exibidos como medidos, com mínimo=máximo. Não se aplicam as faixas antigas a algo já medido. Análises são cacheadas separadamente, com assinatura de corte/FPS/qualidade/zoom/posição; áudio tem assinatura independente de origem/corte/bitrate/normalização. Um resultado antigo não aparece como preciso após mudar os ajustes. Nenhuma estimativa por amostra é inserida no histórico de conversões reais como se fosse uma medição completa.

Comparação no celular Android 16 arm64, com o vídeo autorizado e saídas completas em biblioteca de teste isolada. Todos os trechos abaixo têm 9,99 s. Os casos do teste não reutilizam conversões para fazer a previsão: primeiro fazem as amostras, depois codificam a referência inteira.

| Início / FPS / qualidade / zoom | Previsto (bytes) | Completo (bytes) | Erro absoluto | Quadros analisados / total | Análise com áudio |
|---|---:|---:|---:|---:|---:|
| 0 s / 12 / 50 / 1× | 830.115 | 831.194 | 0,13% | 30 / 120 | 4,246 s |
| 0 s / 6 / 35 / 1× | 351.880 | 352.838 | 0,27% | 20 / 60 | 3,383 s |
| 27,4 s / 12 / 50 / 2× | 656.306 | 658.530 | 0,34% | 30 / 120 | 4,496 s |
| 15 s / 8 / 35 / 1× | 351.771 | 375.916 | 6,42% | 20 / 80 | 3,478 s |

O teste privado completo passou em 45,475 s, incluindo as quatro conversões de referência. Áudios medidos: 54.455 bytes nos dois primeiros casos, 54.674 no terceiro e 54.689 no quarto. A margem exibida foi ±10% nesses quatro casos. Não se pode generalizar esse resultado a todos os vídeos, principalmente com cenas rápidas entre as janelas.

A mesma matemática e o JNI foram exercitados primeiro no Windows com cinco referências completas: dois ajustes de cada um de dois trechos/enquadramentos do vídeo autorizado e um testsrc2 sintético. Erros absolutos: 2,834%, 0,636%, 0,407%, 1,465% e 0,179%. O tempo só de codificação das amostras no host foi 293–600 ms; não inclui decodificação e não deve ser comparado diretamente ao tempo do telefone. Os RGBA privados usados pelo teste foram temporários e não acompanham a distribuição.

Validação da 1.5.0:

- assembleDebug/assembleDebugAndroidTest, 14 JUnit e lintDebug passaram: zero erros e o aviso conhecido de JavaScript habilitado. Quatro JUnit novos verificam distribuição das janelas, projeção do custo marginal, margem por variabilidade e limites de chunks inválidos.
- 32 testes Node passaram. Novos casos: tamanho já medido sem faixa, amostras válidas apenas para ajustes coincidentes, invalidação do áudio ao mudar sua assinatura e reutilização do áudio de uma conversão conhecida.
- 24 instrumentados passaram no celular em 16,577 s. Incluem medida exata de imagem curta versus conversão completa, tamanho de áudio idêntico e ausência de arquivos residuais; cancelamento do encoder; cache separado de análises, limite e invalidação por enquadramento. Os testes anteriores de playback, Range, área segura, importação/provedor e permissões continuaram passando.
- Os dois testes de medição foram repetidos após alinhar o arredondamento do áudio e passaram em 2,021 s. O início fracionário 0,2004 s conferiu equivalência com o arredondamento da conversão.
- Teste opt-in da interface atual: disparou o refinamento sem salvar mídia, verificou state.busy=false e slider habilitado, aguardou resultado e depois mudou FPS/zoom durante uma segunda análise, verificando cancelamento e preservação da edição. Passou em 2,858 s na repetição final. O resultado original ficou no cache; a análise cancelada não substituiu uma medição válida.
- Revisão no navegador com ponte simulada, 393×852 e 320×640: progresso sem overlay global, ajuste de FPS durante a análise cancelando o pedido, resultado em ~830,1 KB (±10%) e áudio 54,5 KB medido; resumo fixo e ausência de erro de console/overflow. Essa ponte não mede precisão nem codifica mídia.
- APK instalado por atualização, assinatura v2 e alinhamento ZIP para páginas de 16 KB validados.

A sessão do usuário foi reaberta com início 27,4 s, duração 10 s, zoom 2, posição central, **15 FPS e qualidade 31**, preservados do snapshot mais recente. Não foi redefinida para os ajustes antigos do benchmark. O resumo observado foi **642,5 KB — medido**, com áudio de 54,7 KB; havia uma medição real coincidente para a imagem. Player readyState=4, seeking=false, paused=true e error=null. O tamanho medido é uma observação anterior dessa configuração; a previsão por amostras é identificada separadamente. Não houve envio ao WhatsApp, captura de microfone ou acesso a conversas. Biblioteca e últimas figurinhas válidas foram preservadas.


## Ajuste automático e análise em repouso — versão 1.6.0

O botão Refinar estimativa foi removido. IdleAnalysis aguarda 1,4 s sem mudanças, agrupa pedidos pela assinatura visual/áudio e adia o trabalho enquanto o vídeo reproduz/busca, há gravação, operação ou app oculto. Não faz varredura de FPS na importação. Editar cancela a análise anterior; resultados com token ou assinatura antigos não são aplicados. Uma tentativa com erro não entra em loop de repetição. Terminal nativo é enviado depois de liberar o estado de análise, permitindo encadear cancelamento e ajuste sem corrida.

Ajustar para caber em 500 KB é explícito e não grava no catálogo. AutoFit guarda até 12 quadros enquadrados em memória e compara quatro níveis de detalhe (512, 384, 256 e 128) e até três qualidades por nível. A nota visual usa SSIM local de luminância e erro de cor/alfa, com peso no primeiro plano, sobre o primeiro quadro de cada janela. É uma heurística limitada, não uma busca global de qualidade perceptual/temporal. A predição tem folga interna de 10%; essa folga não garante o limite. FPS é mantido na primeira busca e reduzido por etapas somente quando ela não encontra opção viável. A redução de detalhe usa filtro bilinear em downscale/upscale, mantendo o mesmo corte e saída 512×512.

Toda opção final passa por codificação completa e checagem de tamanho <=500.000 bytes, canvas 512×512 e pelo menos dois quadros. Há limite de sete verificações completas e cancelamento entre quadros/amostras. Uma falha preserva o editor e pede corte menor. FitCache mantém no máximo duas imagens privadas verificadas, com chave de origem e ajustes visuais incluindo detailSize. Salvar com a mesma chave reutiliza os bytes e processa o áudio normalmente. O seletor manual também oferece 448, 320 e 192 px. Alterar áudio não invalida imagem; a medida de áudio pode ser reaproveitada de outra análise com a mesma assinatura.

No vídeo autorizado, início 31,14 s, duração selecionada 10 s (saída 9,99 s), zoom 1,9, centro, entrada 26 FPS/qualidade 80:

| Comparação completa | Bytes da imagem |
|---|---:|
| 13 FPS, qualidade 20, detalhe 512 px | 507.746 |
| 13 FPS, qualidade 20, detalhe 384 px → 512×512 | 464.102 |

Nesse caso, reduzir detalhe economizou 8,6% e permitiu caber no limite. Não demonstra superioridade para todo vídeo; há suavização da imagem e o upscale não recupera detalhe. A primeira implementação levou 47,340 s e fez três verificações completas. Após aplicar a folga à seleção, o teste final escolheu os mesmos 13 FPS/qualidade 20/detalhe 384, fez uma verificação completa e levou **17,365 s**. O salvamento isolado com cache levou **3,033 s**, incluindo áudio de 54.629 bytes. Configurações de corte, posição, zoom e áudio foram preservadas. Esses resultados foram medidos em biblioteca temporária e removida; não salvaram figurinha na biblioteca do usuário.

Uma execução intermediária, sem Activity de teste em primeiro plano, terminou com timeout no decoder de áudio ao verificar o salvamento. O teste opt-in passou a manter a Activity visível e a tela ativa, como a interface de produção durante análise/conversão; não se ampliou o timeout de produção. A execução final em primeiro plano passou em 21,464 s, incluindo ajuste, checagens e áudio. Não há garantia de conversão em segundo plano; sair do app cancela a análise/ajuste.

Validação final: build assembleDebug/assembleDebugAndroidTest, 16 JUnit, 37 Node e lintDebug passaram (zero erros e o aviso conhecido de JavaScript habilitado). Os Node novos cobrem debounce, bloqueio por reprodução/trabalho, ausência de repetição sem mudança/retomada, descarte de timers e invalidação por detalhe com áudio reaproveitável. Os dois JUnit novos verificam a comparação visual e pixels transparentes. Os **27 instrumentados** passaram em **18,543 s**; incluem canvas preservado, cache limitado e separado por origem/detalhe, cancelamento sem imagem/catálogo e equivalência binária ao salvar a imagem já ajustada. A área segura e as regressões de reprodução, importação/provedor e áudio continuaram passando.


O teste opt-in da interface com o editor autorizado passou em **14,509 s**. Sem clicar em Refinar, mudar qualidade iniciou análise automaticamente; state.busy ficou false e o slider habilitado. Depois, o botão de ajuste verificou um corte temporário de 0,6 s, exibiu o botão de prévia, carregou a imagem real em 512 px pelo interceptador privado e voltou ao editor preservando o corte. Não houve overflow horizontal no conteúdo do editor. Não houve salvamento no catálogo, gravação de voz ou envio ao WhatsApp durante esse teste. A edição temporária do teste foi descartada na restauração final.

APK final: assinatura v2 e alinhamento ZIP de 16 KB validados. Instalação por atualização (1.6.0/versionCode 11), preservando biblioteca. Editor restaurado em 31,14 s, duração 10 s, zoom 1,9, 26 FPS e qualidade 80; player pronto (readyState 4), sem busca pendente ou erro e pausado. O teste não aplicou sua opção ajustada à edição do usuário.


## Exclusão acessível por figurinha — versão 1.6.1

Lixeira disponível no cartão de cada figurinha (incluindo rascunhos), ao lado de Editar/Ajustar. A prévia e Editar → Detalhes também oferecem Excluir figurinha do pacote. A confirmação mostra figurinha e pacote, com Excluir e Cancelar. Voltar/fechar a confirmação preserva o editor, inclusive ajustes não salvos, e reinicia sua análise automática quando necessário. A confirmação retém IDs explícitos para não depender do pacote selecionado posteriormente. Abrir o diálogo cancela análise/ajuste e remove timers/listeners do player antes de substituir seus controles. Nada é removido antes de confirmar.

PackStore.removeSticker rejeita ID inexistente, persiste a remoção e informa quando substituir capa derivada da figurinha removida. O worker escolhe outra figurinha como capa e usa o checkpoint existente em caso de falha. Na última exclusão, limpa a referência de capa. prune continua preservando mídias/originais referenciados por outros itens. O pacote permanece na biblioteca mesmo vazio; os requisitos para adicionar ao WhatsApp continuam indicados. Não se fazem operações no WhatsApp nem se apagam mensagens já enviadas.

Build e lint passaram (zero erros, um aviso conhecido); 16 JUnit e 37 Node passaram. Os 29 instrumentados passaram em 20,160 s. Os dois novos casos usam apenas mídia sintética e biblioteca de teste: remoção/persistência/capa, limpeza de mídia não referenciada, fonte compartilhada preservada, ID inexistente sem mutação, pacote vazio; e confirmação/cancelamento/Voltar com editor preservado e exatamente um pedido para o par pacote/figurinha escolhido. A ponte de envio da confirmação é interceptada no teste de interface: nenhuma figurinha real do usuário foi apagada.

Após adequar os controles do cartão a telas estreitas, o teste de interface foi repetido com WebView de 320 px e passou em 2,627 s, verificando ausência de overflow no cartão e de sobreposição entre Editar e lixeira. APK 1.6.1/versionCode 12 instalado por atualização, preservando a biblioteca. A edição mais recente foi capturada antes da atualização para restauração: início 4 s, duração 8,34 s, zoom 1,7, pan −0,5/−2,3, 20 FPS, qualidade 38 e áudio 32 kbps. Não se restauraram os ajustes antigos do outro vídeo.


## Título editável e prévia conjunta — versão 1.6.2

O título no cartão, no topo da prévia e no topo do editor abre Renomear figurinha. Salvar nome envia apenas packId/stickerId/label. PackStore.renameSticker valida o nome, atualiza o item e persiste sem passar por MediaEngine; o teste confirmou os mesmos bytes da imagem e os demais metadados do item. Cancelar/Voltar mantém os ajustes não salvos do editor, incluindo zoom. O retorno após sucesso atualiza o título e o campo Detalhes. O contexto conserva IDs explícitos, sem depender de uma seleção posterior. Nome não é convertido em caminho de arquivo.

A causa da prévia dessincronizada era o uso de img com WebP animado rodando automaticamente, separado de audio com controles próprios. A prévia salva usa agora canvas + ImageDecoder e um único botão de reprodução. Abre no primeiro quadro pausado. Um parser RIFF/ANMF verifica limites dos chunks e extrai as durações; o quadro vem da posição atual do áudio, sem somar deltas de temporizadores. Com áudio menor que a imagem, o restante visual termina no mesmo relógio; com áudio maior, segura o último quadro. Pausar congela os dois; novo toque reinicia os dois em zero. Não há loop automático. Sem áudio, um relógio monotônico conduz uma execução. Cada VideoFrame é fechado após o desenho; os pedidos de decodificação são serializados e posições ultrapassadas não desenham quadros antigos. Fechar aborta fetch, timer e decoder; sair do app pausa a mídia. O player do original também rejeita play espontâneo sem intenção de reprodução.

A versão inicial com requestAnimationFrame atrasou no navegador de teste: 10 divergências em 15 observações. O agendamento passou a usar um timer de 33 ms, sempre consultando a posição do áudio; não há acúmulo de atraso por intervalo. No ensaio final, uma animação sintética local alternava vermelho, azul e verde a cada 400 ms, com Opus de 1,2 s. Um observador de teste lia o pixel central a cada 40 ms e comparava a cor com audio.currentTime, descartando observações a até 100 ms das transições. Duas execuções deram **30 observações e zero divergências**. A prévia permaneceu vermelha e com áudio pausado/posição zero antes do toque. Reiniciar voltou a vermelho/zero, e terminar deixou verde/pausado. Esse teste valida o relógio de software; não mede latência acústica física de alto-falante ou Bluetooth.

ImageDecoder é testado por disponibilidade. No WebView antigo do emulador, o primeiro quadro é exibido e a reprodução animada fica desabilitada com orientação para atualizar o WebView; não se volta à animação muda fora de sincronia. O teste instrumentado confirmou esse ramo em 1,284 s, incluindo quadro parado, áudio pausado e descarte ao fechar. A API/estrutura usadas foram conferidas na documentação [ImageDecoder](https://developer.mozilla.org/en-US/docs/Web/API/ImageDecoder) e no [formato WebP/RFC 9649](https://www.rfc-editor.org/rfc/rfc9649.html). Não há dependência de rede no APK e nenhum arquivo foi enviado para essas páginas.

Verificação efetivamente executada:

- assembleDebug, assembleDebugAndroidTest, 16 JUnit e lintDebug passaram; zero erros e um aviso conhecido de JavaScript habilitado.
- 47 testes Node passaram, sem ignorados. Os novos cobrem ausência de autoplay, início conjunto, relógio do áudio durante buffering, pausa/reinício, áudio curto, execução silenciosa, descarte com Promise atrasada, leitura segura de ANMF, fechamento de VideoFrame/decoder e bloqueio de play espontâneo do original.
- A suíte de 31 instrumentados passou no emulador Android API 30 x86_64 em 12,947 s. Os casos novos verificam persistência do nome sem conversão e ida/volta pelo título sem perder zoom ou iniciar vídeo. O teste adicional de prévia passou como descrito acima. Emulador com WHPX, janela e áudio de sistema desativados; nenhum ajuste de volume do computador.
- Navegador atual com ponte de teste e mídia sintética: reprodução conjunta e reinício, renomeação pelo título retornando à prévia em zero/pausada, ausência de erros de console e layout sem overflow horizontal em 320×640. A ponte simula a persistência; persistência real foi testada no Android.

O celular não estava conectado. mDNS anunciou [endereço de depuração omitido], mas o endpoint recusou conexão; o endpoint antigo também não estava acessível. A versão 1.6.2 **não foi instalada no telefone nesta etapa**. O APK e as fontes estão preparados para atualizar por install-r quando houver um endereço válido. Não se restaurou um snapshot antigo no celular nem se renomeou/removeu uma figurinha real do usuário. Não houve gravação de microfone, envio ao WhatsApp ou leitura de conversas. A confirmação perceptual de animação/áudio no telefone permanece pendente.


## Salvamento seletivo — versão 1.6.3

MediaPlan separa as entradas efetivas de imagem e áudio. A imagem inclui origem, tipo, corte em milissegundos (limitado à duração disponível/9,99 s), FPS, qualidade, zoom, posição e detalhe. Estáticas ignoram parâmetros de vídeo/qualidade que o encoder estático não usa. O áudio tem sua própria identidade de origem, início/fim em microssegundos, bitrate e normalização; o áudio original segue o corte do vídeo, e o externo usa seu corte independente. O estado anterior é capturado antes de associar um novo som, para não comparar a nova origem consigo mesma.

MediaEngine reutiliza o arquivo salvo válido com a mesma identidade, mantendo nome/bytes. Não inspeciona ou decodifica o vídeo original num salvamento só de metadados. Nova imagem ou novo áudio é processado de forma independente. Mute remove a associação, sem codificar a imagem. Arquivo visual perdido/inválido pode ser reconstruído. A cache do ajuste passou a usar coordenadas exatas, evitando reaproveitar um ajuste após uma pequena alteração visual que antes era arredondada. Mudanças só de nome/emojis/áudio não regeneram a capa nem repetem entradas do histórico de imagem. O progresso distingue Salvar alterações, Atualizar o áudio e Converter a imagem; o botão não promete conversão para toda edição.

Build, 16 JUnit, 47 Node e lint passaram. Os 38 instrumentados passaram no emulador API 30 em 17,154 s e no celular Android 16 arm64 em 32,788 s. Seis testes novos verificaram os arquivos reais: metadados com o original removido, áudio/bitrate e mute com imagem preservada, FPS/enquadramento com áudio preservado, corte do original atualizando ambos, voz substituída com corte independente, reconstrução de imagem ausente e parâmetros de vídeo irrelevantes para estática. Os bytes dos arquivos reutilizados foram comparados e permaneceram idênticos.

No celular, a etapa MediaEngine do salvamento de metadados levou 1 ms; esse número não inclui persistência do catálogo nem atualização da tela. O teste de ponte opt-in no emulador passou em 2,356 s: acionou Salvar pelo editor nativo, persistiu nome/emojis, verificou eventos imageRendered=false/audioEncoded=false e somente operação metadata, mantendo os mesmos nomes de imagem, som e capa. Usou apenas um pacote sintético temporário, removido ao final. Nenhuma figurinha real foi editada/removida por esses testes.

A 1.6.3/versionCode14 foi instalada por atualização no celular. O teste de prévia no aparelho também confirmou ImageDecoder/audio clock, cobrindo a correção de reprodução da 1.6.2. Antes da manutenção o usuário estava na visualização de um pacote, sem editor, gravação, operação ou áudio pendente. Foi preparada a recuperação dessa visualização, sem aplicar o snapshot antigo do outro vídeo.

## Avisos sem bloquear controles e ajuda de idioma — versão 1.6.4

O aviso anterior era uma camada larga com z-index alto sobre os botões inferiores, durando 6,5 s e sem gesto de descarte. Agora há uma linha própria no topo do layout. A área principal rola abaixo do cabeçalho, e o topo dos painéis/overlay acompanha a altura real do aviso; não se coloca a mensagem por cima do conteúdo. ResizeObserver acompanha quebras de linha/redimensionamento. Tocar no texto ou no botão Fechar aviso fecha e limpa o timer. Avisos curtos duram 3,2 s; longos continuam 6,5 s. O anúncio acessível usa status/polite.

O usuário informou as frases “Tap to send a sticker. Updating this pack may add, remove or reorder stickers.”. O destino nativo do botão continua explicitamente com.whatsapp/com.whatsapp.w4b e ENABLE_STICKER_PACK. A tela pertence ao WhatsApp. Foi adicionada ajuda em português no pacote com a tradução dessas frases, sem uma confirmação intermediária e sem mudar configurações do WhatsApp. O texto da tela externa não foi substituído, e não se deve afirmar que o idioma desse aplicativo foi alterado.

Build e lint passaram (zero erros e o aviso conhecido de JavaScript habilitado); 16 JUnit e 47 Node passaram. Os 39 instrumentados passaram no emulador API 30 em 22,846 s. O novo teste verifica aviso acima do cabeçalho e fora da área do painel, hit test de um botão durante o aviso, fechamento no texto e no ×, remoção do espaço reservado e desaparecimento automático.

No navegador de teste em 320×640, o aviso ocupou 57 px; o topo do modal ficou em 57 px, sem sobreposição nem overflow horizontal. Cancelar continuou acessível, e tocar no texto do aviso o fechou com modalTop=0. A ajuda em português expandiu normalmente no conteúdo rolável. Nenhum erro/aviso de console foi observado. Essa ponte simula operações; a validação nativa dos avisos foi realizada no emulador.

APK da 1.6.4: assinatura v2 e alinhamento ZIP para páginas de 16 KB verificados. Fontes e hashes atualizados, sem mídia privada, recuperação de sessão ou chave de assinatura. Após ativar a depuração Wi-Fi, a 1.6.4 foi instalada por atualização no telefone; não foi efetuada alteração no idioma do WhatsApp.


A 1.6.4/versionCode15 passou nos **39 testes instrumentados do celular Android 16 arm64 em 36,781 s**, incluindo a faixa de avisos (espaço reservado, hit test, toque no texto/× e expiração), a reutilização seletiva e a prévia com ImageDecoder/audio clock. Nenhum teste foi ignorado. A tela do pacote que estava aberta foi capturada antes da instalação e restaurada depois; a verificação somente de leitura confirmou o mesmo pacote, página Biblioteca, sem operação, editor ou gravação pendente. Não foi aplicado um snapshot antigo de outro vídeo. Não foi necessário forçar o encerramento do app para restaurar a visualização.

Leitura da configuração pública de idiomas do Android: sistema pt-BR e nenhuma lista de idiomas específica imposta pelo Android para com.whatsapp. Isso não permite concluir o idioma de configurações internas do WhatsApp. Não houve mudança de idioma, inspeção de preferências privadas desse aplicativo, leitura de conversas ou toque em figurinhas/envio/atualização de pacotes no WhatsApp nesta validação.

## Figurr: identidade e sistema visual — 1.7.0 / 16, 14/12/2026

Nome visível alterado para **Figurr**. Marca vetorial própria: F em uma superfície dobrada, lettering Manrope ExtraBold. Paleta de púrpura `#7138D3`, ameixa, lavanda e damasco; cores semânticas independentes para sucesso, atenção e erro. Fonte local com licença OFL integral, tokens JSON/CSS gerados, ícone adaptativo/monocromático e abertura Android. Aplicado à biblioteca, importação, editor, áudio, avisos, painéis e navegação existentes. Pacote interno, provedor, biblioteca, conversores e permissões foram preservados.

O kit em `design/` inclui guia HTML offline, SVGs em contornos e variantes, prancha PNG, ícone da loja 512×512 RGBA e banner 1024×500 RGB. A geração determinística não envia conteúdo a um serviço de imagens nem inclui mídias do usuário. O relatório mede 11 pares de texto ≥4,5:1 e quatro pares de borda/foco ≥3:1. Isso não representa certificação completa das telas. O tema aplicado é claro; assinatura inversa disponível para peças escuras.

Validação realizada:

- Build Android e lint concluídos: zero erros; apenas o aviso já conhecido de JavaScript habilitado no WebView local.
- **16 JUnit e 47 Node** passaram, sem testes ignorados.
- **39 instrumentados no celular Android 16 arm64 passaram em 36,409 s**. O teste de layout agora também verifica nome do app, carregamento real da fonte pelo FontFaceSet e da imagem SVG através das rotas locais, e ausência de overflow horizontal. Área segura: WebView `0,120..1220,2570`, igual aos limites seguros informados pelo sistema.
- Após os ajustes finais de contraste da borda/foco, teste direcionado no **emulador API 30 x86_64 passou em 1,709 s**. Verificou também a inflação do ícone adaptativo com a tag monocromática em Android anterior ao 13. WebView `0,36..480,960`, dentro da área segura.
- Navegador: biblioteca e editor em 320×640, sem overflow horizontal; troca para Áudio e fechamento do editor funcionaram. Guia em desktop e 320×640, sem imagens quebradas, erros ou avisos de console; campo e seleção demonstrativos funcionaram. Conteúdo da ponte de demonstração é sintético e não mede a conversão real.
- APK final instalado por atualização no celular, preservando a biblioteca. A tela aberta mais recente (Criar e importar) foi capturada antes da última atualização e restaurada depois. Leitura final confirmou `title=Figurr`, Manrope carregada, ícone carregado, sem overflow, operação, gravação ou som pendente, e visualização correspondente ao estado preservado. Nenhum snapshot antigo de outro vídeo foi aplicado.

A primeira execução instrumentada ficou aguardando `startActivitySync` porque a tarefa já estava aberta. Foi encerrada pela atualização seguinte e não foi contada como aprovada. Os testes de layout/prévia passaram a solicitar uma instância em tarefa própria (`MULTIPLE_TASK`) e finalizá-la no teardown; a suíte completa seguinte concluiu com os 39 resultados aprovados acima. Essa alteração é apenas do harness de testes.

Não houve publicação na Play Store, envio de mensagens, adição/atualização de pacotes no WhatsApp ou alteração do idioma de outros apps nesta etapa. APK final: assinatura v2 e alinhamento ZIP para páginas de 16 KB aprovados. ZIPs de fontes/identidade passaram na verificação de integridade; fonte e formatos das artes foram conferidos, e hashes SHA-256 foram gerados. As fontes de distribuição excluem caches, chave de assinatura, snapshots e mídia privada. Servidor de QA, emulador, daemon Gradle e forwards desta etapa foram encerrados; a depuração Wi-Fi do usuário continua habilitada.

## Cabeçalho e três idiomas — 1.7.1 / 17, 14/12/2026

Removida a frase **Tudo no seu celular** do canto superior direito, incluindo seu ponto e o estilo correspondente. A frase no texto do destaque inicial foi preservada, conforme o escopo solicitado. O app agora usa português, inglês ou espanhol no mesmo APK, com resolução do idioma do Android, alternativa em português e seletor persistente em Sobre. Não altera o idioma do WhatsApp ou do Android.

Catálogo offline compartilhado de **569 mensagens por idioma** para telas e Java; bootstrap local informa a preferência antes do primeiro render. Nomes, autores, descrições, arquivos e mídia existentes não são percorridos nem traduzidos. Formatos de tamanho/duração seguem o idioma; valores internos dos inputs e coordenadas permanecem numéricos. O gerador de prompts orienta o idioma do texto da arte e localiza suas instruções, mantendo esquema, caminhos e entradas personalizadas. Controles fornecidos pelo Android/WebView e documentos originais de licença seguem suas próprias regras de idioma. Ver `LOCALIZATION.md`.

Validação final:

- **53 testes Node e 16 JUnit passaram**, sem ignorados. Incluem correspondência do catálogo nativo/JS gerado, variantes regionais, fallback, parâmetros, preservação de conteúdo de usuário e esquemas/arquivos dos prompts.
- Build e lint concluídos, zero erros e somente o aviso conhecido de JavaScript habilitado no WebView local.
- **40 instrumentados no celular Android 16 arm64 passaram em 42,739 s**; **40 no emulador API 30 x86_64 passaram em 24,848 s**, sem ignorados. O teste novo usa o seletor e a ponte reais para inglês/espanhol/português, confirma preferência persistida, recarrega o WebView e valida mensagem nativa no idioma escolhido. Restaura a preferência anterior no finally. A suíte também verifica corte de vídeo, cancelamento de exclusão com ajustes preservados, prévia sincronizada, conversão e reutilização de mídia.
- Navegador de demonstração: inicial/biblioteca em inglês, troca para espanhol em Sobre, pacote e editor de imagem/áudio em espanhol, guia de IA com padrões/instruções em espanhol. Em 320×640, sem overflow horizontal ou erros/avisos de console. O título da coleção e sua ação foram ajustados para caberem juntos em espanhol. Os nomes e mídias de demonstração permaneceram como estavam. Não houve gravação ou envio nessa conferência.
- APK final **1.7.1/versionCode17** instalado por atualização no celular. A visualização atual foi preservada e restaurada após os testes. Leitura final confirmou Figurr, Manrope/ícone carregados, slogan ausente do cabeçalho, idioma pt com opção system, sem overflow, operação, gravação ou som pendente e mesma visualização preservada.

Ocorrências corrigidas durante a validação: a primeira suíte no telefone teve um timeout de decodificação de áudio enquanto o aparelho estava em repouso. Após o usuário desbloquear, a execução final completa acima passou. Foi identificado e corrigido um conflito entre o helper de tradução e a variável de seleção do corte; o cancelamento da exclusão e o player voltaram a passar. O WebView antigo do emulador não implementa `Object.hasOwn`; a tradução usa `hasOwnProperty.call`, com teste de regressão. As verificações de progresso que dependiam literalmente do português foram adaptadas à mensagem localizada; não se alteraram os critérios de quantidade de tentativas ou reaproveitamento dos arquivos. Nenhuma execução incompleta/falha anterior foi contada como aprovação.

Nenhuma biblioteca de runtime ou permissão foi adicionada. A análise e migração de autoria usaram acorn apenas em `work/android-tools`, fora do APK e do ZIP de fontes. Sem chamadas a serviços externos de tradução, conteúdo privado nos artefatos ou operações no WhatsApp nesta etapa.

Entrega final: APK 1.7.1 com assinatura v2 e alinhamento ZIP de 16 KB aprovados; ZIP de fontes com integridade aprovada e hashes SHA-256 atualizados. A versão 1.7.0 foi preservada no arquivo local de builds anteriores. Servidor QA, emulador API 30, daemon Gradle e forwards desta etapa encerrados. Depuração Wi-Fi mantida habilitada no telefone.
