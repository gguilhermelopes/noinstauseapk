# NoInstaUse

App pessoal (sideload) que limita o Instagram no Android com um `AccessibilityService` + overlays.
Comportamento fixo, sem configurações:

- **Home:** só os stories; o feed fica coberto e não rola.
- **Barra de abas:** os botões de Reels e Pesquisa/Explorar somem.
- **Reels:** só o reel que te enviaram nas mensagens. Deslizar para outro, ou abrir um reel de
  qualquer outro lugar, volta para a tela anterior.

## Rodar

```sh
JAVA_HOME=~/.jdks/jdk-21.0.13.1+2 ./gradlew installDebug
```

Depois ative o NoInstaUse em Acessibilidade (o app tem atalhos). Opção cinza? Info do app → ⋮ →
**Permitir configurações restritas**. Ou pelo computador:

```sh
adb shell settings put secure enabled_accessibility_services com.noinstause/com.noinstause.service.InstaGuardService
```

## Quando o Instagram atualizar e algo parar de funcionar

Os elementos da tela estão em `app/src/main/assets/selectors.json`, mapeados no Instagram
459.1.0.56.68. Para remapear, capture a árvore da tela com
`adb shell uiautomator dump && adb pull /sdcard/window_dump.xml` e ajuste os ids.

## Testes

`./gradlew test`: cobre `BlockRules` (o que cobrir) e `ReelGuard` (quando fechar um reel).
