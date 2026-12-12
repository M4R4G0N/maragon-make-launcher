package dev.seunome.launcher;

import android.app.ActivityManager;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ResolveInfo;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.os.BatteryManager;
import android.view.GestureDetector;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextClock;
import android.widget.TextView;

import java.util.Calendar;
import java.util.List;
import java.util.Locale;

/**
 * A tela inicial: uma área de blocos (os que você escolhe no "editar tela"), a busca e o dock.
 * É aqui que o seu launcher fica diferente dos outros: mude este arquivo e o Cores.java.
 */
class Tela extends LinearLayout {
    final Main a;
    final LinearLayout dock;
    final Grade corpo;
    final TextView busca;
    final FrameLayout area;
    final View relogio, info, musica;
    final Calendario calendario;
    Extras extras;
    TextView infoTexto, musTitulo, musArtista;
    final Runnable tique = new Runnable() { public void run() { if (isShown() && getAlpha() > 0) { atualizarVivo(); extras.vivo(); } postDelayed(this, 2000); } };

    // ---------- blocos ----------
    /** blocos que vêm com a semente; "w:<id>" são widgets do Android */
    static final String BLOCOS_PADRAO = "relogio,info,calendario,grade";
    static final String[][] BLOCOS = {{"relogio", "relógio e data"}, {"info", "bateria, RAM e disco"}, {"musica", "música"},
            {"calendario", "calendário"}, {"grade", "apps mais usados"}, {"recentes", "apps recentes"},
            {"tempo", "tempo de tela hoje"}, {"rede", "rede ao vivo"}, {"tarefas", "tarefas"}, {"crono", "cronômetro"}, {"passos", "passos hoje"}};

    View bloco(String id) {
        switch (id) {
            case "relogio": return relogio;
            case "info": return info;
            case "musica": return musica;
            case "calendario": return calendario;
            case "grade": return extras.grade;
            case "recentes": return extras.recentes;
            case "tempo": return extras.tempoTela;
            case "rede": return extras.rede;
            case "tarefas": return extras.tarefas;
            case "crono": return extras.crono;
            case "passos": return extras.passos;
        }
        if (id.startsWith("w:")) return a.widget(Integer.parseInt(id.substring(2)));
        if (id.startsWith("a:")) return appNaTela(id.substring(2));
        return null;
    }

    // ---------- a grade da tela inicial, como no Android: 4 colunas, cada coisa no seu lugar ----------
    /** colunas da grade: 4, 6 ou 8 (botão "Grade" no modo de edição) */
    int COLS;
    boolean faltouLugar, esperandoMedida;

    /** tamanho inicial (colunas x linhas) de cada bloco */
    int[] tamanhoPadrao(String id) {
        if (id.startsWith("w:") || id.startsWith("a:")) return tamanhoBase(id);
        int[] t = tamanhoBase(id);  // pensado em 4 colunas: aumenta junto com a grade
        return new int[]{Math.max(1, Math.round(t[0] * COLS / 4f)), Math.max(1, Math.round(t[1] * COLS / 4f))};
    }

    int[] tamanhoBase(String id) {
        if (id.startsWith("a:")) return new int[]{1, 1};
        if (id.startsWith("w:")) {
            android.appwidget.AppWidgetProviderInfo i = a.awm().getAppWidgetInfo(Integer.parseInt(id.substring(2)));
            if (i == null || corpo.cw == 0) return new int[]{4, 2};
            return new int[]{Math.max(1, Math.min(COLS, (int) Math.ceil(i.minWidth / corpo.cw))), Math.max(1, Math.min(corpo.linhas, (int) Math.ceil(i.minHeight / corpo.ch)))};
        }
        switch (id) {
            case "calendario": return new int[]{4, 3};
            case "relogio": case "info": case "recentes": case "rede": case "tarefas": case "crono": case "passos": return new int[]{2, 2};
        }
        return new int[]{4, 2};
    }

    /** posição salva: {coluna, linha, largura, altura, tela} em células */
    int[] pos(String id) {
        String s = a.sp.getString("pos:" + id, null);
        if (s == null) return null;
        String[] p = s.split(",");
        return new int[]{Integer.parseInt(p[0]), Integer.parseInt(p[1]), Integer.parseInt(p[2]), Integer.parseInt(p[3]), p.length > 4 ? Integer.parseInt(p[4]) : 0};
    }

    void salvarPos(String id, int[] p) { a.sp.edit().putString("pos:" + id, p[0] + "," + p[1] + "," + p[2] + "," + p[3] + "," + (p.length > 4 ? p[4] : pagina)).apply(); }

    // ---------- várias telas, como no Android ----------
    int pagina, paginas = 1, ultimaUsada;
    TextView removerTela;
    boolean gestoUsado;  // um bloco (calendário, edição) já usou o arrasto: não troca de tela
    LinearLayout pontos;

    /** tira a tela vazia atual; as telas depois dela andam uma pra trás */
    void removerPagina() {
        android.content.SharedPreferences.Editor e = a.sp.edit();
        for (String id : a.blocos()) {
            int[] p = pos(id);
            if (p != null && p[4] > pagina) e.putString("pos:" + id, p[0] + "," + p[1] + "," + p[2] + "," + p[3] + "," + (p[4] - 1));
        }
        e.putInt("paginas", Math.max(1, a.sp.getInt("paginas", 1) - 1)).apply();
        if (pagina > 0) pagina--;
        montarBlocos();
    }

    void trocarPagina(int dir) {
        int nova = pagina + dir;
        if (nova < 0 || nova >= paginas) return;
        pagina = nova;
        montarBlocos();
        for (View v : new View[]{corpo, edicao}) {  // as molduras deslizam junto com os blocos
            v.animate().cancel();
            v.setTranslationX(dir * corpo.getWidth() * 0.3f); v.setAlpha(0.3f);
            v.animate().translationX(0).alpha(1).setDuration(180).start();
        }
    }

    /** arrastando algo perto da borda da tela por um instante: passa pra tela do lado */
    int bordaLado;
    final Runnable virarBorda = () -> {
        if (bordaLado == 0) return;
        if (bordaLado > 0 && pagina + 1 >= paginas && pagina > ultimaUsada) { bordaLado = 0; return; }  // já está numa tela vazia: não cria outra
        if (bordaLado > 0 && pagina + 1 >= paginas) {  // arrastou pra depois da última: tela nova (fica salva)
            Tela.this.a.sp.edit().putInt("paginas", pagina + 2).apply();
            paginas = pagina + 2;
        }
        int de = pagina;
        trocarPagina(bordaLado);
        if (pagina != de) { Tela.this.edicao.mudouPagina(); performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK); }
        bordaLado = 0;
    };

    void bordaArrasto(float rawX) {
        int lado = rawX < 0 ? 0 : rawX < a.dp(40) ? -1 : rawX > getWidth() - a.dp(40) ? 1 : 0;
        if (lado == bordaLado) return;
        removeCallbacks(virarBorda);
        bordaLado = lado;
        if (lado != 0) postDelayed(virarBorda, 650);
    }

    void montarPontos() {
        pontos.removeAllViews();
        pontos.setVisibility(paginas > 1 ? VISIBLE : INVISIBLE);
        for (int i = 0; i < paginas; i++) {
            View p = new View(a);
            p.setBackground(Cores.cartao(a, i == pagina ? Cores.TEXTO : (Cores.SUB & 0x00FFFFFF) | 0x66000000, 0, 4));
            LayoutParams l = new LayoutParams(a.dp(i == pagina ? 16 : 7), a.dp(7)); l.leftMargin = l.rightMargin = a.dp(3);
            pontos.addView(p, l);
        }
    }

    boolean dentro(int[] p) { return p[0] >= 0 && p[1] >= 0 && p[2] >= 1 && p[3] >= 1 && p[0] + p[2] <= COLS && p[1] + p[3] <= corpo.linhas; }

    /** células ocupadas por todos os blocos na tela, menos "exceto" */
    boolean[][] mapa(String exceto) {
        boolean[][] m = new boolean[corpo.linhas][COLS];
        for (int i = 0; i < corpo.getChildCount(); i++) {
            View c = corpo.getChildAt(i);
            String id = (String) ((Object[]) c.getTag())[1];
            if (id.equals(exceto)) continue;
            marcar(m, (int[]) ((Object[]) c.getTag())[0]);
        }
        return m;
    }

    static void marcar(boolean[][] m, int[] p) { for (int y = p[1]; y < p[1] + p[3]; y++) for (int x = p[0]; x < p[0] + p[2]; x++) m[y][x] = true; }

    boolean livre(boolean[][] m, int[] p) {
        if (!dentro(p)) return false;
        for (int y = p[1]; y < p[1] + p[3]; y++) for (int x = p[0]; x < p[0] + p[2]; x++) if (m[y][x]) return false;
        return true;
    }

    /** primeiro lugar livre de cima pra baixo; se não couber, tenta menor */
    int[] acharLugar(boolean[][] m, int w, int h) {
        for (; h >= 1; h--)
            for (int ww = w; ww >= 1; ww--)
                for (int y = 0; y + h <= corpo.linhas; y++)
                    for (int x = 0; x + ww <= COLS; x++) { int[] p = {x, y, ww, h}; if (livre(m, p)) return p; }
        return null;
    }

    void montarBlocos() {
        if (area.getHeight() == 0) {  // ainda sem medida: monta depois do primeiro layout
            if (!esperandoMedida) { esperandoMedida = true; area.post(() -> { esperandoMedida = false; montarBlocos(); }); }
            return;
        }
        corpo.calcular(area.getWidth(), area.getHeight());
        corpo.removeAllViews();
        faltouLugar = false;
        java.util.Map<Integer, boolean[][]> mapas = new java.util.HashMap<>();
        java.util.function.IntFunction<boolean[][]> mapaDe = pg -> mapas.computeIfAbsent(pg, k -> new boolean[corpo.linhas][COLS]);
        List<String> semLugar = new java.util.ArrayList<>();
        int ultima = 0;
        for (String id : a.blocos()) {
            View v = bloco(id);
            if (v == null) continue;
            int[] p = pos(id);
            if (p != null && livre(mapaDe.apply(p[4]), p)) {
                marcar(mapaDe.apply(p[4]), p);
                ultima = Math.max(ultima, p[4]);
                if (p[4] == pagina) por(v, p, id);
            } else semLugar.add(id);
        }
        for (String id : semLugar) {  // sem lugar: na tela atual, senão na próxima com espaço
            int[] t = pos(id) != null ? new int[]{pos(id)[2], pos(id)[3]} : tamanhoPadrao(id);
            int[] p = null; int pg = pagina;
            for (; pg < pagina + 8 && p == null; pg++) p = acharLugar(mapaDe.apply(pg), t[0], t[1]);
            if (p == null) { faltouLugar = true; continue; }
            pg--;
            int[] q = {p[0], p[1], p[2], p[3], pg};
            salvarPos(id, q); marcar(mapaDe.apply(pg), q);
            ultima = Math.max(ultima, pg);
            if (pg == pagina) por(bloco(id), q, id);
        }
        ultimaUsada = ultima;
        int salvas = Math.max(a.sp.getInt("paginas", 1), ultima + 1);
        if (editando && pagina >= salvas) { salvas = pagina + 1; a.sp.edit().putInt("paginas", salvas).apply(); }  // foi pra tela nova: ela fica
        paginas = editando ? salvas + 1 : salvas;  // editando: sempre uma tela vazia a mais no fim
        if (removerTela != null) removerTela.setVisibility(editando && corpo.getChildCount() == 0 && pagina < salvas && salvas > 1 ? VISIBLE : GONE);
        if (pagina >= paginas) { pagina = paginas - 1; montarBlocos(); return; }
        montarPontos();
        if (edicao != null) edicao.invalidate();
    }

    void por(View v, int[] p, String id) {
        if (v.getParent() != null) ((ViewGroup) v.getParent()).removeView(v);
        if (!id.startsWith("w:") && !id.startsWith("a:")) v.setOnLongClickListener(x -> { entrarEdicao(); return true; });
        v.setTranslationX(0); v.setTranslationY(0); v.setAlpha(1);
        v.setTag(new Object[]{p, id});
        corpo.addView(v);
    }

    /** o ViewGroup da grade: mede e posiciona cada filho nas células dele */
    class Grade extends ViewGroup {
        int linhas = 6; float cw, ch;
        Grade() { super(Tela.this.getContext()); }

        void calcular(int w, int h) {
            if (h <= 0) return;
            linhas = Math.max(4, Math.round(h / (w / (float) COLS)));  // células quase quadradas
            cw = w / (float) COLS; ch = h / (float) linhas;
        }

        android.graphics.RectF ret(int[] p) {
            float g = a.dp(5);
            return new android.graphics.RectF(p[0] * cw + g, p[1] * ch + g, (p[0] + p[2]) * cw - g, (p[1] + p[3]) * ch - g);
        }

        @Override protected void onMeasure(int ws, int hs) {
            int w = MeasureSpec.getSize(ws), h = MeasureSpec.getSize(hs);
            setMeasuredDimension(w, h);
            calcular(w, h);
            for (int i = 0; i < getChildCount(); i++) {
                View c = getChildAt(i);
                android.graphics.RectF r = ret((int[]) ((Object[]) c.getTag())[0]);
                c.measure(MeasureSpec.makeMeasureSpec((int) r.width(), MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec((int) r.height(), MeasureSpec.EXACTLY));
            }
        }

        @Override protected void onLayout(boolean mudou, int l, int t, int r, int b) {
            for (int i = 0; i < getChildCount(); i++) {
                View c = getChildAt(i);
                android.graphics.RectF q = ret((int[]) ((Object[]) c.getTag())[0]);
                c.layout((int) q.left, (int) q.top, (int) q.left + c.getMeasuredWidth(), (int) q.top + c.getMeasuredHeight());
            }
        }
    }

    /** app solto na tela inicial (arrastado da gaveta ou "Pôr na tela inicial") */
    final java.util.Map<String, View> appsNaTela = new java.util.HashMap<>();

    View appNaTela(String chave) {
        ResolveInfo r = a.porChave(chave);
        if (r == null) return null;
        View pronto = appsNaTela.get(chave);
        if (pronto != null) return pronto;
        LinearLayout item = new LinearLayout(a);
        item.setOrientation(VERTICAL); item.setGravity(Gravity.CENTER);
        ImageView ic = new ImageView(a); ic.setImageDrawable(a.icone(r));
        item.addView(ic, new LayoutParams(a.dp(52), a.dp(52)));
        TextView nm = a.texto(a.nome(r), 11, Cores.TEXTO, false);
        nm.setGravity(Gravity.CENTER); nm.setSingleLine(true); nm.setEllipsize(android.text.TextUtils.TruncateAt.END);
        nm.setShadowLayer(a.dp(3), 0, 0, 0xCC000000);
        LayoutParams ln = new LayoutParams(-1, -2); ln.topMargin = a.dp(4);
        item.addView(nm, ln);
        item.setOnClickListener(v -> a.abrir(r));
        item.setOnLongClickListener(v -> { a.menuApp(v, r); a.segurado = r; return true; });  // mexer o dedo = arrastar
        appsNaTela.put(chave, item);
        return item;
    }

    /** soltar um app arrastado da gaveta: na célula do dedo, ou na livre mais perto */
    void soltarApp(String chave, float x, float y) {
        String id = "a:" + chave;
        boolean[][] m = mapa(id);
        int cx = Math.max(0, Math.min(COLS - 1, (int) (x / corpo.cw))), cy = Math.max(0, Math.min(corpo.linhas - 1, (int) (y / corpo.ch)));
        int[] melhor = null; double dist = 1e9;
        for (int yy = 0; yy < corpo.linhas; yy++) for (int xx = 0; xx < COLS; xx++) {
            double d = Math.hypot(xx - cx, yy - cy);
            if (!m[yy][xx] && d < dist) { dist = d; melhor = new int[]{xx, yy, 1, 1, pagina}; }
        }
        if (melhor == null) { android.widget.Toast.makeText(a, "tela cheia", android.widget.Toast.LENGTH_SHORT).show(); return; }
        List<String> l = a.blocos();
        if (!l.contains(id)) l.add(id);
        a.salvarBlocos(l);
        salvarPos(id, melhor);
        montarBlocos();
        performHapticFeedback(android.view.HapticFeedbackConstants.CONFIRM);
    }

    LayoutParams topo(int w, int h) { LayoutParams l = new LayoutParams(w, h); l.topMargin = a.dp(10); return l; }

    LinearLayout cartao() {
        LinearLayout c = new LinearLayout(a);
        c.setOrientation(VERTICAL);
        c.setPadding(a.dp(16), a.dp(14), a.dp(16), a.dp(14));
        c.setBackground(Cores.cartao(a, Cores.CARTAO, Cores.BORDA, 18));
        return c;
    }

    TextView rotulo(String s) { TextView t = a.texto(s, 12, Cores.DESTAQUE, true); t.setPadding(0, 0, 0, a.dp(6)); return t; }

    Tela(Main a) {
        super(a);
        this.a = a;
        setOrientation(VERTICAL);
        setFitsSystemWindows(true);
        setPadding(a.dp(16), a.dp(8), a.dp(16), a.dp(12));

        relogio = montarRelogio();
        info = montarInfo();
        musica = montarMusica();
        calendario = new Calendario();
        calendario.setBackground(Cores.cartao(a, Cores.CARTAO, Cores.BORDA, 18));
        calendario.setMinimumHeight(a.dp(170));
        extras = new Extras(this, a);

        area = new FrameLayout(a);  // do tamanho da tela, sem rolagem
        COLS = a.sp.getInt("colunas", 4);
        corpo = new Grade();
        pontos = new LinearLayout(a); pontos.setGravity(Gravity.CENTER);
        removerTela = a.texto("✕  remover esta tela", 13, Cores.PERIGO, true);
        removerTela.setGravity(Gravity.CENTER);
        removerTela.setPadding(a.dp(14), a.dp(8), a.dp(14), a.dp(8));
        removerTela.setBackground(Cores.cartao(a, Cores.CARTAO, Cores.PERIGO, 14));
        removerTela.setVisibility(GONE);
        removerTela.setOnClickListener(v -> removerPagina());
        area.addView(corpo, new FrameLayout.LayoutParams(-1, -1));
        edicao = new Edicao();
        area.addView(edicao, new FrameLayout.LayoutParams(-1, -1));
        addView(area, new LayoutParams(-1, 0, 1f));
        // segurar no vazio abre o editor (vale também com todos os blocos desligados)
        OnLongClickListener editar = v -> { entrarEdicao(); return true; };
        setOnLongClickListener(editar); area.setOnLongClickListener(editar); corpo.setOnLongClickListener(editar);
        montarBlocos();

        LayoutParams lp = new LayoutParams(-1, a.dp(16)); lp.topMargin = a.dp(4);
        addView(pontos, lp);
        LayoutParams lr = new LayoutParams(-2, -2); lr.gravity = Gravity.CENTER_HORIZONTAL; lr.topMargin = a.dp(6);
        addView(removerTela, lr);
        busca = a.texto("buscar app", 15, Cores.SUB, false);
        busca.setPadding(a.dp(16), a.dp(12), a.dp(16), a.dp(12));
        busca.setBackground(Cores.cartao(a, Cores.CARTAO, Cores.DESTAQUE, 14));
        busca.setOnClickListener(v -> a.abrirGaveta(true));
        addView(busca, topo(-1, -2));

        dock = new LinearLayout(a);
        dock.setGravity(Gravity.CENTER);
        dock.setPadding(a.dp(8), a.dp(6), a.dp(8), a.dp(6));
        dock.setBackground(Cores.cartao(a, Cores.CARTAO, Cores.BORDA, 20));
        LayoutParams ld = new LayoutParams(-2, a.dp(60));
        ld.topMargin = a.dp(12); ld.gravity = Gravity.CENTER_HORIZONTAL;
        addView(dock, ld);

        barraEdicao = montarBarraEdicao();
        LayoutParams lb2 = new LayoutParams(-1, -2); lb2.topMargin = a.dp(10);
        addView(barraEdicao, lb2);
    }

    View montarRelogio() {
        LinearLayout c = cartao();
        TextClock hora = new TextClock(a);
        hora.setFormat24Hour("HH:mm"); hora.setFormat12Hour("HH:mm");
        hora.setTextSize(56); hora.setTextColor(Cores.TEXTO);
        hora.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        hora.setIncludeFontPadding(false);
        c.addView(hora);
        TextClock data = new TextClock(a);
        data.setFormat24Hour("EEEE, d 'de' MMMM"); data.setFormat12Hour("EEEE, d 'de' MMMM");
        data.setTextSize(15); data.setTextColor(Cores.SUB);
        c.addView(data);
        c.setOnClickListener(v -> a.abrirSeguro(new Intent(android.provider.AlarmClock.ACTION_SHOW_ALARMS)));
        return c;
    }

    View montarInfo() {
        LinearLayout c = cartao();
        c.addView(rotulo("celular"));
        infoTexto = a.texto("", 13, Cores.TEXTO, false);
        infoTexto.setLineSpacing(0, 1.3f);
        c.addView(infoTexto);
        return c;
    }

    View montarMusica() {
        LinearLayout c = cartao();
        c.addView(rotulo("música"));
        musTitulo = a.texto("nada tocando", 14, Cores.TEXTO, true);
        musTitulo.setSingleLine(true); musTitulo.setEllipsize(android.text.TextUtils.TruncateAt.END);
        musArtista = a.texto("", 12, Cores.SUB, false);
        musArtista.setSingleLine(true); musArtista.setEllipsize(android.text.TextUtils.TruncateAt.END);
        c.addView(musTitulo); c.addView(musArtista);
        LinearLayout bt = new LinearLayout(a);
        bt.setGravity(Gravity.CENTER);
        String[] s = {"⏮", "⏯", "⏭"};
        int[] k = {android.view.KeyEvent.KEYCODE_MEDIA_PREVIOUS, android.view.KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, android.view.KeyEvent.KEYCODE_MEDIA_NEXT};
        for (int i = 0; i < 3; i++) {
            TextView b = a.texto(s[i], 16, i == 1 ? Cores.FUNDO : Cores.TEXTO, true);
            b.setGravity(Gravity.CENTER);
            if (i == 1) b.setBackground(Cores.cartao(a, Cores.DESTAQUE, 0, 10));
            final int tecla = k[i];
            b.setOnClickListener(v -> a.tecla(tecla));
            bt.addView(b, new LayoutParams(0, a.dp(34), 1f));
        }
        LayoutParams lb = new LayoutParams(-1, -2); lb.topMargin = a.dp(8);
        c.addView(bt, lb);
        // sem acesso às notificações o Android não mostra o nome da música: tocar no bloco leva até a configuração
        c.setOnClickListener(v -> { if (!a.temOuvinte()) a.abrirSeguro(new Intent(android.provider.Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)); });
        return c;
    }

    /** chamado pelo Main ao abrir e quando os apps mudam: dock = 5 primeiros (fixados e mais usados) */
    void atualizar(List<ResolveInfo> ordem) {
        dock.removeAllViews();
        for (int i = 0; i < Math.min(5, ordem.size()); i++) {
            ResolveInfo r = ordem.get(i);
            ImageView ic = new ImageView(a);
            ic.setImageDrawable(a.icone(r));
            ic.setPadding(a.dp(8), a.dp(8), a.dp(8), a.dp(8));
            ic.setContentDescription(a.nome(r));
            ic.setOnClickListener(v -> a.abrir(r));
            ic.setOnLongClickListener(v -> { a.menuApp(v, r); return true; });
            dock.addView(ic, new LayoutParams(a.dp(52), a.dp(52)));
        }
        TextView todos = a.texto("⋯", 22, Cores.TEXTO, true);
        todos.setGravity(Gravity.CENTER);
        todos.setContentDescription("todos os apps");
        todos.setOnClickListener(v -> a.abrirGaveta(false));
        dock.addView(todos, new LayoutParams(a.dp(52), a.dp(52)));
        extras.atualizar(ordem);
        atualizarVivo();
        calendario.invalidate();
    }

    void atualizarVivo() {
        Intent b = a.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        int bat = b == null ? 0 : b.getIntExtra(BatteryManager.EXTRA_LEVEL, 0) * 100 / Math.max(1, b.getIntExtra(BatteryManager.EXTRA_SCALE, 100));
        ActivityManager.MemoryInfo m = new ActivityManager.MemoryInfo();
        ((ActivityManager) a.getSystemService(Context.ACTIVITY_SERVICE)).getMemoryInfo(m);
        android.os.StatFs fs = new android.os.StatFs(android.os.Environment.getDataDirectory().getPath());
        float gb = 1024f * 1024 * 1024;
        infoTexto.setText(String.format(Locale.ROOT, "bateria  %d%%\nRAM      %.1f / %.1f GB\ndisco    %.0f / %.0f GB", bat,
                (m.totalMem - m.availMem) / gb, m.totalMem / gb, (fs.getTotalBytes() - fs.getAvailableBytes()) / gb, fs.getTotalBytes() / gb));
        infoTexto.setTypeface(Typeface.MONOSPACE);
        android.media.MediaMetadata md = a.musicaTocando();
        boolean tocando = ((android.media.AudioManager) a.getSystemService(Context.AUDIO_SERVICE)).isMusicActive();
        String titulo = md == null ? null : md.getString(android.media.MediaMetadata.METADATA_KEY_TITLE);
        musTitulo.setText(titulo != null ? titulo : tocando ? "tocando música" : "nada tocando");
        String artista = md == null ? null : md.getString(android.media.MediaMetadata.METADATA_KEY_ARTIST);
        musArtista.setText(artista != null ? artista : tocando && !a.temOuvinte() ? "toque aqui pra ver o nome" : "");
    }

    // ---------- modo de edição, como no Android: segurou, tudo na tela fica editável ----------
    boolean editando;
    Edicao edicao;
    LinearLayout barraEdicao;

    void entrarEdicao() {
        if (editando) return;
        editando = true;
        performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS);
        busca.setVisibility(GONE); dock.setVisibility(GONE);
        barraEdicao.setVisibility(VISIBLE);
        edicao.setVisibility(VISIBLE);
        edicao.setAlpha(0); edicao.animate().alpha(1).setDuration(160).start();
        montarBlocos();  // aparece a tela vazia no fim
    }

    void sairEdicao() {
        if (!editando) return;
        editando = false;
        busca.setVisibility(VISIBLE); dock.setVisibility(VISIBLE);
        barraEdicao.setVisibility(GONE);
        edicao.setVisibility(GONE);
        montarBlocos();
    }

    void escolherGrade() {
        LinearLayout m = a.folha();
        TextView t = a.texto("Grade da tela", 20, Cores.TEXTO, true); t.setPadding(a.dp(4), 0, 0, a.dp(10));
        m.addView(t);
        android.app.AlertDialog d = a.janela(m);
        for (int n : new int[]{4, 6, 8})
            a.opcao(m, String.valueOf(n), n + " colunas" + (n == COLS ? "  ✓" : ""), n == 4 ? "blocos maiores, como o Android" : n == 6 ? "meio-termo" : "ajuste mais fino",
                    n == COLS ? Cores.DESTAQUE : Cores.SUB, () -> { d.dismiss(); mudarColunas(n); });
        a.mostrar(d);
    }

    /** troca o número de colunas e leva cada bloco proporcionalmente pra grade nova */
    void mudarColunas(int n) {
        if (n == COLS) return;
        float f = n / (float) COLS;
        android.content.SharedPreferences.Editor e = a.sp.edit();
        for (String id : a.blocos()) {
            int[] p = pos(id);
            if (p == null) continue;
            e.putString("pos:" + id, Math.round(p[0] * f) + "," + Math.round(p[1] * f) + "," + Math.max(1, Math.round(p[2] * f)) + "," + Math.max(1, Math.round(p[3] * f)) + "," + p[4]);
        }
        e.putInt("colunas", n).apply();
        COLS = n;
        montarBlocos();
    }

    LinearLayout montarBarraEdicao() {
        LinearLayout b = new LinearLayout(a);
        b.setGravity(Gravity.CENTER);
        b.setVisibility(GONE);
        String[][] bt = {{"▣", "Widgets"}, {"◐", "Fundo"}, {"▦", "Grade"}, {"✓", "Pronto"}};
        Runnable[] acoes = {a::adicionar, a::escolherFundo, this::escolherGrade, this::sairEdicao};
        for (int i = 0; i < 4; i++) {
            LinearLayout c = new LinearLayout(a);
            c.setOrientation(VERTICAL); c.setGravity(Gravity.CENTER);
            c.setPadding(0, a.dp(10), 0, a.dp(8));
            boolean pronto = i == 3;
            c.setBackground(Cores.cartao(a, pronto ? Cores.DESTAQUE : Cores.CARTAO, pronto ? 0 : Cores.BORDA, 18));
            TextView g = a.texto(bt[i][0], 20, pronto ? Cores.FUNDO : Cores.DESTAQUE, true); g.setGravity(Gravity.CENTER); c.addView(g);
            TextView n = a.texto(bt[i][1], 12, pronto ? Cores.FUNDO : Cores.TEXTO, pronto); n.setGravity(Gravity.CENTER); c.addView(n);
            final Runnable acao = acoes[i];
            c.setOnClickListener(v -> acao.run());
            LayoutParams l = new LayoutParams(0, -2, 1f); if (i > 0) l.leftMargin = a.dp(10);
            b.addView(c, l);
        }
        return b;
    }

    /**
     * camada por cima da grade no modo de edição: moldura com bolinhas em cada bloco.
     * Bolinhas = redimensionar de célula em célula, segurar o meio e arrastar = mudar de lugar, ✕ = tirar.
     */
    class Edicao extends View {
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        String alvo; View vAlvo;
        int modo, lado;  // modo 1 mover, 2 redimensionar; lado: 1 esq, 2 dir, 4 cima, 8 baixo
        float x0, y0; int[] p0, previa; boolean previaOk;
        final Runnable pegar = () -> { if (alvo != null) { modo = 1; performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS); vAlvo.setAlpha(0.85f); vAlvo.bringToFront(); invalidate(); } };

        Edicao() { super(Tela.this.getContext()); setVisibility(GONE); }

        /** o bloco arrastado foi junto pra outra tela: continua o arrasto a partir de onde o dedo está */
        void mudouPagina() {
            if (alvo == null || modo != 1) return;
            float tx = vAlvo.getTranslationX(), ty = vAlvo.getTranslationY();
            int[] q = {p0[0], p0[1], p0[2], p0[3], pagina};
            if (!livre(mapa(alvo), q)) { int[] l = acharLugar(mapa(alvo), p0[2], p0[3]); if (l == null) return; q = new int[]{l[0], l[1], l[2], l[3], pagina}; }
            salvarPos(alvo, q);
            montarBlocos();
            vAlvo = bloco(alvo); p0 = q.clone();
            x0 += 0; y0 += 0;
            vAlvo.setTranslationX(tx); vAlvo.setTranslationY(ty); vAlvo.setAlpha(0.85f);
        }

        int[] posDe(View v) { return (int[]) ((Object[]) v.getTag())[0]; }
        String idDe(View v) { return (String) ((Object[]) v.getTag())[1]; }

        @Override protected void onDraw(Canvas c) {
            float d = getResources().getDisplayMetrics().density, r = 6 * d;
            p.setStyle(Paint.Style.FILL);
            p.setColor((Cores.SUB & 0x00FFFFFF) | 0x55000000);  // pontinhos da grade
            for (int y = 0; y <= corpo.linhas; y++) for (int x = 0; x <= COLS; x++) c.drawCircle(x * corpo.cw, y * corpo.ch, 1.6f * d, p);
            if (previa != null) {
                p.setColor(((previaOk ? Cores.DESTAQUE : Cores.PERIGO) & 0x00FFFFFF) | 0x33000000);
                c.drawRoundRect(corpo.ret(previa), 18 * d, 18 * d, p);
            }
            for (int i = 0; i < corpo.getChildCount(); i++) {
                View v = corpo.getChildAt(i);
                android.graphics.RectF b = corpo.ret(posDe(v));
                b.offset(v.getTranslationX(), v.getTranslationY());
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2 * d); p.setColor(Cores.DESTAQUE);
                c.drawRoundRect(b, 18 * d, 18 * d, p);
                p.setStyle(Paint.Style.FILL);
                float[][] bol = {{b.centerX(), b.bottom}, {b.left, b.centerY()}, {b.right, b.centerY()}, {b.centerX(), b.top}};
                for (float[] k : bol) { p.setColor(Cores.DESTAQUE); c.drawCircle(k[0], k[1], r, p); p.setColor(Cores.FUNDO); c.drawCircle(k[0], k[1], r * 0.45f, p); }
                float x = b.right - 14 * d, y = b.top + 14 * d, k = 3.5f * d;  // ✕ dentro do canto
                p.setColor(Cores.PERIGO); c.drawCircle(x, y, 10 * d, p);
                p.setColor(Cores.FUNDO); p.setStrokeWidth(2.2f * d); p.setStyle(Paint.Style.STROKE);
                c.drawLine(x - k, y - k, x + k, y + k, p); c.drawLine(x - k, y + k, x + k, y - k, p);
            }
        }

        @Override public boolean onTouchEvent(MotionEvent e) {
            float d = getResources().getDisplayMetrics().density, x = e.getX(), y = e.getY();
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    alvo = null; vAlvo = null; modo = 0; lado = 0; previa = null;
                    x0 = x; y0 = y;
                    gestoUsado = false;
                    for (int i = corpo.getChildCount() - 1; i >= 0; i--) {
                        View v = corpo.getChildAt(i);
                        android.graphics.RectF b = corpo.ret(posDe(v)), grande = new android.graphics.RectF(b);
                        grande.inset(-14 * d, -14 * d);
                        if (!grande.contains(x, y)) continue;
                        alvo = idDe(v); vAlvo = v; p0 = posDe(v).clone();
                        gestoUsado = true;
                        if (Math.hypot(x - (b.right - 14 * d), y - (b.top + 14 * d)) < 18 * d) {  // ✕
                            List<String> l = a.blocos(); l.remove(alvo);
                            if (alvo.startsWith("w:")) a.apagarWidget(Integer.parseInt(alvo.substring(2)));
                            a.sp.edit().remove("pos:" + alvo).apply();
                            a.salvarBlocos(l); montarBlocos(); alvo = null; return true;
                        }
                        float perto = 22 * d;
                        if (Math.abs(y - b.bottom) < perto && Math.abs(x - b.centerX()) < 2 * perto) lado = 8;
                        else if (Math.abs(y - b.top) < perto && Math.abs(x - b.centerX()) < 2 * perto) lado = 4;
                        else if (Math.abs(x - b.left) < perto && Math.abs(y - b.centerY()) < 2 * perto) lado = 1;
                        else if (Math.abs(x - b.right) < perto && Math.abs(y - b.centerY()) < 2 * perto) lado = 2;
                        if (lado != 0) modo = 2;
                        else postDelayed(pegar, android.view.ViewConfiguration.getLongPressTimeout());
                        return true;
                    }
                    return true;
                case MotionEvent.ACTION_MOVE: {
                    if (alvo == null) return true;
                    float dx = x - x0, dy = y - y0;
                    if (modo == 0 && Math.hypot(dx, dy) > 10 * d) {  // no modo de edição o arrasto começa na hora, sem esperar
                        removeCallbacks(pegar);
                        pegar.run();
                    }
                    if (modo == 1) {
                        vAlvo.setTranslationX(dx); vAlvo.setTranslationY(dy);
                        previa = new int[]{Math.round(p0[0] + dx / corpo.cw), Math.round(p0[1] + dy / corpo.ch), p0[2], p0[3], pagina};
                        bordaArrasto(e.getRawX());
                        previaOk = livre(mapa(alvo), previa);
                        invalidate();
                    } else if (modo == 2) {
                        // a borda puxada segue o dedo e encaixa na linha da grade mais perto
                        int esq = p0[0], dir = p0[0] + p0[2], cima = p0[1], baixo = p0[1] + p0[3];
                        if (lado == 1) esq = Math.min(dir - 1, Math.max(0, Math.round(p0[0] + dx / corpo.cw)));
                        if (lado == 2) dir = Math.max(esq + 1, Math.min(COLS, Math.round(p0[0] + p0[2] + dx / corpo.cw)));
                        if (lado == 4) cima = Math.min(baixo - 1, Math.max(0, Math.round(p0[1] + dy / corpo.ch)));
                        if (lado == 8) baixo = Math.max(cima + 1, Math.min(corpo.linhas, Math.round(p0[1] + p0[3] + dy / corpo.ch)));
                        int[] n = {esq, cima, dir - esq, baixo - cima, pagina}, atual = posDe(vAlvo);
                        if (!java.util.Arrays.equals(n, atual) && livre(mapa(alvo), n)) {
                            salvarPos(alvo, n); montarBlocos();
                            performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK);
                        }
                    }
                    return true;
                }
                case MotionEvent.ACTION_UP: case MotionEvent.ACTION_CANCEL:
                    removeCallbacks(pegar);
                    bordaArrasto(-1);
                    if (alvo == null) {  // tocou fora dos blocos: sai do modo de edição
                        if (Math.hypot(x - x0, y - y0) < 12 * d) sairEdicao();
                        return true;
                    }
                    if (modo == 1) {
                        if (previa != null && previaOk) salvarPos(alvo, previa);
                        else if (previa != null) android.widget.Toast.makeText(a, "esse lugar está ocupado", android.widget.Toast.LENGTH_SHORT).show();
                    }
                    alvo = null; vAlvo = null; modo = 0; previa = null;
                    montarBlocos();
                    return true;
            }
            return true;
        }
    }

    @Override protected void onAttachedToWindow() { super.onAttachedToWindow(); post(tique); }
    @Override protected void onDetachedFromWindow() { super.onDetachedFromWindow(); removeCallbacks(tique); }

    // ---------- calendário: ‹ › ou arrastar troca o mês, tocar num dia abre a agenda nesse dia ----------
    class Calendario extends View {
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        int desloc;
        java.util.Set<Integer> comEvento = new java.util.HashSet<>();
        int eventosDe = -1;  // mês (ano*12+mês) já carregado
        final GestureDetector g = new GestureDetector(a, new GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onDown(MotionEvent e) { return true; }
            @Override public void onLongPress(MotionEvent e) { entrarEdicao(); }
            @Override public boolean onSingleTapUp(MotionEvent e) { toque(e.getX(), e.getY()); return true; }
        });
        float dx0, dy0;
        Calendario() { super(Tela.this.getContext()); }
        /** arrastar pro lado uns 40 dp troca o mês, devagar ou rápido; a tela não troca junto */
        @Override public boolean onTouchEvent(MotionEvent e) {
            if (e.getActionMasked() == MotionEvent.ACTION_DOWN) { dx0 = e.getX(); dy0 = e.getY(); }
            float dx = e.getX() - dx0, dy = e.getY() - dy0;
            if (Math.abs(dx) > a.dp(12) && Math.abs(dx) > Math.abs(dy)) { gestoUsado = true; getParent().requestDisallowInterceptTouchEvent(true); }
            if (e.getActionMasked() == MotionEvent.ACTION_UP && Math.abs(dx) > a.dp(40) && Math.abs(dx) > Math.abs(dy)) {
                desloc += dx < 0 ? 1 : -1; invalidate();
                MotionEvent c = MotionEvent.obtain(e); c.setAction(MotionEvent.ACTION_CANCEL); g.onTouchEvent(c); c.recycle();  // não vira toque num dia
                return true;
            }
            return g.onTouchEvent(e);
        }
        /** altura certa pra 6 semanas; sem isso o View ocupa todo o espaço que sobra */
        @Override protected void onMeasure(int w, int h) {
            int alt = a.dp(220);
            setMeasuredDimension(MeasureSpec.getSize(w), MeasureSpec.getMode(h) == MeasureSpec.EXACTLY ? MeasureSpec.getSize(h) : alt);
        }

        Calendar mes() { Calendar c = Calendar.getInstance(); c.set(Calendar.DAY_OF_MONTH, 1); c.add(Calendar.MONTH, desloc); return c; }
        float d() { return getResources().getDisplayMetrics().density; }
        float lh() { return Math.min(18 * d(), (getHeight() - 56 * d()) / 6f); }

        void toque(float x, float y) {
            float d = d(), w = getWidth(), x0 = 14 * d;
            if (y < 34 * d) { desloc += x < w / 3 ? -1 : x > w * 2 / 3 ? 1 : -desloc; invalidate(); return; }
            Calendar c = mes();
            float cw = (w - 2 * x0) / 7, lh = lh(), y0 = 50 * d;
            int col = (int) ((x - x0) / cw), lin = (int) Math.floor((y - y0 + lh * 0.7f) / lh) - 1;
            int dia = lin * 7 + col - (c.get(Calendar.DAY_OF_WEEK) - 1) + 1;
            if (col < 0 || col > 6 || lin < 0 || dia < 1 || dia > c.getActualMaximum(Calendar.DAY_OF_MONTH)) return;
            a.diaCalendario(c.get(Calendar.YEAR), c.get(Calendar.MONTH), dia);
        }

        void recarregar() { eventosDe = -1; invalidate(); }

        /** dias do mês com evento na agenda (só com a permissão; sem ela, sem pontinhos) */
        void carregarEventos(Calendar c) {
            int chave = c.get(Calendar.YEAR) * 12 + c.get(Calendar.MONTH);
            if (chave == eventosDe) return;
            eventosDe = chave;
            comEvento.clear();
            if (a.checkSelfPermission(android.Manifest.permission.READ_CALENDAR) != android.content.pm.PackageManager.PERMISSION_GRANTED) return;
            Calendar ini = (Calendar) c.clone(); ini.set(Calendar.HOUR_OF_DAY, 0); ini.set(Calendar.MINUTE, 0);
            Calendar fim = (Calendar) ini.clone(); fim.add(Calendar.MONTH, 1);
            android.net.Uri.Builder u = android.provider.CalendarContract.Instances.CONTENT_URI.buildUpon();
            android.content.ContentUris.appendId(u, ini.getTimeInMillis());
            android.content.ContentUris.appendId(u, fim.getTimeInMillis());
            try (android.database.Cursor cur = a.getContentResolver().query(u.build(), new String[]{android.provider.CalendarContract.Instances.BEGIN}, null, null, null)) {
                Calendar x = Calendar.getInstance();
                while (cur != null && cur.moveToNext()) {
                    x.setTimeInMillis(cur.getLong(0));
                    if (x.get(Calendar.MONTH) == c.get(Calendar.MONTH)) comEvento.add(x.get(Calendar.DAY_OF_MONTH));
                }
            } catch (RuntimeException e) { /* agenda indisponível: sem pontinhos */ }
        }

        @Override protected void onDraw(Canvas cv) {
            float d = d(), w = getWidth(), x0 = 14 * d;
            Calendar hoje = Calendar.getInstance(), c = mes();
            p.setTextAlign(Paint.Align.CENTER);
            p.setTypeface(Typeface.create("sans-serif", Typeface.BOLD)); p.setTextSize(14 * d); p.setColor(Cores.TEXTO);
            cv.drawText(new java.text.SimpleDateFormat("MMMM yyyy", new Locale("pt", "BR")).format(c.getTime()), w / 2, 24 * d, p);
            p.setColor(Cores.DESTAQUE); p.setTextSize(18 * d);
            cv.drawText("‹", x0 + 6 * d, 25 * d, p); cv.drawText("›", w - x0 - 6 * d, 25 * d, p);
            float cw = (w - 2 * x0) / 7, y = 50 * d, lh = lh();
            String[] sem = {"D", "S", "T", "Q", "Q", "S", "S"};
            p.setTypeface(Typeface.DEFAULT); p.setTextSize(11 * d); p.setColor(Cores.SUB);
            for (int i = 0; i < 7; i++) cv.drawText(sem[i], x0 + cw * (i + 0.5f), y, p);
            int pri = c.get(Calendar.DAY_OF_WEEK) - 1, dias = c.getActualMaximum(Calendar.DAY_OF_MONTH);
            int dHoje = desloc == 0 ? hoje.get(Calendar.DAY_OF_MONTH) : -1;
            java.util.Map<String, String> fer = Feriados.doAno(c.get(Calendar.YEAR));
            carregarEventos(c);
            p.setTextSize(12 * d);
            for (int dia = 1; dia <= dias; dia++) {
                int pos = pri + dia - 1;
                float cx = x0 + cw * (pos % 7 + 0.5f), cy = y + lh * (pos / 7 + 1);
                if (dia == dHoje) {
                    p.setColor(Cores.DESTAQUE); cv.drawCircle(cx, cy - 4 * d, 10 * d, p);
                    p.setColor(Cores.FUNDO);
                } else p.setColor(fer.containsKey(c.get(Calendar.MONTH) + "-" + dia) ? Cores.AMARELO : pos % 7 == 0 ? Cores.PERIGO : Cores.TEXTO);
                cv.drawText(String.valueOf(dia), cx, cy, p);
                if (comEvento.contains(dia)) { p.setColor(dia == dHoje ? Cores.FUNDO : Cores.DESTAQUE); cv.drawCircle(cx, cy + 4 * d, 1.8f * d, p); }
            }
        }
    }
}
