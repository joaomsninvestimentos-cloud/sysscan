# Fluxo de Atualização Automática (CI/CD + OTA)

Este guia explica a **ordem correta** do fluxo para que uma única atualização no
código gere o APK, publique nas plataformas e atualize o app instalado no celular.

> Versão atual: **3.4.0** — o SysScan não requer nem solicita acesso root. O APK é
> compilado e assinado automaticamente pelo GitHub Actions.

## Visão geral

```
push/tag no GitHub
      │
      ▼
GitHub Actions (CI)              ← build automático
      ├─ compila o APK
      ├─ assina com o keystore
      └─ publica como Release (APK anexado)
      │
      ▼
SysScan no celular               ← atualização (OTA) sob confirmação
      ├─ ao abrir, consulta só o metadado da última Release (API do GitHub)
      ├─ compara a versão instalada com a disponível
      └─ se houver nova: mostra o aviso; baixa o APK só quando o usuário confirma
```

Uma única ação (criar uma tag) dispara tudo. Você não precisa subir nada manualmente
nas plataformas.

## Configuração (uma vez)

### 1. Suba o projeto para o GitHub

```bash
git remote add origin https://github.com/joaomsninvestimentos-cloud/sysscan.git
git push -u origin master
```

### 2. Configure os Secrets do repositório

Em **GitHub > Settings > Secrets and variables > Actions**, crie:

| Secret | Valor |
|---|---|
| `KEYSTORE_BASE64` | o arquivo `release.keystore` codificado em base64 |
| `KEYSTORE_PASSWORD` | a senha do keystore |

Use uma senha longa e aleatória (ex.: `openssl rand -base64 24`). A mesma senha protege o
keystore e a chave, e o workflow a passa ao `apksigner` por variável de ambiente
(`--ks-pass env:KEYSTORE_PASSWORD`), não pela linha de comando.

> **Guarde o keystore e a senha em local seguro e fora deste repositório.** Perder o
> keystore impede atualizar qualquer instalação existente: o Android recusa um APK assinado
> com outra chave, e o app (que valida a assinatura antes de instalar) recusa antes disso.

Para gerar o `KEYSTORE_BASE64`:

```bash
base64 -w0 release.keystore
```

> O keystore **não** deve ser commitado no repositório (já está no `.gitignore`).

### 3. Configure o repositório no app

Edite `app/src/main/java/com/sysscan/repair/updater/UpdateChecker.kt` e troque:

```kotlin
const val GITHUB_REPO = "joaomsninvestimentos-cloud/sysscan"
```

pelo seu repositório real (`usuario/repositorio`).

## Publicando uma atualização (o que você faz)

Depois de alterar o código e subir, basta criar uma tag:

```bash
git add .
git commit -m "feat: nova funcionalidade"
git push

# Versão da nova atualização (o app está na 3.4.0)
git tag v3.4.1
git push origin v3.4.1
```

Antes de criar a tag, atualize o `versionName` em `app/build.gradle.kts` (e o `versionCode`).
O workflow **falha de propósito** se a tag não bater com o `versionName`: sem essa checagem,
uma Release com versão divergente faz o app baixar e reinstalar o mesmo APK em loop.

O workflow `build-release.yml` roda, compila, assina e publica a Release `v3.4.1` com
`SysScan.apk` e `SysScan.apk.sha256` anexados. Não é preciso ter JDK nem Android SDK na
máquina: o build acontece no runner do GitHub.

Antes disso, o workflow de PR (`pr.yml`) já precisa estar verde no `master`: ele roda os
testes, o `assembleDebug` e também o `assembleRelease` (R8/minify/shrinkResources). Esse
último é importante porque o erro típico de release — classe ou recurso removido pelo
minificador — não aparece no build de debug e só quebraria no aparelho de quem instala.

## Gerar o APK sem publicar (opcional)

Para apenas obter o APK, execute o workflow manualmente em
**GitHub > Actions > Build e Publicar Release > Run workflow** e marque
**"Só compilar (não assinar nem publicar Release)"** (`build_only`).

Assim o APK **não assinado** de release é guardado como artefato da execução
(`sysscan-debug-build`), em vez de virar uma Release com o nome do branch como tag.

Sem marcar essa opção, uma execução manual em `master` publicaria uma Release com a tag
`master` — o que não é o que você quer, e o app passaria a considerar essa "versão"
(`master` vira `0` na comparação numérica) como candidata a atualização.

## Como o celular recebe a atualização

O app, ao tocar no botão de download (canto superior do app), consulta:

```
https://api.github.com/repos/joaomsninvestimentos-cloud/sysscan/releases/latest
```

- Se a versão da última tag for **maior** que a versão instalada, mostra
  "Nova versão disponível" (nada é baixado automaticamente).
- Ao confirmar, baixa o APK, **confere a assinatura** contra a do app instalado e só então
  abre o instalador do Android. Se a assinatura não bater, o arquivo é apagado e o usuário
  é avisado.
- A primeira vez, o Android pede para permitir "Instalar apps desconhecidos"
  (conceda uma vez para o SysScan).

> A comparação usa a tag da Release (sem o prefixo `v`) contra o
> `versionName` do app. Ex.: tag `v3.4.1` atualiza um app na versão `3.4.0`.

## Como aplicar o mesmo fluxo a outro app

O princípio é idêntico, independente de onde o app foi criado:

1. Coloque o código Android no GitHub (se ainda não está).
2. Copie o workflow `.github/workflows/build-release.yml` para o repositório
   (ajuste o nome do arquivo APK e o keystore, se necessário).
3. No app, adicione um "verificador de atualização" que consulta
   `https://api.github.com/repos/<usuario>/<repo>/releases/latest` — pode
   reutilizar o `UpdateChecker.kt` deste projeto.
4. Configure os Secrets (`KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`).
5. Publique versões criando tags `vX.Y`.

## Vercel (página de download)

Para a página no Vercel sempre apontar para o APK mais recente:

- **Opção A (simples):** a página só precisa ter um link direto para
  `https://github.com/<usuario>/<repo>/releases/latest/download/SysScan.apk`
  — o GitHub redireciona esse link para o APK da última Release, sempre.
- **Opção B (deploy automático):** adicione um workflow extra que, na tag `v*`,
  chama a API de deploy do Vercel (`vercel deploy --prod`) com um webhook/vercel-token.

## Observações

- Atualização automática **silenciosa** (sem pedir confirmação) não é possível no
  Android fora da Play Store — o sistema sempre exige a aprovação do usuário na
  instalação de APK.
- Para distribuição por loja, o mesmo pipeline pode publicar no lançamento interno
  do Google Play (requer o plugin `com.github.triplet.play` + credenciais de serviço).
