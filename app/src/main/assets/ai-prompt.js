(function (root) {
  'use strict';
  function build(input = {}) {
    const t = text => root.FigurrI18n ? root.FigurrI18n.translate(text, input.language) : text;
    const clean = (value, fallback, max) => String(value || fallback).replace(/[\u0000-\u001f]/g, ' ').trim().slice(0, max) || fallback;
    const theme = clean(input.theme, t('Reações do dia a dia'), 120);
    const style = clean(input.style, t('Ilustração cartoon expressiva, cores alegres, contorno branco e personagem consistente'), 350);
    const numericCount = Number(input.count ?? 6);
    const count = Math.max(3, Math.min(30, Number.isFinite(numericCount) ? Math.trunc(numericCount) : 6));
    const animated = input.type === 'animated';
    const grid = input.delivery === 'grid' && !animated;
    const sound = input.sound === 'ai' && !grid;
    const columns = Math.ceil(Math.sqrt(count)), rows = Math.ceil(count / columns);
    const stickers = Array.from({length: count}, (_, i) => {
      const stem = 'figurinha' + String(i + 1).padStart(2, '0');
      const item = {image: 'assets/' + stem + (animated ? '.webp' : '.png'), emojis: ['😀'], label: t('Reação ') + (i + 1)};
      if (sound) item.sound = 'assets/' + stem + '.wav';
      return item;
    });
    const manifest = {format: 'figurinhas-audio', version: 1, name: theme, author: t('Você'), type: animated ? 'animated' : 'static', stickers};
    const common = `${t("Crie um pacote de ")}${count}${t(" figurinhas de WhatsApp com o tema: ")}${theme}${t(".\nEstilo visual: ")}${style}${t(".\nUse reações diferentes e reconhecíveis, com identidade visual consistente. Se houver texto no desenho, use português do Brasil, frases curtas e letras legíveis. Não coloque nomes de arquivo, números de célula ou instruções dentro da arte.\nO fundo deve ter transparência real (canal alfa), sem desenhar um padrão quadriculado. Preserve uma margem segura para não cortar personagens ou frases.\n")}`;
    let prompt, steps;
    if (grid) {
      prompt = common + `${t("\nENTREGA: uma imagem PNG real para download, em grade regular de ")}${rows}${t(" linhas por ")}${columns}${t(" colunas. Tamanho total ")}${columns * 512}×${rows * 512}${t(" pixels, com cada célula de 512×512. Margem externa 0 pixels e espaço entre células 0 pixels. Não desenhe divisórias.\nPreencha exatamente as primeiras ")}${count}${t(" células, da esquerda para a direita e de cima para baixo. Se sobrarem células (nesta grade: ")}${rows * columns - count}${t("), deixe-as vazias e transparentes. Uma figurinha inteira por célula, sem ultrapassar sua borda.\nNão é necessário ZIP nem manifest.json neste modo. Não gere áudio: vou gravar minha própria voz depois, no app.\nAo entregar, informe também: linhas=")}${rows}${t(", colunas=")}${columns}${t(", margem=0, espaço=0 e células a selecionar=1 a ")}${count}${t(".\nSe sua ferramenta não conseguir produzir o PNG e as dimensões solicitadas, diga claramente a limitação e ofereça desenhos individuais. Não finja que anexou um arquivo e não substitua a entrega por uma imagem de exemplo ou por um link inexistente.")}`;
      steps = [`${t("Baixe o PNG gerado pela IA.")}`, `${t("No app: Criar e importar → Imagem em grade.")}`, `${t("Ajuste ")}${rows}${t(" linhas, ")}${columns}${t(" colunas, margem 0 e espaço 0. Selecione as primeiras ")}${count}${t(" células.")}`, `${t("Importe, revise e use Editar → Áudio para colocar sua voz. Depois adicione o pacote ao WhatsApp.")}`];
    } else {
      prompt = common + `${t("\nTIPO: ")}${animated ? t('somente animações, em WebP realmente animado, com movimento perceptível, repetição em loop e duração entre 0,5 e 10 segundos. Não use uma imagem estática renomeada.') : t('somente imagens estáticas PNG, preferencialmente em 512×512 pixels.')}
${animated ? t('Mantenha a imagem em 512×512 e busque até 500.000 bytes por animação. Se não tiver ferramenta de animação, avise e entregue PNGs estáticos em um pacote separado, atualizando type e os caminhos no manifesto.') : t('Mantenha cada imagem em 512×512. O app converte PNG para WebP e ajusta a compressão para o limite das figurinhas estáticas.')}
${sound ? t('ÁUDIO OPCIONAL: se você tiver ferramenta para gerar sons reais, entregue um WAV por figurinha, com duração de até 10 segundos. Se gerar MP3, M4A ou Opus em vez de WAV, ajuste os caminhos sound no JSON. Se não conseguir gerar o som, remova o campo sound dos itens correspondentes e informe isso; não invente arquivos. O app converte o áudio para Opus.') : t('ÁUDIO: não gere sons e não inclua o campo sound. Vou gravar minha voz ou escolher um arquivo no app depois.')}${t("\n\nENTREGA: um arquivo ZIP real para download, com manifest.json em UTF-8 na raiz e uma pasta assets/ contendo todas as mídias individuais. Não coloque as figurinhas numa folha ou colagem neste modo. Não inclua URLs, caminhos absolutos ou arquivos de credenciais.\nUse a estrutura abaixo. Preserve os nomes e caminhos dos arquivos; substitua apenas as descrições label e os emojis por reações apropriadas (1 a 3 emojis por figurinha). O nome e o autor podem permanecer como estão. A capa é opcional e pode ser omitida: o app cria uma automaticamente.\n\nmanifest.json:\n")}${JSON.stringify(manifest, null, 2)}${t("\n\nANTES DE ENTREGAR:\n1. Confira que o ZIP contém o manifest.json e exatamente ")}${count}${t(" imagens individuais do mesmo tipo.\n2. Todo arquivo referenciado em image ou sound precisa existir dentro do ZIP, no caminho e formato indicados. Não basta renomear uma extensão.\n3. Confirme que o JSON é válido, sem comentários e sem vírgulas extras. Não misture estáticas e animadas neste pacote.\n4. Entregue o ZIP como anexo real. Se não conseguir criar arquivos/compactar, diga isso claramente e ofereça as imagens individuais para download. Eu posso importá-las por Fotos e vídeos. Não finja que anexou o ZIP e não forneça links fictícios.\n5. Resuma o nome do arquivo entregue, a quantidade de figurinhas e se há animação ou áudio.")}`;
      steps = [t('Copie o prompt e cole em uma IA que consiga gerar e anexar arquivos.'), t('Baixe o ZIP real entregue pela IA. Não precisa extrair esse pacote.'), t('Volte ao app: Criar e importar → Pacote ZIP. Selecione o arquivo baixado.'), t('Revise as figurinhas. Para sua voz: Editar → Áudio → Gravar minha voz. Salve e adicione o pacote ao WhatsApp.')];
    }
    return {prompt, manifest: grid ? null : manifest, steps, count, animated, grid, rows, columns};
  }
  root.AIStickerPrompt = {build};
  if (typeof module !== 'undefined' && module.exports) module.exports = {build};
})(typeof globalThis !== 'undefined' ? globalThis : this);
