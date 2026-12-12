# Os passos: um pedido por vez

A [semente](../semente) já traz blocos, widgets, menu de app, calendário e os blocos úteis.
Estes passos explicam como cada parte foi feita: use para criar do zero, ou para pedir uma variação.
Cole **um passo por vez**, teste no celular e só então vá pro próximo.
Cada passo já traz o cuidado que descobrimos testando de verdade (é por isso que eles são longos: cada frase evita um bug).

1. **Tela em blocos que eu escolho**
   > Transforme a tela inicial em blocos (informações, música, calendário, apps recentes, grade de apps). Segurar num espaço vazio abre um "editar tela": tocar no nome liga/desliga, ▲▼ muda a ordem. Ponha também um botão fixo na barra de cima que abre o editor: se eu desligar todos os blocos, ainda preciso conseguir voltar. **Sem rolagem**: a área dos blocos tem a altura da tela; o editor mede antes e não deixa ligar, aumentar ou pôr widget que não caiba (desfaz e avisa "não cabe na tela"). Vazia, a área continua aceitando o segurar.

2. **Tamanho de cada bloco**
   > No editor, cada bloco tem largura (linha inteira, ½ ou ⅓: os pequenos ficam lado a lado até encher a linha, com a mesma altura) e altura (auto, P, M, G ou a tela toda).

3. **Aparência no editor**
   > O "editar tela" tem duas abas: "aparência" e "blocos". Em aparência: tema (paletas inteiras: Catppuccin, Nord, Gruvbox, Dracula, Tokyo Night, e cada botão mostra as cores do próprio tema), cor de destaque (8 cores + um seletor RGBA com barras R, G, B, A, prévia e campo #RRGGBBAA; alfa mínimo de 40 pra nada sumir) e fundo (montanhas, noite, OLED preto puro e foto da galeria reduzida ao tamanho da tela, com véu escuro). Títulos e bordas seguem a cor de destaque: nada de cor fixa sobrando quando eu trocar o tema.

4. **Widgets do Android**
   > "+ widget do Android" no editor abre uma lista própria e compacta dos widgets instalados: agrupada por app, uma linha por widget com o tamanho, e um filtro no topo. Não use o seletor do sistema (ACTION_APPWIDGET_PICK): no Xiaomi ele fecha sozinho. Use bindAppWidgetIdIfAllowed e, se negar, ACTION_APPWIDGET_BIND; se o widget tiver tela de configuração, abra antes de pôr na tela. O widget fica com todos os toques: intercepte o segurar no contêiner dele (onInterceptTouchEvent com o tempo de long-press) para abrir um menu "remover widget".

5. **Widgets próprios do launcher** (escolha os que quiser)
   > Relógio grande em blocos, tempo de tela de hoje por app (estilo htop), velocidade da rede ao vivo com gráfico, barras dançando quando toca música, lista de tarefas, frase do dia com uma vaquinha em ASCII, cronômetro (guarde a hora de início, assim ele continua contando com o app fechado) e passos de hoje (sensor de passos; peça a permissão ACTIVITY_RECOGNITION só quando eu tocar no bloco). Tudo só atualiza com a tela visível.

6. **Calendário que dá pra usar**
   > Pinte os feriados nacionais (calcule no app: datas fixas + Carnaval, Sexta-feira Santa e Corpus Christi a partir da Páscoa, com um teste do cálculo da Páscoa) e mostre o nome do feriado no menu do dia.
   > Marque com um pontinho os dias que têm evento na agenda (CalendarContract.Instances do mês) e recarregue ao voltar pra tela inicial, senão evento novo não aparece.
   > No calendário, ‹ › ou arrastar pro lado trocam o mês, e tocar no meio volta pro mês atual. Tocar num dia abre um menu: eventos daquele dia (peça READ_CALENDAR só quando eu tocar em "ver eventos"), "+ evento neste dia" (abre a agenda já com a data) e "abrir agenda nesse dia".

7. **Revisão no fim**
   > Faz uma auditoria do app inteiro: bugs, o que gasta bateria à toa, código repetido, o que dá pra apagar. Cada problema com um caso concreto. Depois corrige tudo e testa no celular.

## Ideias pra depois

- "O fundo escolhido vira também o papel de parede da tela de bloqueio."
- "Segurar o botão home abre um assistente de voz na própria tela inicial."
- "Botões próprios nos ajustes rápidos do Android (ex.: limpar RAM, trocar a cor)."
