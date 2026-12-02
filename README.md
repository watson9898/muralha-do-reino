# Muralha do Reino

Jogo de defesa de torres para Android, original, feito para uso pessoal, sem anúncios e 100% offline.

- 50 fases em 5 cenários (Pradaria, Floresta, Deserto, Neve, Terras Sombrias); mini-chefe a cada 5, chefão a cada 10.
- 4 dificuldades por fase (Fácil, Normal, Difícil, Pesadelo) com estrelas e recompensas separadas.
- Herói controlado: toque no chão para andar, GIRAR (golpe em volta que acerta todos perto) e TEMPESTADE (carrega matando inimigos; raios e meteoros matam todos os inimigos comuns da arena e tiram 30% da vida dos chefes).
- 4 torres com 4 níveis; Reino com 6 construções; Loja com armas, armaduras, elmos, capas e cores.

## Versão web (iPhone e Android)

Abra https://muralha-do-reino.app-rotina.workers.dev no navegador.
- iPhone: Safari → Compartilhar → Adicionar à Tela de Início.
- Android: Chrome → menu ⋮ → Instalar app (ou Adicionar à tela inicial).

Funciona sem internet depois da primeira abertura. O progresso fica salvo no próprio aparelho.
As fases 1 a 10 são iguais às do APK; da 11 em diante o mapa é sorteado de outro jeito.

Código em `web/` (JavaScript puro, sem dependências). Publicar: `npx wrangler deploy`.

## Build Android

```
cd android
# versão de teste com tudo liberado (só emulador): .\gradlew.bat :app:assembleDebug
.\gradlew.bat :app:testDebugUnitTest :app:assembleRelease
adb install -r app\build\outputs\apk\release\app-release.apk
```

Precisa de `android/local.properties` com `sdk.dir` apontando para o Android SDK.
