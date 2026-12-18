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

## O que o app faz (v2.9)

| Recurso | Como funciona |
|---|---|
| **IA interativa** | Toque longo na ilha (ou "Falar") abre a conversa por voz. A IA (Gemini ou Claude) responde em voz e **executa ações**: cria tarefas e lembretes, inicia o foco, prepara eventos na agenda e controla a música. |
| **Olhos** | A ilha tem só dois olhos (estilo robô, verde-menta brilhante por padrão), que piscam, seguem a inclinação do celular e reagem: mensagem, reunião, feliz, bravo, sono, tonto. Estilos giratórios (Espiral, Pétalas, Galáxia, Cristal ou sua imagem) giram devagar e aceleram quando chega mensagem. Cor, formato, brilho e velocidade personalizáveis. |
| **Google Agenda** | Lê a agenda do celular (a conta Google sincronizada) e avisa **10 min antes** de cada evento (5/10/15/30 configurável), com botão **Entrar** em links do Meet/Zoom/Teams. Resumo do dia no primeiro desbloqueio da manhã. |
| **Tarefas diárias** | Tarefas com horário e opção "todo dia" — a ilha avisa na hora. |
| **WhatsApp** | Mostra só o nome do contato e o ícone (o texto é opcional). Por padrão só o WhatsApp aparece; escolha outros apps em Notificações. |
| **Foco e bem-estar** | Cronômetro de foco com pausa automática e cronômetro livre (aparecem na pílula). Se o celular fica parado 40 min, a ilha lembra de andar e beber água (com horário de silêncio). |
| **Música** | Spotify, YouTube e YouTube Music: capa, música, artista e controles na ilha; os olhos balançam no ritmo. |
| **Tela bloqueada** | Só os olhos, olhando para frente, sem notificações. Senha certa → olhos sorrindo; senha errada → bravos; ao desbloquear → piscadinha do olho direito. |
| **Aviso novo (v2.1)** | Os olhos ficam em cima, olhando para baixo, e o ícone do app e o nome do contato aparecem embaixo. Avisos da agenda trazem o horário e os próximos compromissos do dia. |
| **Pesquisar seleção** | Selecione uma palavra ou frase: a ilha pergunta se quer pesquisar com a IA (serviço de acessibilidade). Em qualquer app também dá para usar o menu "Perguntar à Ilha". |
| **Modo foco** | Olhos vermelhos e a borda da ilha conta o tempo restante. O guardião do foco avisa se você abrir redes sociais ou jogos. |
| **Música e vídeo** | Notas musicais passam no fundo da ilha; botão ✨ para a IA contar sobre a música. Com vídeo tocando, a ilha diminui e os olhos olham para baixo, assistindo. |
| **Downloads** | A borda carrega junto com a porcentagem do download, com letras caindo estilo Matrix ao fundo. |
| **Card compacto** | Um toque abre um retângulo com hora, aviso, música, foco, download, agenda e atalhos. |
| **Qualquer aparelho** | O tamanho se adapta à tela (celular ou tablet), a ilha se alinha à câmera frontal e se reposiciona ao girar a tela. |
| **Horário (v2.2)** | Das 21h às 6h59 os olhos vão ficando sonolentos e ganham um gorro de pijama; usar muito o celular de madrugada sem bloquear deixa os olhos estressados. |
| **Enjoo** | Muito movimento seguido deixa os olhos verdes, balançando e enjoados. |
| **Música de qualquer app** | Spotify, YouTube, WhatsApp ou o player do celular: a ilha balança no ritmo e fecha os olhos curtindo. |
| **Fantasias** | Carnaval (máscara e confete), Páscoa (orelhas de coelho), São João (chapéu de palha), Halloween (abóbora e fantasmas — os olhos fecham quando o fantasma passa) e Natal (gorro vermelho ou verde). |
| **Fundo** | Imagem própria no fundo da ilha e raios caindo enquanto carrega. |
| **Estilo Expressivo** | Olhos de desenho com pálpebras e sobrancelhas que mudam de expressão sozinhos. |
| **Leve** | APK otimizado (R8, ~2 MB), animações a no máximo 30 quadros por segundo e só quando visíveis. |
| **Card (v2.3)** | Um toque abre as tarefas do dia; embaixo ficam os ícones de notificações, música tocando e IA. |
| **Saudação** | Na primeira vez que abre o celular em cada período aparece BOM DIA (7h–11h59), BOA TARDE (12h–18h59) ou BOA NOITE (19h–23h59) embaixo da ilha. |
| **Relógio do celular** | Alarmes, timer e cronômetro aparecem na ilha; o próximo alarme aparece no card. |
| **Card (v2.4)** | Abre e fecha de forma fluida, tem borda com cor e espessura personalizáveis e fecha ao tocar fora dele. |
| **Fundo de vidro** | Vidro escuro ou claro: a ilha fica transparente e fosca, só os olhos com cor; com o card aberto o fundo do celular fica desfocado (Android 12+). |
| **Clima (v2.5)** | Ao desbloquear: ícone (sol, sol com nuvem, nuvem com raio; lua de noite) e temperatura. No card: previsão das próximas horas e dias (Open-Meteo). |
| **Ligações e alarme** | Ligação tocando: olhos assustados e tremendo, telefone na lateral; depois de 12 s fica bravo. Alarme tocando: a ilha vibra. |
| **GPS** | Waze / Google Maps em rota: seta, distância e instrução na ilha; toque para abrir o mini mapa (OpenStreetMap). |
| **Sono** | À noite ou com bateria fraca cochila de vez em quando e sonha: balão com letras caindo estilo Matrix. |
| **Mais** | Hora cheia ao lado dos olhos, olhos verdes e fixos na leitura facial, gravatinha no Ano Novo, letras Matrix ao carregar, tamanho de celular ou tablet. |
| **Óculos (v2.7)** | Escolha a armação (redonda grossa/fina/grande, clássica, quadrada, retangular fina, gatinho, aviador), a lente (transparente, de sol, lilás, rosa, amarelo, azul, espelhada), o tamanho (70–140%) e a cor da armação. Se mexem junto com os olhos. |
| **Enjoo e vômito de código** | Balançando o celular os olhos enjoam; muito enjoados, vomitam códigos de programação. |
| **Avisos fluidos (v2.8)** | Mensagem, reunião, bem-estar, pesquisa e download abrem sem trancos (a janela já cresce antes da animação). |
| **Alerta vermelho** | Celular muito quente, sem memória ou travando: a ilha pulsa em vermelho, olhos vermelhos e o motivo ao lado. |
| **Bateria (v2.9)** | Abaixo de 10%: alerta vermelho (some quando passa de 10% carregando). Carregando acima de 85%: a ilha fica verde com a porcentagem. |
| **Desfoque ajustável** | No modo vidro, escolha de 0 a 100% quanto o fundo fica desfocado com o card aberto. |

### Gestos
- **Toque**: abre/fecha · **Deslizar para baixo**: expande · **para cima**: recolhe
- **Toque longo**: falar com a IA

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
