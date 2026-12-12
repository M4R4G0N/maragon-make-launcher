# Pedidos curtos que funcionaram

Pedidos reais feitos enquanto o launcher Arch era construído. Curto + concreto = a IA acerta.
O que vem depois da seta é o que a IA descobriu e fez.

**Visual**
- "a parte das cores, eu clico e não troca. O que significa esse 1 2 3 4 5?" → os números viraram ícones e as cores passaram a trocar o tema.
- "esse ícone de microfone aí é foda" → emoji trocado por um microfone desenhado na cor do tema.
- "não precisa do Wi-Fi e da bateria, já existem na barra de cima" → removidos.
- "a barra da data: ano mês dia hh:mm:ss" → `2026-12-11 22:51:04`.
- "botei tema azul e tem coisas rosas ainda" → títulos e bordas passaram a seguir a cor de destaque.
- "a tela de escolher widget está muito grande" → lista compacta, agrupada por app, com filtro.

**Personalização**
- "segurar no launcher abre o editar tela; tem que ter uma parte pra escolher cor, tema e background" → abas "aparência" e "blocos".
- "se abrir o cor, habilita um RGBA" → seletor com barras R, G, B, A e campo hex.
- "como deixo um widget ocupando a tela toda ou só um pedaço?" → largura ▭/½/⅓ e altura A/P/M/G/T.
- "e se eu quiser 3 widgets no mesmo lugar?" → largura ⅓.
- "limite de widgets na tela, pra não ter scroll" → o editor mede e não deixa passar da tela.

**Calendário**
- "um clique no calendário abre a agenda, não dá pra fazer nada ali?" → setas, menu do dia, criar evento.
- "botei lembrete na agenda e não reflete no calendariozinho" → pontinho nos dias com evento (e o aviso: "lembrete" do Google fica no Google Tasks, que outros apps não leem).
- "e os feriados?" → feriados nacionais calculados no app.
- "arrastar pro lado dentro do calendário move o mês".

**Quando der erro**
- "não consigo apagar o Termux" → faltava a permissão REQUEST_DELETE_PACKAGES (o pedido sumia sem erro).
- "botei um widget e não consigo remover" → o widget engolia o segurar; o contêiner passou a interceptar.
- "removi todos os widgets e não consigo abrir mais o editor" → a área vazia deixou de aceitar o segurar; ganhou um botão fixo (⚙).
