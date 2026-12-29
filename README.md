# SysScan — Análise e Diagnóstico do Sistema Android

Aplicativo Android nativo (Kotlin) inspirado no `sfc /scannow` do Windows. Ele varre o
aparelho em busca de instabilidades do sistema operacional, gera um "score de saúde" e
oferece ações de correção seguras — **tudo sem root**.

## Funcionalidades

### Varredura de diagnóstico (sem root)
- **Bateria**: nível, temperatura, saúde e **corrente de descarga agora** (mA / autonomia
  estimada) via `BatteryManager` / `ACTION_BATTERY_CHANGED`
- **Memória**: memória disponível, baixa memória do sistema e pressão dos processos
- **Processos pesados**: detecção de processos consumindo memória excessiva (acima de 300 MB)
- **Armazenamento**: espaço interno e externo, tamanho do cache do app
- **Rede**: conectividade, tipo de rede e resolução de DNS
- **CPU**: uso de CPU entre amostras de `/proc/stat`
- **Sensores**: presença dos sensores principais
- **Aplicativos**: quantidade, apps com permissões excessivas, fontes de instalação
- **Consumo de bateria por app (novo)**: descobre **qual aplicativo está gastando a bateria**,
  cruzando tempo de tela, sessões, tráfego de rede móvel/Wi-Fi, atividade em segundo plano e
  isenção do Doze (`UsageStatsManager` + `NetworkStatsManager` + `PowerManager`). Requer
  acesso ao uso; sem root.
- **Integridade dos pacotes**: detecção de apps instalados com APK ausente/corrompido
- **Falhas recentes**: crashes e ANRs das últimas 24h via `DropBoxManager`
- **Integridade do sistema**: estado de montagem de `/system`, SELinux e arquivos essenciais
- **Segurança (novo)**: apps **ocultos** (sem ícone), apps com poderes especiais
  (acessibilidade, leitura de notificações, administrador), indícios de spyware/malware e
  verificação de APK no VirusTotal

### Tela "Quem gasta a bateria?" (novo)

Botão na tela inicial (abaixo de *Iniciar varredura*) que abre o detalhamento do consumo:

- **Consumo agora**: corrente real de descarga do aparelho em **mA** (`CURRENT_NOW`), autonomia
  estimada, nível e temperatura. O botão *Medir de novo* tira uma média de 4 leituras.
- **Ranking por app**: para cada aplicativo, tempo em uso, número de aberturas, dados
  trafegados, **peso de consumo (0–100)** e **fatia do consumo estimado (%)**, com barra
  colorida (verde → vermelho).
- **Sinais**: marca apps com *atividade em segundo plano* (tráfego móvel alto e quase nenhuma
  tela) e apps *isentos da otimização de bateria* (fora do Doze).
- **Janelas de 1h / 6h / 24h** para ver o que pesou agora ou no dia.
- **Modo chamada** (novo): botão que reúne os apps de chamada de vídeo (Zoom, Meet, Teams,
  WhatsApp...) com o consumo medido de cada um lado a lado, checklist do que mais economiza e
  atalhos para abrir Wi-Fi/rede, ir aos ajustes de bateria do app e **medir a corrente na
  hora** para comparar. O app **não altera** configurações do aparelho (brilho, modo de tela):
  ele só mede e leva você à tela certa.
- Toque em um app para ver os detalhes e usar **Restringir bateria** (abre os ajustes do app,
  onde se escolhe *Restringir*/*Otimizar*) ou **Abrir app**.
- O relatório fica salvo no aparelho e alimenta o assistente ("qual app gasta mais bateria?").

Como o Android **não entrega mAh por aplicativo** para apps comuns (isso exige a permissão
privilegiada `BATTERY_STATS`/`dumpsys batterystats`), o SysScan usa os sinais acima para
montar o ranking. Com o uso, ele também aprende o consumo real do aparelho (mAh/h) a partir
de amostras de carga e passa a estimar os mAh de cada app.

### Tela "Verificar vírus e apps ocultos" (novo)

Botão na tela inicial que abre a varredura de segurança. Ela cruza fatos verificáveis no
aparelho para achar o que costuma passar despercebido:

- **Apps sem ícone** — instalados pelo usuário mas ausentes da tela inicial e da gaveta de
  apps (aqueles que "existem e você não sabia"). Teclados e complementos legítimos também
  caem aqui, por isso cada um é explicado.
- **Poderes especiais ativos** — acessibilidade (vê a tela e toca por você), leitura de todas
  as notificações (inclui códigos de banco), administrador do aparelho (bloqueia
  desinstalação) e teclados de terceiros.
- **Poderes perigosos** — permissões de SMS, chamadas, localização, contatos, microfone,
  desenhar sobre outros apps e **instalar outros apps**.
- **Imitação de app famoso** — "WhatsApp GB/Plus", "Insta Pro", "Netflix Mod": nome de marca
  em pacote diferente do oficial.
- **Origem da instalação** — loja, APK manual, instalado por outro aplicativo ou origem
  desconhecida; builds **debuggable**; app compilado para Android antigo; **APK fora do
  lugar** ou inválido.
- **Cruzamento com bateria** — app oculto que aparece consumindo bateria ganha peso extra
  (é o cenário de app espião rodando em segundo plano).
- **VirusTotal (opcional)** — com a chave gratuita do usuário, o app envia **apenas o hash
  SHA-256** do APK (o arquivo não sai do aparelho) e mostra o veredito de ~60 antivírus.

Cada app tem uma ficha com todos os indícios, quanto cada um pesou no risco (0–100) e
botões para **desinstalar**, abrir os **ajustes do app** ou consultar o VirusTotal.

### Modo chamada (novo)

Chamada de vídeo é o cenário mais caro do aparelho: câmera ligada, tela acesa, codificação de
vídeo, cancelamento de eco e rádio transmitindo em tempo real. O **Modo chamada** abre pelo
botão na tela de bateria e mostra:

- **apps de chamada detectados** — lista de pacotes conhecidos (Zoom, Meet, Teams, WhatsApp,
  Telegram, Discord, Messenger, Webex, Jitsi...) **mais** todo app instalado pelo usuário que
  pede câmera + microfone + internet;
- **consumo medido de cada um** (fatia %, tempo de tela, dados e mAh estimados quando
  disponíveis), com a soma do que as chamadas representam no consumo;
- **checklist do que mais economiza** — áudio-only primeiro, depois brilho, Wi-Fi, filtros e
  fundo virtual;
- **atalhos**: abrir Wi-Fi/rede, ir aos ajustes de bateria do app e **medir o consumo
  agora** — assim dá para comparar "chamada com câmera" contra "só áudio". Nenhuma
  configuração do sistema é alterada pelo SysScan.

A varredura também ganhou o item **"Apps de chamada de vídeo"**, que avisa quando as chamadas
passam de 25% do consumo estimado.

#### O que essa varredura consegue e o que não consegue

Ela **não é** um antivírus com assinaturas e roda **sem root**. Consegue: listar todos os
pacotes (inclusive ocultos), permissões, poderes ativos, origem da instalação, hash do APK e
cruzar com o consumo de bateria. **Não** consegue: ler todos os arquivos do sistema, achar
binários soltos em `/data`, inspecionar o conteúdo interno de cada APK ou remover malware
automaticamente. Por isso ela aponta **indícios explicados** e leva o usuário à ação correta
(desinstalar, revogar acessibilidade, trocar senhas). Usa as mesmas `QUERY_ALL_PACKAGES` e
`PACKAGE_USAGE_STATS` que o app já declarava.

### Como o score de saúde é calculado

O score começa em 100 e desconta um peso **fixo** por verificação:
`crítico = 25`, `atenção = 8`, `informativo = 1`, `ok = 0` (`model/ScanModels.kt`).
O peso não é dividido pelo tamanho da varredura, então o número representa o estado do
aparelho e não a quantidade de checagens: **um item crítico nunca aparece como "verde"**.
O nível geral (`OK` / `Atenção` / `Crítico`) é decidido pelas contagens de cada severidade
e é ele que define a cor do indicador.

### Filtros OK / Atenção / Crítico
Os contadores são botões: toque em **Atenção** ou **Crítico** para filtrar e ir direto ao
primeiro item daquele tipo. Toque de novo para voltar à lista completa.

### Reparo
Todas as ações são executáveis pelo próprio app, sem privilégios especiais:
- Abrir configurações de bateria, armazenamento, rede, apps e acesso ao uso
- Abrir a lista de apps para você encerrar os que estão pesando, e o ranking de consumo por app

O app **não** encerra processos de outros apps: isso exigiria `KILL_BACKGROUND_PROCESSES`, e
no Android atual um app comum não consegue de fato liberar memória de terceiros. Em vez de
mostrar "0 processos encerrados", a ação leva você direto ao lugar onde isso pode ser feito.

As ações que exigem intervenção manual (como reinstalar a ROM) são apenas indicadas, sem
execução automática.

### Histórico e dark mode
- **Histórico de varreduras**: as 20 últimas varreduras são salvas com score, contagens e
  data, exibidas em uma tela com **gráfico da evolução do score** (view custom, sem
  dependências externas)
- **Dark mode**: alternância entre claro/escuro pelo botão no cabeçalho

### Atualização automática (OTA) — só para builds fora da loja

Esta parte é **infraestrutura de distribuição**, não diagnóstico: o app consulta
`joaomsninvestimentos-cloud/sysscan` na API do GitHub (ao abrir e no ícone de download) e,
se a última Release tiver um APK com versão maior, mostra o aviso de atualização. Por isso
existe a permissão `REQUEST_INSTALL_PACKAGES`.

Salvaguardas do fluxo:

- **o download só acontece por ação explícita do usuário** (abrir o app não baixa nada);
- o APK baixado **só é instalado se estiver assinado com a mesma chave do app instalado**
  (`UpdateChecker.installApk` compara as assinaturas antes de abrir o instalador) — um
  arquivo trocado no cache ou uma release comprometida é recusado e apagado;
- redirecionamentos de download aceitam apenas hosts do GitHub, sempre por HTTPS;
- falhas de instalação (assinatura incompatível, espaço, downgrade) são reportadas ao
  usuário em vez de ficarem silenciosas;
- a Release publica um `SysScan.apk.sha256` para conferência manual.

O fluxo CI/CD está em `DEPLOY.md`.

### Assistente (chat)
Ícone de conversa no topo. Lê a última varredura e responde com um plano de melhoria
(bateria, lentidão, calor, espaço, rede, **vírus e apps ocultos**). Funciona **100% offline**
e **nenhum dado do aparelho sai dele**: o assistente é um motor de regras local
(`DeviceAdvisor`), sem chave de API e sem chamadas a servidores de terceiros.

## Escopo do app (o que entra e o que não entra)

O SysScan existe para uma coisa: **medir o aparelho, explicar o que encontrou e levar você
ao ajuste certo — sem root e sem tirar nada do celular**. Tudo o que foge disso fica fora:

- **Não envia dados para fora.** O assistente é local (`DeviceAdvisor`). As duas únicas
  chamadas de rede são a checagem de atualização no GitHub e a consulta opcional ao
  VirusTotal (que envia **só o hash SHA-256** do APK).
- **Não altera configurações do sistema.** Nada de mexer em brilho, modo de tela ou economia
  de energia por conta própria: o app mostra o número e abre a tela de ajustes.
- **Não usa IA de terceiros.** Sem chave de API, sem servidor de LLM.
- **Não é antivírus com assinaturas.** Aponta indícios explicados e cruza com bateria.
- **A atualização (OTA) é distribuição, não diagnóstico** — existe só para builds fora da
  loja, com confirmação do usuário na instalação.

## Limitações importantes

O Android **não oferece** um repositório oficial de arquivos de sistema acessível a apps,
como o Windows oferece ao `sfc`. Portanto:

- A restauração de arquivos de sistema corrompidos não é possível por um app comum.
- Para corrupção grave, o caminho correto é reinstalar a ROM original pelo modo de
  recuperação (recovery) ou via atualização OTA.
- O app **identifica** sinais de instabilidade e oferece os reparos possíveis de forma
  segura, sem apagar dados do usuário.
- O SysScan **não requer e não solicita acesso root**.

## Estrutura do projeto

```
app/src/main/java/com/sysscan/repair/
├── MainActivity.kt              # Tela principal
├── ScanViewModel.kt             # Estado da varredura (StateFlow), reparo em lote
├── ScanResultsAdapter.kt        # Lista de resultados
├── model/
│   ├── ScanModels.kt            # Severidade, categoria, checks, resumo e score
│   └── ScanCheckBuilder.kt      # Helpers de construção de checks
├── diag/
│   ├── SystemDiagnostics.kt     # Orquestra a varredura (com progresso)
│   ├── BatteryDiagnostic.kt
│   ├── BatteryUsageDiagnostic.kt  # Ranking de consumo por app + corrente (mA)
│   ├── battery/
│   │   ├── BatteryUsageAnalyzer.kt  # Cruza uso, sessões, rede e Doze
│   │   ├── BatteryScoring.kt        # Peso de consumo (0–100) e fatias
│   │   ├── BatteryLiveMeter.kt      # CURRENT_NOW / CHARGE_COUNTER (mA, autonomia)
│   │   ├── BatteryDrainTracker.kt   # Amostras de carga → mAh/h observados
│   │   ├── BatteryUsageModels.kt
│   │   └── BatteryUsageStore.kt     # Último relatório salvo
│   ├── MemoryDiagnostic.kt      # Inclui detecção de processos pesados
│   ├── StorageDiagnostic.kt
│   ├── NetworkDiagnostic.kt
│   ├── CpuDiagnostic.kt
│   ├── SensorsDiagnostic.kt
│   ├── AppDiagnostic.kt
│   ├── PackageIntegrityDiagnostic.kt  # Pacotes corrompidos
│   ├── CrashDiagnostic.kt
│   ├── SecurityDiagnostic.kt    # Apps ocultos, espiões e malware
│   └── SystemIntegrityDiagnostic.kt
├── battery/
│   ├── BatteryUsageActivity.kt  # Tela "Quem gasta a bateria?"
│   ├── CallModeHelper.kt        # Apps de chamada, medição e checklist
│   └── CallModeController.kt    # Diálogo do Modo chamada
├── security/
│   ├── SecurityActivity.kt      # Tela "Verificar vírus e apps ocultos"
│   ├── SecurityViewModel.kt     # Estado da análise + consultas ao VirusTotal
│   ├── SecurityScanner.kt       # Coleta pacotes, poderes, origem e APK
│   ├── RiskRules.kt             # Heurísticas (peso de cada indício)
│   ├── SecurityModels.kt
│   ├── ApkInspector.kt          # SHA-256 / validade do ZIP
│   ├── VtClient.kt              # Consulta por hash no VirusTotal
│   ├── SecurityHashStore.kt     # Cache de hashes e laudos
│   ├── SecurityResultsStore.kt  # Último resultado (assistente)
│   └── SecurityAppAdapter.kt
├── repair/
│   └── RepairEngine.kt          # Registro e execução das ações de reparo
├── advisor/
│   ├── ChatActivity.kt          # Chat de dicas (100% local)
│   ├── ChatViewModel.kt         # Conversa sobrevive à rotação de tela
│   ├── LastScanStore.kt         # Snapshot da última varredura (assistente)
│   └── DeviceAdvisor.kt         # Respostas com base na última varredura
├── util/
│   └── Formatters.kt            # Bytes, duração, temperatura, mAh
└── history/
    ├── ScanHistoryStore.kt      # Persistência das varreduras (SharedPreferences)
    ├── ScoreChartView.kt        # Gráfico da evolução do score (view custom)
    └── HistoryActivity.kt       # Tela de histórico

app/src/test/java/com/sysscan/repair/
├── model/ScanSummaryTest.kt          # Score e nível de saúde
├── security/RiskRulesTest.kt         # Heurísticas (suspeitos e falsos positivos)
├── diag/battery/BatteryScoringTest.kt
├── repair/FixRegistryTest.kt         # Consistência dos fixIds
├── updater/VersionCompareTest.kt
└── util/FormattersTest.kt
```

## Como compilar

Requisitos: JDK 17 e Android SDK (platform 34, build-tools 34).

```bash
# Instala o SDK (exemplo com sdkmanager)
sdkmanager "platform-tools" "platforms;android-34" "build-tools;34.0.0"

# Compilar APK de debug
./gradlew assembleDebug

# Compilar APK de release (minificado)
./gradlew assembleRelease
```

Os APKs ficam em `app/build/outputs/apk/debug/` e `app/build/outputs/apk/release/`.

## Testes

A lógica que decide o resultado do diagnóstico é pura (sem Android) justamente para ser
testada. Os testes de JVM cobrem score, heurísticas de risco, peso de bateria, comparação de
versões, formatação e consistência do `FixRegistry`:

```bash
./gradlew testDebugUnitTest     # testes de unidade
./gradlew lintDebug             # lint do Android
```

O workflow `.github/workflows/pr.yml` roda em todo pull request e em push para o `master`,
com dois jobs:

- **verificar** — 45 testes de JVM, `assembleDebug` e lint **bloqueante** (sobram só avisos
  de dependência com versão mais nova e `targetSdk`, que aparecem na aba *Checks*).
- **release-check** — `assembleRelease`, que é o único jeito de exercitar R8, minificação e
  `shrinkResources`. Sem isso, um erro de ofuscação só aparecia no APK que o usuário instala.
  O APK sai não assinado (não há chave no CI); o objetivo é validar o empacotamento.

## APK de release assinado

O `release.keystore` **não é versionado** (está no `.gitignore`). Gere o seu uma vez e
guarde-o em local seguro — perder o keystore impede atualizar um app já instalado:

```bash
keytool -genkeypair -v -keystore release.keystore -alias sysscan \
  -keyalg RSA -keysize 2048 -validity 10000
```

Depois de compilar, assine manualmente:

```bash
zipalign -f 4 app/build/outputs/apk/release/app-release-unsigned.apk dist/app-aligned.apk
apksigner sign --ks release.keystore --ks-key-alias sysscan \
  --out dist/SysScan-v3.4.1-release.apk dist/app-aligned.apk
```

O APK assinado fica em `dist/SysScan-v3.4.1-release.apk` e já pode ser instalado.
No dia a dia não é preciso fazer isso na mão: o GitHub Actions assina e publica a
Release quando você cria uma tag (veja `DEPLOY.md`).

## Permissões

| Permissão | Uso |
|---|---|
| `INTERNET` / `ACCESS_NETWORK_STATE` | Diagnóstico de rede/DNS e consulta à API do GitHub (atualização e VirusTotal) |
| `QUERY_ALL_PACKAGES` | Listar e analisar apps instalados |
| `PACKAGE_USAGE_STATS` | Ranking de consumo por app e tráfego de rede por UID (concedida em Configurações > Acesso especial > Acesso ao uso) |
| `REQUEST_INSTALL_PACKAGES` | Instalar o APK da atualização baixada (só em builds fora da loja) |

O backup do Android está **desativado** (`android:allowBackup="false"`): o histórico de
varreduras e a chave opcional do VirusTotal ficam só no aparelho, fora de backup em nuvem.

Permissões que **não** são pedidas: nada de brilho/configurações do sistema
(`WRITE_SETTINGS` foi removida), nada de microfone, câmera, contatos ou localização.
Bateria, memória e falhas são lidas por APIs públicas (`BatteryManager`,
`ActivityManager`, `DropBoxManager`, `/proc/stat`) — as permissões privilegiadas
`BATTERY_STATS`, `READ_LOGS`, `KILL_BACKGROUND_PROCESSES` e `ACCESS_WIFI_STATE`
não teriam efeito em app comum e foram removidas do manifest.

## Como instalar

1. Habilite "Fontes desconhecidas" em Configurações > Segurança.
2. Copie o APK para o celular (ou use `adb install app-debug.apk`).
3. Abra o app e toque em **Iniciar varredura**.

> A única permissão de acesso especial é o **Acesso ao uso** (`PACKAGE_USAGE_STATS`), que o
> Android concede manualmente em Configurações > Acesso especial > Acesso ao uso. Sem ela o
> app continua funcionando: apenas o ranking de consumo por app fica indisponível.

## Stack

- Kotlin 1.9.24, Android Gradle Plugin 8.3.2, Gradle 8.7
- compileSdk 34, targetSdk 34, minSdk 24 (Android 7.0+)
- Material Components, ViewModel + StateFlow, Coroutines, ViewBinding
- Versão atual: 3.4.1 (sem root)

## Histórico de versões

O que mudou em cada versão está em [CHANGELOG.md](CHANGELOG.md).

## Licença

MIT — uso, cópia, modificação e redistribuição livres, inclusive comerciais, sem custo e
sem obrigação de abrir o código derivado. A única exigência é manter o aviso de copyright.
Veja [LICENSE](LICENSE). O software é fornecido "como está", sem garantias.

Se você publicar um fork na Play Store, troque `applicationId`
(`app/build.gradle.kts`) para não conflitar com esta versão.
