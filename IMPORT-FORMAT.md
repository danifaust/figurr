# Formato aberto de importação

ZIP local, UTF-8, com um único `manifest.json` ou `contents.json`. Não use links remotos. Caminhos relativos ao JSON; nunca caminhos absolutos ou `..`. Os exemplos distribuídos incluem estáticas com som, animadas com som, contents.json e ZIP sem manifesto, além de uma grade.

## Manifesto próprio, versão 1

```json
{
  "format": "figurinhas-audio",
  "version": 1,
  "name": "Reações",
  "author": "Você",
  "cover": "assets/capa.png",
  "stickers": [
    { "image": "assets/oi.png", "sound": "assets/oi.opus", "emojis": ["👋"], "label": "Oi!" },
    { "image": "assets/boa.png", "emojis": ["👍"], "label": "Boa!" },
    { "video": "assets/valeu.mp4", "emojis": ["😊"], "label": "Valeu!",
      "settings": { "start": 1, "duration": 5, "zoom": 1.2, "panX": 0, "panY": 0,
                    "fps": 12, "autoFps": true, "audioBitrate": 24, "normalize": true } }
  ]
}
```

`image` ou `video` é obrigatório por item; `sound`, capa, emojis, descrição e settings são opcionais. `sound` pode ser áudio de entrada em outro formato aceito; a saída será Opus. Sem sound, um vídeo usa o próprio áudio. `mute: true` desativa ambos. Para som externo, use `soundStart` e `soundDuration`. Zoom de 0,5 a 3; deslocamentos de −100 a 100; corte de 0,5 a 10 s; FPS 1–30; imageQuality 20–90; detailSize opcional em 512, 448, 384, 320, 256, 192 ou 128 (redução de detalhe com saída sempre em 512×512); audioBitrate 16–64 kbps. autoFps é um campo legado: não ativa tentativas automáticas na versão atual. Vídeos referenciados no manifesto são carregados como rascunhos e convertidos depois no editor, mantendo seus settings como valores iniciais. O campo `type` é informativo: a mídia real determina se o pacote é estático ou animado. O exemplo misto acima produz dois rascunhos; cada um precisa de pelo menos três itens para adicionar ao WhatsApp.

Para vários pacotes, use `{ "format": "figurinhas-audio", "version": 1, "packs": [ ... ] }`, com objetos de pacote no array (até dez pacotes no total da biblioteca).

## contents.json

```json
{"sticker_packs":[{"identifier":"reacoes","name":"Reações","publisher":"Você",
"tray_image_file":"capa.png","animated_sticker_pack":false,"image_data_version":"1",
"stickers":[{"image_file":"oi.webp","sound_file":"oi.opus","emojis":["👋"],"accessibility_text":"Oi!"}]}]}
```

Os arquivos podem estar em `reacoes/` ou ao lado do JSON. O exemplo abreviado tem um item; complete pelo menos três. Metadados editoriais (nome, autor, emojis, descrição e capa) são importados. As mídias são normalizadas localmente, portanto flags de formato não substituem a inspeção dos arquivos. Links comerciais/editoriais do manifesto oficial não são republicados pelo app.

## Como pedir seu pacote à IA

O caminho mais fácil é **Criar e importar → Montar prompt de IA**, dentro do app. O mesmo guia está em **Sobre → Guia e prompt para IA**.

1. Escolha um tema concreto: por exemplo, “Meu gato reagindo a situações do dia a dia”.
2. Descreva o estilo e as características que precisam continuar iguais em todas as figurinhas. Para usar uma referência, anexe essa imagem diretamente à ferramenta de IA e explique o que deve ser mantido.
3. Comece com três a seis figurinhas. Escolha estáticas ou animadas; animação exige uma ferramenta capaz de gerar os arquivos reais.
4. Prefira ZIP com arquivos individuais. Se a IA só fizer uma folha, escolha a opção de grade; o guia calcula linhas/colunas e informa quais células importar.
5. Para colocar sua voz, deixe “Vou gravar minha voz ou colocar depois”. Não é necessário pedir áudio à IA. A opção de sons só pede arquivos se a ferramenta conseguir produzi-los.
6. Toque em **Copiar prompt** e cole em uma IA que tenha geração de imagens e anexos. O texto inclui o manifesto completo para a quantidade escolhida, nomes de arquivos e validação final.
7. Baixe o arquivo real. No app, importe o ZIP sem extrair. Se forem imagens individuais, use Fotos e vídeos; se for uma folha, Imagem em grade.
8. Revise o pacote. Use **Editar → Áudio → Gravar minha voz**, salve e adicione ao WhatsApp.

### O que a ferramenta precisa entregar

No modo ZIP, um arquivo baixável com esta estrutura (exemplo de três estáticas):

```text
meu-pacote.zip
├── manifest.json
└── assets/
    ├── figurinha01.png
    ├── figurinha02.png
    └── figurinha03.png
```

Todos os caminhos do JSON devem corresponder a arquivos reais dentro do ZIP. As três entradas precisam representar mídias do mesmo tipo. A capa pode ser omitida; o app escolhe uma a partir da primeira figurinha. PNG transparente é aceito como entrada para estáticas: o app converte e comprime localmente. Não é necessário que a IA entregue um projeto Android, APK, uma chave ou uma conta de WhatsApp.

No modo grade, um PNG com células regulares, sem divisórias desenhadas, e a indicação das linhas, colunas, margem, espaço e células preenchidas. O manifesto não é usado nesse caminho. Os arquivos gerados precisam caber nos limites de importação documentados no README.

### Se a IA não entregar o esperado

- **Só veio texto descrevendo os arquivos:** peça os anexos reais. Uma descrição de ZIP não pode ser importada.
- **Link de download inexistente ou expirado:** peça um novo anexo; o app não baixa links remotos.
- **A IA não cria arquivos:** use uma ferramenta que gere imagens ou obtenha os desenhos individuais para importar.
- **Falta arquivo referenciado no JSON:** peça o ZIP completo com os caminhos corrigidos. Não substitua um arquivo por uma URL no manifesto.
- **Vieram estáticas e animadas misturadas:** peça dois pacotes separados, com pelo menos três itens em cada um.
- **A IA não consegue animar ou gerar áudio:** peça estáticas sem áudio e coloque sua voz no app.
- **Veio uma folha em vez de imagens separadas:** use Imagem em grade e confira as células antes de importar.

O arquivo `examples/PROMPT-PARA-IA.txt` contém um prompt completo, gerado pelo mesmo código do app, para seis estáticas sem áudio. `examples/manifesto-modelo.json` é apenas o modelo de metadados: não é um pacote pronto e exige as mídias correspondentes. Os ZIPs de demonstração da pasta examples têm os arquivos reais e podem ser importados.

O app não chama serviços de IA e não precisa de chave de API. Gerar o prompt não envia tema, estilo, foto ou voz para nenhum serviço. O conteúdo só é colocado na área de transferência quando você toca em Copiar; você escolhe onde colar.
