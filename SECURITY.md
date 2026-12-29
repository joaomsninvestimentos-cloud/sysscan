# Política de segurança

## Como relatar uma vulnerabilidade

**Não abra issue pública** para problemas de segurança.

Use o canal privado do GitHub:

1. Acesse a aba **Security** do repositório.
2. Clique em **Report a vulnerability** (GitHub Security Advisories).
3. Descreva o problema, a versão afetada (`Ajustes > Apps > SysScan` ou a tag da Release) e,
   se possível, os passos para reproduzir.

Você receberá uma resposta pelo próprio advisory. Crédito público é dado no changelog da
Release que corrigir o problema, se você quiser.

## Escopo

O SysScan é um app de diagnóstico distribuído fora da Play Store e **se auto-atualiza**.
Por isso, estes pontos são tratados como alta prioridade:

- instalação de um APK de atualização que não seja assinado com a chave oficial
  (`UpdateChecker.installApk` valida a assinatura do app instalado antes de abrir o
  instalador);
- redirecionamento do download de atualização para um host fora do GitHub;
- qualquer forma de o app enviar dados do aparelho para fora sem ação explícita do usuário;
- chave do VirusTotal do usuário sendo exposta (ela fica só no aparelho, e o backup do app
  está desativado no manifest);
- falsos negativos graves na varredura de segurança (por exemplo, um app com poderes de
  acessibilidade não detectado).

## O que não é um problema de segurança

- A varredura **não** é um antivírus com assinaturas e não usa root: ela aponta indícios
  verificáveis (app oculto, permissões, poderes ativos, origem da instalação, hash do APK).
  Limitações conhecidas estão documentadas no `README.md`.
- O app **não** altera configurações do sistema; ele abre a tela de ajustes correspondente.

## Versões suportadas

Somente a última Release publicada recebe correções de segurança.
