# A semente: partir do launcher base

A pasta [`semente/`](../semente) é um launcher que já funciona. Copie pra sua máquina, abra o Claude Code dentro dela e cole o prompt abaixo.
Troque o que está entre `< >` e anexe a imagem do [02-gerar-visual.md](02-gerar-visual.md), se tiver.

```
Esta pasta é um launcher Android em Java puro (sem Gradle, sem bibliotecas) que já funciona.
Leia o README.md e os arquivos em src/ antes de mudar qualquer coisa.

1. Troque o nome do app para "<nome>" e o pacote para "<dev.seunome.launcher>"
   (no AndroidManifest.xml, na pasta src/ e na linha package de cada arquivo .java).
2. Mude o visual para: <igual à imagem anexada | descreva em 3 frases: cores, fonte, estilo>.
   As cores ficam todas em Cores.java e a tela inicial em Tela.java. Main.java e Extras.java são a base: mexa só se precisar.

COMO TRABALHAR
- Compile com ./build.sh. Depois de cada mudança: compile, instale com adb install -r,
  tire print com adb exec-out screencap e olhe o print antes de dizer que está pronto.
  Se a tela ficar preta ou o app fechar, leia adb logcat -b crash.
- Não mude nenhuma configuração do meu celular sem eu pedir.
- Lógica com conta (datas, cálculos) ganha um teste que roda no PC.

REGRAS QUE A SEMENTE JÁ SEGUE (mantenha)
- O voltar nunca fecha o launcher; o botão home fecha a gaveta.
- Fora da tela nada atualiza (bateria). Com a gaveta aberta, a tela inicial fica escondida e para.
- Cada permissão só é pedida quando eu uso o recurso.
- Desinstalar usa ACTION_DELETE e precisa de REQUEST_DELETE_PACKAGES no manifesto.
- Nada de emoji colorido na interface: desenhe os ícones na cor do tema.
- Não repita o que a barra de status do Android já mostra (Wi-Fi, bateria no topo).
- Todas as janelas usam a mesma "folha" (folha/janela/mostrar no Main.java).
```

Com o seu visual funcionando no celular, siga para os [passos](04-passos.md).
