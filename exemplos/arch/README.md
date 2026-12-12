# Arch Launcher

Tela inicial no estilo "Arch Linux rice" (Waybar + fastfetch), feita só conversando com a IA seguindo o [método](../../METODO.md).
Modelo visual: [`referencias/arch.png`](../../referencias/arch.png).

## Como usar

| Gesto | O que faz |
|---|---|
| segurar num espaço vazio, num bloco ou tocar ⚙ | abre o **editar tela** |
| deslizar pra cima / tocar ⠿ | gaveta de apps |
| segurar um app | fixar no dock, esconder, renomear, desinstalar, info |
| segurar um widget do Android | remover widget |
| tocar na data e hora | alarmes |
| calendário: ‹ › ou arrastar pro lado | troca o mês |
| calendário: tocar num dia | eventos, feriado, criar evento |
| ⇄ | trocar de launcher |

**Editar tela → aparência:** tema (catppuccin, nord, gruvbox, dracula, tokyo night), cor de destaque (8 cores ou RGBA) e fundo (montanhas, noite, oled, foto).
**Editar tela → blocos:** liga/desliga, largura ▭/½/⅓, altura A/P/M/G/T, ordem ▲▼ e widgets do Android. O editor não deixa passar da altura da tela.

**Blocos:** fastfetch, música, anéis de bateria/RAM, calendário (com feriados e eventos), apps recentes, grade de apps, relógio grande, htop (tempo de tela), rede ao vivo, cava, todo.txt, fortune | cowsay, cronômetro e passos.

## Compilar

```bash
./build.sh                       # precisa de JDK 17+ e Android SDK (build-tools 36, android-36)
adb install -r out/arch-launcher.apk
java src/dev/maragon/arch/Feriados.java   # teste dos feriados
```

## Arquivos

| Arquivo | O que tem |
|---|---|
| `Main.java` | apps, gaveta, menus, editor, widgets do Android, fundo |
| `Arch.java` | a tela inicial: barra, blocos, temas, calendário, fundo desenhado |
| `Extras.java` | os widgets próprios (relógio, htop, rede, cava, todo, fortune, cronômetro, passos) |
| `Feriados.java` | feriados nacionais do Brasil (com teste) |
| `Ouvinte.java` | permite ler a música tocando (acesso às notificações) |
