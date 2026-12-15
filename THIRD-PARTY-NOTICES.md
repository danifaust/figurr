# Componentes e licenças

## Código e recursos próprios

O código e os recursos originais do Figurr seguem a [Figurr Noncommercial and Free Distribution License](LICENSE). A [tradução pt-BR](LICENSE.pt-BR) acompanha a distribuição. Essa licença não substitui as licenças dos componentes de terceiros abaixo.


- libwebp 1.6.0 — WebM Project/Google e colaboradores. Licença BSD e concessão de patentes: `app/src/main/cpp/vendor/libwebp/COPYING`, `PATENTS` e avisos mantidos nas fontes. https://github.com/webmproject/libwebp
- Opus 1.6.1 — Xiph.Org/Skype/Mozilla e colaboradores. BSD e concessões de patentes: `app/src/main/cpp/vendor/opus/COPYING`, arquivos `LICENSE*` e avisos mantidos nas fontes. https://opus-codec.org/
- Gradle wrapper 8.9 — Gradle Inc. Apache-2.0. https://github.com/gradle/gradle/blob/v8.9.0/LICENSE
- Android Gradle Plugin 8.7.3 e ferramentas Android: dependências de compilação do Google, não incluídas no ZIP de fontes; respectivas licenças do SDK/NDK se aplicam.
- JUnit 4.13.2 (EPL-1.0) e Hamcrest 1.3 (BSD) são dependências apenas de testes, não entram no APK.
- Manrope — Copyright 2018 The Manrope Project Authors. SIL Open Font License 1.1. Fonte variável incorporada ao app, sem acesso à rede; licença integral em `design/fonts/OFL.txt` e em Licenças dentro do app. Origem e checksum em `design/font-provenance.json`.

A integração própria segue os nomes de rotas, colunas e intents documentados pelo projeto oficial WhatsApp/stickers (BSD). Não há fork de Baileys, app de bot ou bibliotecas de acesso a conversas. Marcas WhatsApp/Android pertencem a seus respectivos titulares; este protótipo não é um aplicativo da Meta.

Os desenhos simples e tons dos exemplos são arquivos de demonstração gerados localmente; não contêm voz, vídeo ou dados do usuário.
