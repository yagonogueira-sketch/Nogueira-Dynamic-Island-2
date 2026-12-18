# Ilha Dinâmica para Android 🏝️

Um app Android nativo (Kotlin + Jetpack Compose) inspirado na Dynamic Island do iPhone, com personagens animados, IA (Gemini e Claude) e controle de tarefas.

## Como abrir e rodar

1. Abra a pasta `IlhaDinamica` no **Android Studio** (Ladybug ou mais novo).
2. Espere o Gradle sincronizar (ele baixa o Gradle 8.11.1, o AGP 8.7 e as bibliotecas).
3. Rode no celular (Android 8.0 / API 26 ou superior).
4. Na aba **Início**, toque em **Ativar** em cada permissão:
   - **Sobrepor a outros apps** (obrigatória)
   - **Acesso às notificações** (obrigatória)
   - **Notificações do app** (Android 13+)
   - **Modo tela bloqueada** (opcional, via Acessibilidade)
   - **Sem restrição de bateria** (recomendado)
5. Toque em **Testar** para ver a ilha reagir.

> Troque `com.seupacote.dynamicisland` pelo seu pacote antes de publicar.

## O que o app faz

| Recurso | Como funciona |
|---|---|
| **Bolinha redonda** | Minimizada, mostra o personagem respirando e piscando. Ponto colorido = notificações não lidas. |
| **Abre ao tocar ou ao chegar notificação** | Animação de mola: bolinha → pílula → card. O personagem faz a sua reação (pulinho, giro, cambalhota…). |
| **Privacidade** | A pílula mostra só o nome do contato e o ícone do app (o texto é opcional). |
| **Notificações de qualquer app** | `NotificationListenerService` captura tudo, com suporte a apps de chat (MessagingStyle). |
| **Editar o que aparece** | Aba **Alertas**: liga/desliga por app, ignora persistentes/silenciosas, histórico. |
| **Responder direto da ilha** | Botão **Responder** (WhatsApp, Telegram, SMS…) com **Sugerir com IA**. |
| **Tela bloqueada** | A ilha some ao bloquear e só aparece quando chega notificação (com opção de ocultar o conteúdo). |
| **Personagens** | 9 personagens originais de corpo inteiro, cada um interagindo com a notificação: o ninja joga shuriken, o herói voador voa para segurá-la, a heroína cósmica cria um clone que a segura, o mago abre um portal, o espadachim joga um pergaminho e corta, o caçador some com ela numa bomba de fumaça, o lutador entorta o ícone com um soco, o mercenário piadista dá vários tiros e o vigilante só observa. Grupos do WhatsApp = clones. Às vezes ficam **surpresos** ou **bravos** com o que você faz. Também dá para importar imagem ou **Lottie (.json)**. |
| **IA** | Chat com Gemini ou Claude falando *como o personagem*. Atalhos: resumir notificações, organizar tarefas. |
| **Tarefas** | Criar, editar, prioridade, concluir. As 3 próximas aparecem na ilha expandida. |
| **Tudo personalizável** | Cores, tamanho da bolinha/pílula/card, posição (ajuste fino em volta da câmera), tempos, vibração, borda brilhante. |

### Gestos
- **Toque**: abre/fecha
- **Deslizar para baixo**: expande · **para cima**: recolhe
- **Toque longo**: abre as configurações de Estilo

## Estrutura

```
app/src/main/java/com/seupacote/dynamicisland/
├── IslandApp.kt                  # Application: inicializa os repositórios
├── MainActivity.kt               # App de configuração (5 abas)
├── QuickReplyActivity.kt         # Responder notificação + sugestão por IA
├── ai/AiClient.kt                # REST para Gemini e Claude (OkHttp)
├── characters/
│   ├── Characters.kt             # Personagens + personalidade para a IA
│   └── CharacterAvatar.kt        # Desenho vetorial, idle (respira/pisca) e reações
├── data/
│   ├── Models.kt                 # Notificação, modos, configurações, tarefas
│   ├── Repositories.kt           # DataStore (configurações, apps, tarefas)
│   └── IslandStateManager.kt     # Estado da ilha (StateFlow), fila, timers
├── service/
│   ├── IslandWindowController.kt # ComposeView no WindowManager (lifecycle completo)
│   ├── DynamicIslandService.kt   # Host comum (overlay) em foreground service
│   ├── IslandAccessibilityService.kt # Host que aparece sobre o bloqueio de tela
│   ├── IslandNotificationListener.kt # Captura e filtra notificações
│   ├── NotificationActions.kt    # Abrir, responder, abrir abas do app
│   └── BootReceiver.kt           # Religa após reiniciar
└── ui/
    ├── island/DynamicIslandUI.kt # A ilha (bolinha / pílula / card)
    ├── screens/…                 # Início, Estilo, Alertas, Tarefas, IA
    └── theme/Theme.kt            # Material 3 + cores dinâmicas
```

## Melhorias em relação ao código original

- **Tela bloqueada de verdade**: janelas `TYPE_APPLICATION_OVERLAY` ficam *atrás* do bloqueio de tela, e `FLAG_SHOW_WHEN_LOCKED` só vale para Activities. Por isso há um host opcional via Acessibilidade (`TYPE_ACCESSIBILITY_OVERLAY`), o único tipo de janela de terceiros que aparece sobre o bloqueio. Sem ele, a ilha funciona normalmente com a tela desbloqueada.
- **Título nulo**: `extras.getString(EXTRA_TITLE)` retorna `null` quando o título é formatado (comum no WhatsApp/Telegram). Agora usa `getCharSequence`.
- **Ilha piscando sem parar**: notificações de grupo (resumo), música, downloads e serviços em execução são filtradas.
- **Lifecycle completo** (CREATE → START → RESUME) para o Compose fora de Activity, e a janela é posicionada na área do recorte da câmera.
- **Fila de notificações** com navegação 1/3 ‹ › e auto‑recolher configurável.

## Pontos de atenção

- **Google Play**: Acessibilidade e Acesso às notificações exigem justificativa na Play Console (o app declara que não lê conteúdo de tela). Para uso pessoal ou distribuição fora da Play, não há problema.
- **Chaves de API** ficam salvas só no aparelho (DataStore privado, backup desativado). Para um app público, o ideal é usar um backend próprio para não expor chaves.
- **Modelos de IA**: os padrões são `gemini-3.8-flash` e `claude-sonnet-5-5`; dá para trocar na aba IA quando saírem modelos novos.
- **Personagens de anime/HQ**: o app vem com personagens originais; para usar um personagem famoso, importe a imagem ou Lottie que você tem direito de usar (ótimas fontes de animações: LottieFiles).
- Algumas fabricantes (Xiaomi, Samsung, etc.) matam serviços em segundo plano. Libere “Iniciar automaticamente” / “Sem restrição” nas configurações do aparelho.

## Ideias para próximas versões

- Controle de mídia (capa do álbum, play/pause) e timer na ilha
- Lembretes com horário nas tarefas (AlarmManager)
- Esconder a ilha em jogos/vídeos em tela cheia
- Mais personagens e pacotes de animação Rive
