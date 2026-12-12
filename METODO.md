# Método: como criar um app de celular conversando com a IA

É o método que usamos para fazer o launcher Arch deste repositório. Funciona para qualquer app.

## A regra de ouro

**A IA faz, o celular prova, você julga.**
Toda mudança passa por: compilar → instalar → tirar print da tela → a IA olhar o print → você testar com o dedo.
Nunca aceite "pronto" sem print.

## O caminho

| # | Etapa | Arquivo |
|---|---|---|
| 1 | Conectar o celular ao Claude Code | este arquivo |
| 2 | Diagnóstico (só leitura) | [prompts/01-diagnostico.md](prompts/01-diagnostico.md) |
| 3 | Gerar o visual da tela | [prompts/02-gerar-visual.md](prompts/02-gerar-visual.md) |
| 4 | A semente: copiar o launcher base e deixar com a sua cara | [semente/](semente) + [prompts/03-semente.md](prompts/03-semente.md) |
| 5 | Os passos, um por vez | [prompts/04-passos.md](prompts/04-passos.md) |
| 6 | O ciclo curto: usar e reclamar | [prompts/05-pedidos-curtos.md](prompts/05-pedidos-curtos.md) |

## 1. Conectar o celular

Com a depuração sem fio ligada (ver [README](README.md)), diga ao Claude Code:

> Meu celular está em IP:PORTA com depuração sem fio. Conecta pelo adb e confirma que você consegue tirar print da tela.

A partir daí ele instala o app, toca na tela, tira print e lê os erros sozinho.

## 2. Diagnóstico antes de mexer

A IA só **lê**: bateria, apps pré-instalados, RAM, armazenamento. Nada muda sem você dizer "pode".

## 3. Visual

Gere um modelo da tela numa IA de imagem, mande print de um launcher que você gosta, ou descreva em 3 frases (cores, fonte, estilo).

## 4. A semente

Copie a pasta [`semente/`](semente) pra sua máquina, abra o Claude Code dentro dela e cole o prompt da semente com a imagem anexada.
A semente já funciona e já tem o que é chato de descobrir depois (permissão de desinstalar, gaveta que esconde a tela inicial,
janelas num formato só). A IA só troca o nome, as cores (`Cores.java`) e a tela inicial (`Tela.java`).

## 5. Os passos

Um passo por vez, testando no celular. Não cole todos juntos: se algo quebrar, você sabe qual foi.

## 6. O ciclo curto (onde o app fica bom)

Use o celular de verdade e reclame em **uma frase**: "a tela de widgets está muito grande", "botei tema azul e tem coisa rosa".
A IA investiga (print, log do celular), corrige a causa e mostra o print novo.

Quando travar de ideias:

> Analisa o app e me dá ideias do que falta, dentro do tema dele. Só relatório, não muda nada.

Escolha pelos números: "faz a 1, a 5 e a 8".

## Cuidados

- **Configuração do sistema só com o seu ok.** Peça sempre algo que dê pra desfazer.
- **Lógica com conta = teste** que roda no PC (ex.: o cálculo da Páscoa dos feriados).
- **Uma mudança por vez.**
- **Não mexa no celular enquanto a IA testa:** os toques dela caem no lugar errado.
- **Prompt público sem dados pessoais:** nada de IP, e-mail ou lista dos seus apps.
- **Peça uma auditoria no fim** (passo 7): ela acha bug que o uso normal não mostra.
