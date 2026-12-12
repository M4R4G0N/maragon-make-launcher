# Semente: o launcher base

Um launcher pequeno e neutro que **já funciona**. Você copia esta pasta pra sua máquina e transforma no seu launcher conversando com a IA.

O que já vem pronto (testado num celular de verdade):
- **Tela em grade, como no Android** (4, 6 ou 8 colunas): cada bloco, widget ou app fica na célula onde você soltar.
- **Várias telas**: deslize pro lado pra trocar (bolinhas em cima da busca). No modo de edição sempre há uma tela vazia
  no fim, e segurar um bloco ou app na borda da tela leva ele pra tela do lado.
- **Modo de edição**: segurou na tela, cada bloco ganha moldura com bolinhas. As bolinhas redimensionam de célula
  em célula (largura e altura); segurar o meio e arrastar muda o lugar (a célula de destino fica azul, ou vermelha
  se estiver ocupada); o ✕ tira. Embaixo: **Widgets** (blocos do launcher e widgets do Android), **Fundo**
  (escuro, preto OLED ou foto da galeria), **Grade** (4, 6 ou 8 colunas) e **Pronto**.
- **Blocos**: relógio, bateria/RAM/disco, música, calendário, apps mais usados, recentes, tempo de tela, rede,
  tarefas, cronômetro e passos.
- **Widgets do Android**: lista própria com filtro (o seletor do sistema fecha sozinho no Xiaomi).
- **Apps na tela inicial**: na gaveta, segure o app e arraste: a gaveta fecha e o ícone segue o dedo até a célula
  onde você soltar (ou a livre mais perto). Também dá pelo menu: "Pôr na tela inicial".
- **Menu de segurar app** compacto, colado no ícone: informações, tela inicial, fixar no dock, renomear, esconder, desinstalar.
- **Calendário**: ‹ › ou arrastar troca o mês, feriados nacionais em amarelo, pontinho nos dias com evento,
  tocar num dia mostra os eventos, cria evento ou abre a agenda.
- **Gaveta** em tela cheia com busca (Enter abre o 1º), botão "ocultos", deslizar pra cima abre e pra baixo fecha.
- Cuidados que dão trabalho de descobrir: permissão de desinstalar, voltar que não fecha o launcher, nada atualiza
  fora da tela, cada permissão pedida só quando você usa.

## Como usar

```bash
cp -r semente ~/meu-launcher
cd ~/meu-launcher
claude            # abre o Claude Code aqui dentro
```

Depois cole o prompt de [`prompts/03-semente.md`](../prompts/03-semente.md).

## Onde mexer

| Arquivo | O que é | Mexer? |
|---|---|---|
| `src/.../Cores.java` | todas as cores | **sim**: troca o visual inteiro |
| `src/.../Tela.java` | a tela inicial | **sim**: é aqui que o seu launcher fica único |
| `src/.../Main.java` | apps, gaveta, menus, editor, widgets do Android | só pra acrescentar recursos |
| `src/.../Extras.java` | os blocos úteis (recentes, tempo de tela, rede, tarefas, cronômetro, passos) | pra mudar ou criar blocos |
| `src/.../Feriados.java` | feriados nacionais (com teste: `java src/dev/seunome/launcher/Feriados.java`) | não precisa |
| `AndroidManifest.xml` | nome do app, pacote, permissões | troque `package` e `android:label` |
| `res/drawable-nodpi/icone.png` | ícone do app | troque pelo seu |
| `build.sh` | compila sem Gradle | não precisa |

## Compilar e instalar

```bash
./build.sh                      # JDK 17+ e Android SDK (build-tools 36, android-36)
adb install -r out/launcher.apk
```
