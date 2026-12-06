# Meu Treino — app Android

## Gerar o instalador (.apk) com o Android Studio

1. Instale o Android Studio: https://developer.android.com/studio
2. Descompacte esta pasta e abra-a no Android Studio (File > Open > pasta MeuTreino).
3. Espere a sincronização terminar (na primeira vez ele baixa os componentes necessários).
4. Menu Build > Build App Bundle(s) / APK(s) > Build APK(s).
5. Ao terminar, clique em "locate". O arquivo é `app-debug.apk`.

## Gerar o instalador pelo GitHub (sem instalar nada no computador)

1. Crie um repositório no GitHub e envie todo o conteúdo desta pasta (incluindo a pasta oculta `.github`).
2. Na aba "Actions", o processo "Gerar APK" roda sozinho.
3. Quando terminar, baixe o arquivo "MeuTreino-apk" na página da execução.

## Instalar no celular

Envie o `app-debug.apk` para o celular (WhatsApp, Drive, cabo USB) e toque nele.
O Android vai pedir permissão para "instalar apps de fontes desconhecidas": permita.
