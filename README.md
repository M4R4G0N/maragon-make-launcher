# maragon-make-launcher

Crie a **sua própria tela inicial de Android** conversando com uma IA (Claude Code), sem saber programar.
Aqui estão o método, os prompts na ordem certa, uma **semente** (launcher base pra você modificar) e um launcher pronto pra instalar.

> O launcher é Java puro: sem Gradle, sem bibliotecas, compila com um script.

## Só quero instalar

Baixe o **`arch-launcher.apk`** em [Releases](https://github.com/M4R4G0N/maragon-make-launcher/releases/latest), instale no celular,
aperte o botão home e escolha **Arch Launcher**. Como usar: [exemplos/arch](exemplos/arch).

## Quero fazer o meu

1. Copie a pasta **[`semente/`](semente)** pra sua máquina: é um launcher que já funciona.
2. Abra o Claude Code dentro dela e siga o **[METODO.md](METODO.md)**.

```
maragon-make-launcher/
├── METODO.md                     ← comece aqui: o passo a passo com a IA
├── prompts/
│   ├── 01-diagnostico.md         ← analisar o celular sem mudar nada
│   ├── 02-gerar-visual.md        ← gerar o modelo da tela numa IA de imagem
│   ├── 03-semente.md             ← o prompt que transforma a semente no seu launcher
│   ├── 04-passos.md              ← os recursos, um pedido por vez
│   └── 05-pedidos-curtos.md      ← como pedir correções (exemplos reais)
├── semente/                      ← o launcher base: copie e modifique
├── referencias/                  ← modelos de tela gerados (Arch e Mac)
└── exemplos/
    └── arch/                     ← o launcher pronto: o que a semente pode virar com os passos
```

## O que você precisa

**No celular**
- Android 9 ou mais novo.
- **Opções do desenvolvedor** ligadas: Configurações → Sobre o telefone → toque 7 vezes em "Número da versão" (no Xiaomi: "Versão do MIUI/HyperOS").
- **Depuração sem fio** ligada (Opções do desenvolvedor). No Xiaomi, ligue também "Depuração USB (configurações de segurança)".
- Celular e PC na **mesma rede Wi-Fi**.

**No PC** (Linux, Windows ou Mac)
- [Claude Code](https://claude.com/claude-code). O launcher e este repositório são grátis; o Claude Code precisa de um plano do Claude.
- Android SDK: `platform-tools` (adb), `build-tools;36.0.0` e `platforms;android-36`.
- JDK 17 ou mais novo.
- Não sabe instalar? Peça ao Claude Code: *"instala o Android SDK e o JDK pra mim e confere se o adb funciona"*.

**Conectar o celular**
```bash
adb pair IP:PORTA      # números em Depuração sem fio → Parear com código
adb connect IP:PORTA
```

## Permissões do launcher

Todas opcionais: cada uma liga um recurso e só é pedida quando você usa.

| Permissão | Para quê |
|---|---|
| Tela inicial padrão | ser o seu launcher |
| Acesso ao uso | dock com os mais usados, apps recentes, htop |
| Acesso às notificações | nome e capa da música tocando |
| Agenda | eventos no calendário |
| Atividade física | contador de passos |
| Widgets | pôr widgets do Android na tela |

Pra voltar ao launcher antigo: Configurações → Apps → Apps padrão → Tela inicial.

---
Feito no canal **Maragon Dev** · https://maragon.dev
