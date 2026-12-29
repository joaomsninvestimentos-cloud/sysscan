# Histórico de versões

O que mudou em cada versão publicada. As notas de cada Release no GitHub são geradas
automaticamente a partir dos PRs; este arquivo resume o efeito para quem usa o app.

## 3.4.1

> A 3.4.0 nunca chegou a ser publicada: o código que entrou no `master` antes dela
> não compilava (`R.string.chat_save` inexistente) e não havia CI em PRs para pegar isso.
> A correção está aqui.

### Score de saúde

- O score antigo dividia a penalidade pelo número de verificações, então 3 problemas
  críticos com 5 de atenção ainda davam nota **83 (verde)**. Agora cada item desconta
  direto (crítico 25, atenção 8, informação 1) e a **cor acompanha o pior item**: com
  crítico na lista não existe mais "tudo certo" verde.

### Atualização (OTA)

- Abrir o app não baixa mais nada: o aviso aparece e o download só começa quando você toca.
- O APK baixado só é instalado se estiver assinado com **a mesma chave** do app instalado
  (comparação por conjunto de certificados), veio de host HTTPS da lista permitida e tem
  até 120 MB. Se a instalação falhar, você vê o código e o motivo em vez de nada acontecer.

### Bateria

- "Uso desde a última carga" em janelas de 1h/24h mostrava o dia inteiro ou o dobro: o
  cálculo agora pareia os eventos de ida e volta ao primeiro plano.
- Medições implausíveis (corrente negativa ou absurda) ficam ocultas em vez de virar número
  sem sentido, e o relatório avisa quando caiu no método aproximado.

### Segurança

- Apps com teclado, launcher ou serviço de acessibilidade deixaram de aparecer como
  suspeitos: as permissões de vínculo (BIND) e `appops` são tratadas como esperadas.
- O cache de hashes é invalidado por tamanho e data do APK, não mais só pelo caminho.
- A varredura de ZIP só roda em apps que já levantaram suspeita.

### Reparos

- "Otimizar memória" prometia encerrar processos de outros apps e sempre respondia
  "0 processo(s) encerrado(s)" — o Android não permite isso sem permissão privilegiada.
  O botão agora abre a lista de apps; o de CPU abre o ranking de consumo.
- Ação de rede que faltava (`network_open_settings`) foi registrada; e um `fixId` fora do
  registro agora avisa em vez de não fazer nada.

### Estabilidade do diagnóstico

- Sem permissão de leitura do registro de falhas, o app dizia "nenhuma falha nas últimas
  24h". Agora informa que o aparelho bloqueou a leitura — o que é diferente de estar tudo bem.

### Infra e build

- CI roda em todo PR e em push no `master`: testes, `assembleDebug`, `assembleRelease`
  (R8/minify) e lint **bloqueante**.
- As telas internas abertas por um reparo não usam mais `Class.forName`: com o R8 do
  release o nome da classe é ofuscado e a ação falharia só no aparelho.
- 45 testes de unidade; release recusa tag que não bata com o `versionName`; APK publicado
  com `SysScan.apk.sha256` ao lado.
- Licença **MIT** e `SECURITY.md` com como reportar problemas.
