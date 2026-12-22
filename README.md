<p align="center">
  <img src="docs/icon.svg" width="112" alt="Ícone do NoInstaUse">
</p>

<h1 align="center">NoInstaUse</h1>

<p align="center">
  Instagram sem rolagem infinita, no Android.<br>
  Os stories e as mensagens continuam; o resto some.
</p>

---

## O que ele faz

| | |
|---|---|
| 🏠 **Home só com stories** | O feed fica coberto e não rola. A faixa de stories continua funcionando normalmente. |
| 🚫 **Sem Reels e Explorar** | Os botões de Reels e de Pesquisa/Explorar somem da barra de abas. |
| ✉️ **Reels só pelas mensagens** | Dá para assistir o reel que te enviaram, e só ele: deslizar para o próximo, ou abrir um reel de qualquer outro lugar, volta para a tela anterior. |

Não há configurações: o comportamento é fixo, de propósito.

<p align="center">
  <img src="docs/screenshots/app-escuro.png" width="250" alt="App com o serviço ativo, tema escuro">
  &nbsp;
  <img src="docs/screenshots/app-claro.png" width="250" alt="App com o serviço ativo, tema claro">
  &nbsp;
  <img src="docs/screenshots/app-ativar.png" width="250" alt="App pedindo para ativar o serviço">
</p>

## Como funciona

O NoInstaUse é um **serviço de acessibilidade**. Ele não altera o Instagram nem usa a conta: só observa a tela e desenha
retângulos por cima do que deve sumir.

- Quando o Instagram muda de tela ou rola, o serviço lê a posição de alguns elementos (barra de abas, stories, feed,
  player de reels) pelos ids internos do app e reposiciona os overlays. Cada leitura leva cerca de 20 ms.
- Os overlays seguem o formato da barra de abas flutuante e usam a cor dela, amostrada da própria tela. Assim, os
  botões ocultos não deixam marca, nem no tema claro nem no escuro.
- O reel enviado numa conversa é reconhecido pelo cabeçalho com quem enviou. Sem esse cabeçalho, o player é coberto e
  o serviço volta para a tela anterior.

### Modo automático (apps de banco)

Apps de banco, como o Nubank, recusam abrir enquanto há um serviço de acessibilidade ligado de um app instalado fora
da Play Store. Por isso, no modo automático, a acessibilidade **só fica ligada com o Instagram na frente**:

- Um serviço em primeiro plano (notificação "Protegendo o Instagram") consulta o acesso ao uso a cada 100 ms. Quando o
  Instagram vem para a frente, ele liga o serviço de acessibilidade escrevendo direto nas configurações do Android.
- Quando outro app entra na frente, o serviço de acessibilidade se desliga sozinho. A barra de notificações e o
  teclado não contam.
- Na tela inicial e no carrossel de apps recentes, o desligamento espera 5 segundos: ligar ou desligar a
  acessibilidade no meio do gesto trava o carrossel. Se o próximo app for o banco, ela desliga quando ele abre.
- Ligar a acessibilidade sem passar pelas telas exige a permissão `WRITE_SECURE_SETTINGS`, concedida uma vez pelo adb.

Sem essa permissão, o app funciona como antes: o serviço fica sempre ligado e os bancos podem bloquear.

## Instalação

App pessoal, instalado fora da Play Store. Requer Android 10 ou superior (11+ para as cores da barra).

Baixe o APK da [última versão](../../releases/latest), ou gere pelo computador:

```sh
./gradlew installDebug
```

Depois, abra o NoInstaUse e siga os dois passos da tela:

1. **Acesso ao uso:** toque em **Abrir acesso ao uso** e ative o NoInstaUse. Se a opção estiver cinza (Android 13+,
   apps instalados fora da loja), vá em informações do app → ⋮ → **Permitir configurações restritas**.
2. **Permissão pelo computador**, uma vez só, com a depuração USB ativa:
   ```sh
   adb shell pm grant com.noinstause android.permission.WRITE_SECURE_SETTINGS
   ```
   Depois pode desligar a depuração USB (alguns bancos também desconfiam dela). A permissão sobrevive a reinícios e
   atualizações do app, mas se perde ao desinstalar.

- **Xiaomi, Redmi e Poco:** o `pm grant` só funciona com **Depuração USB (configurações de segurança)** ativada nas
  opções do desenvolvedor.
- Em celulares com economia de bateria agressiva (Xiaomi, Oppo, Motorola…), deixe o NoInstaUse **sem restrições** de
  bateria. Se o sistema encerrar o serviço em primeiro plano, o Instagram abre sem proteção.

## Limitações

- Testado em um Galaxy S23 (Android 17) com o Instagram 459.1. Outros aparelhos devem funcionar, porque as posições
  são lidas da tela, mas não foram testados.
- **Atualizações do Instagram** podem mudar os ids dos elementos. Quando isso acontece, a parte afetada para de
  bloquear (veja abaixo como corrigir).
- Por limitação dos overlays do Android, algumas coisas aparecem por um instante: o feed, ao arrastar a faixa de
  stories para cima; o próximo reel, enquanto o dedo desliza a partir do reel enviado; e o cartão do Instagram na tela
  de apps recentes.
- Tablets e telas dobráveis abertas usam outro layout do Instagram e não são suportados.
- No modo automático, a acessibilidade leva uma fração de segundo para ligar quando o Instagram abre.
- O modo automático evita que a acessibilidade fique ligada fora do Instagram, mas não há garantia de que todo app de
  banco aceite: os critérios de detecção não são públicos.

## Quando o Instagram atualizar

Todos os ids usados ficam em [`app/src/main/assets/selectors.json`](app/src/main/assets/selectors.json). Para
descobrir os novos, com o celular conectado:

```sh
adb shell uiautomator dump && adb pull /sdcard/window_dump.xml
```

Procure no XML o elemento correspondente (`resource-id`), atualize o JSON e reinstale. A lógica não precisa mudar.

## Estrutura

| Arquivo | Papel |
|---|---|
| `service/InstaGuardService.kt` | O serviço: recebe eventos, aplica as regras, amostra as cores |
| `service/WatcherService.kt` | Modo automático: liga a acessibilidade quando o Instagram vem para a frente |
| `service/AccessibilityToggle.kt` | Liga e desliga o próprio serviço de acessibilidade |
| `service/BootReceiver.kt` | Retoma o modo automático depois de reiniciar ou atualizar |
| `service/ScreenReader.kt` | Lê da tela só os elementos usados, por id |
| `service/BlockRules.kt` | Decide o que cobrir (lógica pura, testada) |
| `service/ReelGuard.kt` | Decide quando fechar um reel (lógica pura, testada) |
| `service/OverlayManager.kt` | Desenha os overlays |
| `ui/` | Tela do app (Jetpack Compose) |

```sh
./gradlew test
```

## Builds e versões

O GitHub Actions roda os testes e gera o APK a cada push (aba **Actions** → execução → **Artifacts**). Para publicar
uma versão, crie uma tag; o workflow gera o APK assinado e cria o Release:

```sh
git tag v0.2.0 && git push origin v0.2.0
```

A versão do app vem da tag (`v0.2.0` → versão 0.2.0, `versionCode` 200). A assinatura usa os secrets
`NOINSTAUSE_KEYSTORE_BASE64` e `NOINSTAUSE_KEYSTORE_PASSWORD`; sem eles, os pushes geram APK de debug e as tags falham.

---

<sub>Projeto pessoal, sem relação com o Instagram ou a Meta.</sub>
