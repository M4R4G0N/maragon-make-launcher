package dev.maragon.arch;

import android.app.ActivityManager;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ResolveInfo;
import android.graphics.*;
import android.graphics.drawable.AdaptiveIconDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.BatteryManager;
import android.os.Build;
import android.os.SystemClock;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextClock;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

/**
 * Arch Launcher: tela inicial no estilo "Arch Linux rice" (Hyprland + Waybar + fastfetch), paleta Catppuccin Mocha.
 * Modelo: referencias/launcher_estilos/arch.png. Tudo com dados reais do celular.
 */
public class Arch extends LinearLayout {
    /** temas: base, mantle, crust, surface0, surface1, overlay, texto, sub, destaque, rosa, verde, pêssego, lilás, amarelo, vermelho, ciano */
    static final String[] TEMAS_NOMES = {"catppuccin", "nord", "gruvbox", "dracula", "tokyo night"};
    static final int[][] TEMAS = {
            {0xFF1E1E2E, 0xFF181825, 0xFF11111B, 0xFF313244, 0xFF45475A, 0xFF6C7086, 0xFFCDD6F4, 0xFFA6ADC8, 0xFF89B4FA, 0xFFF5C2E7, 0xFFA6E3A1, 0xFFFAB387, 0xFFCBA6F7, 0xFFF9E2AF, 0xFFF38BA8, 0xFF94E2D5},
            {0xFF2E3440, 0xFF292E39, 0xFF242933, 0xFF3B4252, 0xFF434C5E, 0xFF4C566A, 0xFFECEFF4, 0xFFD8DEE9, 0xFF88C0D0, 0xFFB48EAD, 0xFFA3BE8C, 0xFFD08770, 0xFF81A1C1, 0xFFEBCB8B, 0xFFBF616A, 0xFF8FBCBB},
            {0xFF282828, 0xFF1D2021, 0xFF161819, 0xFF3C3836, 0xFF504945, 0xFF7C6F64, 0xFFEBDBB2, 0xFFA89984, 0xFF83A598, 0xFFD3869B, 0xFFB8BB26, 0xFFFE8019, 0xFFB16286, 0xFFFABD2F, 0xFFFB4934, 0xFF8EC07C},
            {0xFF282A36, 0xFF21222C, 0xFF191A21, 0xFF343746, 0xFF44475A, 0xFF6272A4, 0xFFF8F8F2, 0xFFBFC3D9, 0xFFBD93F9, 0xFFFF79C6, 0xFF50FA7B, 0xFFFFB86C, 0xFFBD93F9, 0xFFF1FA8C, 0xFFFF5555, 0xFF8BE9FD},
            {0xFF1A1B26, 0xFF16161E, 0xFF13131A, 0xFF292E42, 0xFF3B4261, 0xFF565F89, 0xFFC0CAF5, 0xFFA9B1D6, 0xFF7AA2F7, 0xFFBB9AF7, 0xFF9ECE6A, 0xFFFF9E64, 0xFF9D7CD8, 0xFFE0AF68, 0xFFF7768E, 0xFF7DCFFF}};

    // cores do tema atual (o Main aplica o tema e o destaque ao abrir)
    static int BASE, MANTLE, CRUST, SURF0, SURF1, OVERLAY, TEXTO, SUB, ROSA, VERDE, PESSEGO, LILAS, AMARELO, VERMELHO, CIANO;
    /** cor de destaque (nome antigo: era sempre o azul do Catppuccin) */
    static int AZUL;
    static int[] PALETA;

    static void aplicarTema(int[] t) {
        BASE = t[0]; MANTLE = t[1]; CRUST = t[2]; SURF0 = t[3]; SURF1 = t[4]; OVERLAY = t[5]; TEXTO = t[6]; SUB = t[7];
        AZUL = t[8]; ROSA = t[9]; VERDE = t[10]; PESSEGO = t[11]; LILAS = t[12]; AMARELO = t[13]; VERMELHO = t[14]; CIANO = t[15];
        PALETA = new int[]{t[8], ROSA, VERDE, PESSEGO, LILAS, AMARELO, CIANO, VERMELHO};
    }

    static int mistura(int a, int b, float f) {
        return Color.rgb(Math.round(Color.red(a) + (Color.red(b) - Color.red(a)) * f), Math.round(Color.green(a) + (Color.green(b) - Color.green(a)) * f),
                Math.round(Color.blue(a) + (Color.blue(b) - Color.blue(a)) * f));
    }
    static int alfa(int cor, int a) { return (cor & 0x00FFFFFF) | (a << 24); }

    final Main a;
    TextView info, musTitulo, musArtista, musTempo;
    View musBarra; ImageView musCapa;
    LinearLayout recentes, grade, dock, pilulas, corpo;
    View vFast, vMusica; Calendario vCal; Extras extras;
    FrameLayout rolagem;  // área dos blocos: do tamanho da tela, sem rolagem

    /** largura escolhida no editor: "½" lado a lado, "1" linha inteira */
    String largDe(String id) { return a.sp.getString("larg:" + id, meia(id) ? "½" : "1"); }
    static int unidades(String larg) { return larg.equals("⅓") ? 2 : larg.equals("½") ? 3 : 6; }

    /** altura escolhida no editor: A auto, P, M, G ou T (a tela toda) */
    int alturaDe(String id) {
        switch (a.sp.getString("alt:" + id, "A")) {
            case "P": return dp(110);
            case "M": return dp(200);
            case "G": return dp(340);
            case "T": { int h = rolagem.getHeight(); return h > 0 ? h - dp(16) : getResources().getDisplayMetrics().heightPixels * 6 / 10; }
        }
        if (id.startsWith("w:")) return a.alturaWidget(Integer.parseInt(id.substring(2)));
        return meia(id) ? dp(altura(id)) : ViewGroup.LayoutParams.WRAP_CONTENT;
    }

    /** blocos da tela, na ordem padrão; "w:<id>" = widget do Android */
    static final String BLOCOS_PADRAO = "fastfetch,musica,aneis,calendario,recentes,apps";
    static final String[][] BLOCOS = {{"fastfetch", "fastfetch (info do celular)"}, {"musica", "música"}, {"aneis", "anéis bateria/RAM"},
            {"calendario", "calendário"}, {"recentes", "apps recentes"}, {"apps", "grade de apps"},
            {"relogio", "relógio grande"}, {"htop", "htop (tempo de tela hoje)"}, {"rede", "rede ao vivo"}, {"cava", "cava (barras da música)"},
            {"todo", "todo.txt (tarefas)"}, {"fortune", "fortune | cowsay"},
            {"cronometro", "cronômetro"}, {"passos", "passos hoje"}};
    static boolean meia(String id) { return List.of("musica", "aneis", "calendario", "recentes", "rede", "cava", "cronometro", "passos").contains(id); }
    static int altura(String id) { return List.of("musica", "aneis", "rede", "cava", "cronometro", "passos").contains(id) ? 108 : 138; }

    View bloco(String id) {
        switch (id) {
            case "fastfetch": return vFast;
            case "musica": return vMusica;
            case "aneis": return aneis;
            case "calendario": return vCal;
            case "recentes": return recentes;
            case "apps": return grade;
            case "relogio": return extras.relogio;
            case "htop": return extras.htop;
            case "rede": return extras.rede;
            case "cava": return extras.cava;
            case "todo": return extras.notas;
            case "fortune": return extras.fortune;
            case "cronometro": return extras.crono;
            case "passos": return extras.passos;
        }
        if (id.startsWith("w:")) return a.widget(Integer.parseInt(id.substring(2)));
        return null;
    }

    /** blocos de meia largura ficam lado a lado, de dois em dois */
    void montarBlocos() {
        corpo.removeAllViews();
        LinearLayout linha = null; int livre = 0, hLinha = 0;
        for (String id : a.blocos()) {
            View v = bloco(id);
            if (v == null) continue;
            if (v.getParent() != null) ((ViewGroup) v.getParent()).removeView(v);
            v.setOnLongClickListener(x -> { a.editarTela(); return true; });
            int u = unidades(largDe(id));
            if (u < 6) {
                if (linha == null || u > livre) {
                    linha = new LinearLayout(getContext());
                    linha.setWeightSum(6);
                    corpo.addView(linha, lp(-1, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 8));
                    livre = 6; hLinha = 0;
                }
                hLinha = Math.max(hLinha, alturaMeia(id));
                LayoutParams l = new LayoutParams(0, hLinha, u);
                if (livre < 6) l.leftMargin = dp(8);
                linha.addView(v, l);
                for (int i = 0; i < linha.getChildCount(); i++) linha.getChildAt(i).getLayoutParams().height = hLinha;  // mesma altura na linha
                livre -= u;
            } else {
                linha = null;
                corpo.addView(v, lp(-1, alturaDe(id), 0, 8));
            }
        }
    }

    /** os blocos cabem na tela sem rolar? (o editor não deixa passar disso) */
    boolean cabe() { return rolagem.getHeight() == 0 || alturaBlocos() <= rolagem.getHeight() + dp(1); }

    /** altura que os blocos ocupam (0 antes da tela ser desenhada) */
    int alturaBlocos() {
        int w = rolagem.getWidth();
        if (w == 0) return 0;
        corpo.measure(MeasureSpec.makeMeasureSpec(w, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
        return corpo.getMeasuredHeight();
    }

    int alturaMeia(String id) { int h = alturaDe(id); return h > 0 ? h : dp(138); }

    /** microfone desenhado na cor do tema (o emoji 🎤 ficava colorido e fora do estilo) */
    static class Mic extends Drawable {
        final int cor; Mic(int cor) { this.cor = cor; }
        @Override public void draw(Canvas c) {
            Rect b = getBounds();
            float s = Math.min(b.width(), b.height()) * 0.5f, cx = b.exactCenterX(), cy = b.exactCenterY();
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); p.setColor(cor);
            c.drawRoundRect(cx - s * 0.22f, cy - s * 0.62f, cx + s * 0.22f, cy + s * 0.12f, s * 0.22f, s * 0.22f, p);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(s * 0.1f); p.setStrokeCap(Paint.Cap.ROUND);
            c.drawArc(cx - s * 0.4f, cy - s * 0.45f, cx + s * 0.4f, cy + s * 0.32f, 0, 180, false, p);
            c.drawLine(cx, cy + s * 0.32f, cx, cy + s * 0.55f, p);
            c.drawLine(cx - s * 0.22f, cy + s * 0.55f, cx + s * 0.22f, cy + s * 0.55f, p);
        }
        @Override public void setAlpha(int a) {}
        @Override public void setColorFilter(ColorFilter f) {}
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }
    Aneis aneis;
    final Runnable tique = new Runnable() { public void run() { if (isShown()) atualizarVivo(); postDelayed(this, 1000); } };

    int dp(float v) { return a.dp(v); }

    static GradientDrawable cartao(int fundo, int borda, float raio, float larguraBorda, Context c) {
        float d = c.getResources().getDisplayMetrics().density;
        GradientDrawable g = new GradientDrawable();
        g.setColor(fundo); g.setCornerRadius(raio * d);
        if (borda != 0) g.setStroke(Math.max(1, Math.round(larguraBorda * d)), borda);
        return g;
    }
    GradientDrawable cartao() { return cartao(0xE6181825, SURF0, 14, 1, getContext()); }

    TextView txt(CharSequence s, float sp, int cor, boolean negrito) {
        TextView t = new TextView(getContext());
        t.setText(s); t.setTextSize(sp); t.setTextColor(cor);
        t.setTypeface(Typeface.create(Typeface.MONOSPACE, negrito ? Typeface.BOLD : Typeface.NORMAL));
        t.setIncludeFontPadding(false);
        return t;
    }

    LinearLayout.LayoutParams lp(int w, int h, float peso, int topo) {
        LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(w, h, peso); l.topMargin = dp(topo); return l;
    }

    Arch(Main a) {
        super(a);
        this.a = a;
        setOrientation(VERTICAL);
        setFitsSystemWindows(true);
        setPadding(dp(12), dp(6), dp(12), dp(10));

        addView(waybar(), lp(-1, dp(38), 0, 0));

        // os blocos são criados sempre (o Main atualiza todos) e só entram na tela os escolhidos no editor
        vFast = fastfetch();
        vMusica = musica();
        aneis = new Aneis(); aneis.setBackground(cartao());
        vCal = new Calendario(); vCal.setBackground(cartao());
        recentes = new LinearLayout(a); recentes.setOrientation(VERTICAL);
        recentes.setBackground(cartao()); recentes.setPadding(dp(10), dp(9), dp(10), dp(6));
        grade = new LinearLayout(a); grade.setOrientation(VERTICAL);
        grade.setBackground(cartao()); grade.setPadding(dp(6), dp(8), dp(6), dp(6));
        extras = new Extras(this, a);

        rolagem = new FrameLayout(a);
        rolagem.setOnLongClickListener(v -> { a.editarTela(); return true; });
        corpo = new LinearLayout(a); corpo.setOrientation(VERTICAL);
        corpo.setPadding(0, 0, 0, dp(8));
        rolagem.addView(corpo, new FrameLayout.LayoutParams(-1, -1));  // vazio, continua aceitando o segurar
        addView(rolagem, lp(-1, 0, 1, 0));
        montarBlocos();

        addView(busca(), lp(-1, dp(42), 0, 2));

        dock = new LinearLayout(a);
        dock.setGravity(Gravity.CENTER);
        dock.setBackground(cartao(0xEE181825, SURF0, 18, 1, a));
        dock.setPadding(dp(8), dp(6), dp(8), dp(6));
        LinearLayout.LayoutParams ld = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(54));
        ld.topMargin = dp(10);
        ld.gravity = Gravity.CENTER_HORIZONTAL;
        addView(dock, ld);

        setOnLongClickListener(v -> { a.editarTela(); return true; });  // segurar no vazio = editar a tela
        corpo.setOnLongClickListener(v -> { a.editarTela(); return true; });
    }

    // ---------- 1. Waybar ----------
    View waybar() {
        LinearLayout b = new LinearLayout(getContext());
        b.setGravity(Gravity.CENTER_VERTICAL);
        b.setBackground(cartao(0xEE181825, SURF0, 12, 1, getContext()));
        b.setPadding(dp(6), 0, dp(10), 0);
        pilulas = new LinearLayout(getContext());
        String[] dica = {"início", "apps", "assistente", "trocar launcher", "editar tela"};
        for (int i = 1; i <= 5; i++) {
            TextView p = txt(new String[]{"⌂", "⠿", "", "⇄", "⚙"}[i - 1], 12, i == 1 ? CRUST : SUB, true);
            if (i == 3) p.setForeground(new Mic(SUB));
            p.setGravity(Gravity.CENTER);
            p.setBackground(cartao(i == 1 ? AZUL : SURF0, 0, 7, 0, getContext()));
            p.setContentDescription(dica[i - 1]);
            final int k = i;
            p.setOnClickListener(v -> workspace(k));
            LayoutParams l = new LayoutParams(dp(26), dp(24)); l.rightMargin = dp(4);
            pilulas.addView(p, l);
        }
        b.addView(pilulas);
        View sep = new View(getContext()); sep.setBackgroundColor(SURF1);
        LayoutParams ls = new LayoutParams(dp(1), dp(18)); ls.leftMargin = dp(6);
        b.addView(sep, ls);
        TextClock hora = new TextClock(getContext());
        hora.setFormat24Hour("yyyy-MM-dd HH:mm:ss"); hora.setFormat12Hour("yyyy-MM-dd HH:mm:ss");
        hora.setTextSize(12); hora.setTextColor(TEXTO); hora.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
        hora.setGravity(Gravity.CENTER);
        hora.setOnClickListener(v -> a.abrirSeguro(new Intent(android.provider.AlarmClock.ACTION_SHOW_ALARMS)));
        b.addView(hora, new LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        return b;
    }

    /** ⌂ início · ⠿ apps · microfone · ⇄ trocar de launcher · ⚙ editar tela */
    void workspace(int k) {
        for (int i = 0; i < pilulas.getChildCount(); i++) {
            TextView p = (TextView) pilulas.getChildAt(i);
            p.setTextColor(i + 1 == k ? CRUST : SUB);
            p.setBackground(cartao(i + 1 == k ? AZUL : SURF0, 0, 7, 0, getContext()));
        }
        switch (k) {
            case 2: a.abrirGaveta(false); break;
            case 3: a.ouvir(); break;
            case 4: a.abrirSeguro(new Intent(android.provider.Settings.ACTION_HOME_SETTINGS)); break;
            case 5: a.editarTela(); break;
        }
        if (k != 1) postDelayed(() -> workspace(1), 1500);  // volta a pílula pro 1 (a tela inicial continua sendo a 1)
    }

    int bateria() {
        Intent b = getContext().registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        return b == null ? 0 : b.getIntExtra(BatteryManager.EXTRA_LEVEL, 0) * 100 / Math.max(1, b.getIntExtra(BatteryManager.EXTRA_SCALE, 100));
    }
    boolean carregando() {
        Intent b = getContext().registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        return b != null && b.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0;
    }

    // ---------- 2. fastfetch ----------
    static final String LOGO =
            "        .\n" +
            "       .#.\n" +
            "      .###.\n" +
            "     :#####:\n" +
            "    .#######.\n" +
            "   .#########.\n" +
            "  .####\\ /####.\n" +
            " .###/     \\###.\n" +
            ".##'         '##.";

    View fastfetch() {
        LinearLayout f = new LinearLayout(getContext());
        f.setOrientation(VERTICAL);
        f.setBackground(cartao(0xE61E1E2E, AZUL, 14, 1.5f, getContext()));
        f.setPadding(dp(12), dp(10), dp(12), dp(10));
        LinearLayout topo = new LinearLayout(getContext());
        topo.setGravity(Gravity.CENTER_VERTICAL);
        TextView logo = txt(LOGO, 9f, AZUL, true);
        logo.setLineSpacing(0, 1.05f);
        topo.addView(logo);
        View sep = new View(getContext()); sep.setBackgroundColor(SURF0);
        LayoutParams ls = new LayoutParams(dp(1), ViewGroup.LayoutParams.MATCH_PARENT); ls.setMargins(dp(10), dp(2), dp(10), dp(2));
        topo.addView(sep, ls);
        info = txt("", 10f, TEXTO, false);
        info.setLineSpacing(0, 1.12f);
        topo.addView(info, new LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        f.addView(topo);
        LinearLayout cores = new LinearLayout(getContext());
        cores.setGravity(Gravity.END);
        for (int c : PALETA) {
            View q = new View(getContext());
            q.setBackground(cartao(c, c == AZUL ? TEXTO : 0, 3, 1.5f, getContext()));  // borda = cor atual
            q.setContentDescription("cor de destaque");
            q.setOnClickListener(v -> a.trocarDestaque(c));
            LayoutParams lq = new LayoutParams(dp(20), dp(20)); lq.leftMargin = dp(7);
            cores.addView(q, lq);
        }
        LinearLayout.LayoutParams lc = new LinearLayout.LayoutParams(-1, ViewGroup.LayoutParams.WRAP_CONTENT); lc.topMargin = dp(8);
        f.addView(cores, lc);
        f.setOnClickListener(v -> a.abrirGaveta(true));
        return f;
    }

    void atualizarInfo() {
        SpannableStringBuilder s = new SpannableStringBuilder();
        String usuario = "arch@" + a.host();
        add(s, usuario + "\n", AZUL);
        add(s, "-".repeat(usuario.length()) + "\n", SURF1);
        long seg = SystemClock.elapsedRealtime() / 1000;
        long dias = seg / 86400, horas = seg % 86400 / 3600, min = seg % 3600 / 60;
        String up = dias > 0 ? dias + (dias == 1 ? " dia, " : " dias, ") + horas + "h" : horas + "h " + min + "min";
        ActivityManager.MemoryInfo m = new ActivityManager.MemoryInfo();
        ((ActivityManager) getContext().getSystemService(Context.ACTIVITY_SERVICE)).getMemoryInfo(m);
        android.os.StatFs fs = new android.os.StatFs(android.os.Environment.getDataDirectory().getPath());
        float gb = 1024f * 1024 * 1024;
        String kernel = System.getProperty("os.version", "?"); int corte = kernel.indexOf('-'); if (corte > 0) kernel = kernel.substring(0, corte);
        android.util.DisplayMetrics dm = getResources().getDisplayMetrics();
        String[][] l = {
            {"OS", "Android " + Build.VERSION.RELEASE + " " + System.getProperty("os.arch", "")},
            {"Kernel", kernel},
            {"Uptime", up},
            {"Pacotes", a.todos.size() + " (apps)"},
            {"WM", "arch-launcher"},
            {"Bateria", bateria() + "%" + (carregando() ? " ⚡" : "")},
            {"RAM", String.format(Locale.US, "%.1fGiB / %.1fGiB", (m.totalMem - m.availMem) / gb, m.totalMem / gb)},
            {"Disco", String.format(Locale.US, "%.0fGiB / %.0fGiB", (fs.getTotalBytes() - fs.getAvailableBytes()) / gb, fs.getTotalBytes() / gb)}};
        for (int i = 0; i < l.length; i++) {
            add(s, l[i][0] + ": ", PALETA[i % PALETA.length]);
            add(s, l[i][1] + (i < l.length - 1 ? "\n" : ""), TEXTO);
        }
        info.setText(s);
    }

    static void add(SpannableStringBuilder s, String t, int cor) {
        int i = s.length(); s.append(t); s.setSpan(new ForegroundColorSpan(cor), i, s.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
    }

    // ---------- 3. música + anéis ----------
    View musica() {
        LinearLayout m = new LinearLayout(getContext());
        m.setOrientation(VERTICAL);
        m.setBackground(cartao());
        m.setPadding(dp(10), dp(10), dp(10), dp(8));
        LinearLayout topo = new LinearLayout(getContext());
        musCapa = new ImageView(getContext());
        musCapa.setScaleType(ImageView.ScaleType.CENTER_CROP);
        musCapa.setClipToOutline(true);
        musCapa.setBackground(cartao(SURF0, 0, 8, 0, getContext()));
        topo.addView(musCapa, new LayoutParams(dp(46), dp(46)));
        LinearLayout tx = new LinearLayout(getContext()); tx.setOrientation(VERTICAL); tx.setPadding(dp(8), 0, 0, 0);
        musTitulo = txt("nada tocando", 11.5f, TEXTO, true); musTitulo.setSingleLine(true); musTitulo.setEllipsize(android.text.TextUtils.TruncateAt.END);
        musArtista = txt("toque ▶ pra começar", 9.5f, SUB, false); musArtista.setSingleLine(true); musArtista.setEllipsize(android.text.TextUtils.TruncateAt.END);
        musTempo = txt("", 9, OVERLAY, false);
        tx.addView(musTitulo); tx.addView(musArtista, lp(-1, -2, 0, 3)); tx.addView(musTempo, lp(-1, -2, 0, 3));
        topo.addView(tx, new LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        m.addView(topo);
        FrameLayout trilho = new FrameLayout(getContext());
        trilho.setBackground(cartao(SURF0, 0, 2, 0, getContext()));
        musBarra = new View(getContext()); musBarra.setBackground(cartao(AZUL, 0, 2, 0, getContext()));
        trilho.addView(musBarra, new FrameLayout.LayoutParams(0, -1));
        m.addView(trilho, lp(-1, dp(3), 0, 7));
        LinearLayout bt = new LinearLayout(getContext());
        bt.setGravity(Gravity.CENTER);
        bt.addView(botao("⏮", SUB, 0, android.view.KeyEvent.KEYCODE_MEDIA_PREVIOUS), new LayoutParams(0, dp(26), 1f));
        bt.addView(botao("⏯", CRUST, AZUL, android.view.KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE), new LayoutParams(dp(30), dp(24)));
        bt.addView(botao("⏭", SUB, 0, android.view.KeyEvent.KEYCODE_MEDIA_NEXT), new LayoutParams(0, dp(26), 1f));
        m.addView(bt, lp(-1, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 6));
        m.setOnClickListener(v -> { if (!a.temOuvinte()) a.abrirSeguro(new Intent(android.provider.Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)); });
        return m;
    }

    TextView botao(String s, int cor, int fundo, int tecla) {
        TextView t = txt(s, 12, cor, true);
        t.setGravity(Gravity.CENTER);
        if (fundo != 0) t.setBackground(cartao(fundo, 0, 7, 0, getContext()));
        t.setOnClickListener(v -> a.tecla(tecla));
        return t;
    }

    void atualizarMusica() {
        android.media.AudioManager am = (android.media.AudioManager) getContext().getSystemService(Context.AUDIO_SERVICE);
        boolean tocando = am.isMusicActive();
        android.media.session.MediaController ctrl = null;
        if (a.temOuvinte()) try {
            for (android.media.session.MediaController mc : ((android.media.session.MediaSessionManager) getContext().getSystemService(Context.MEDIA_SESSION_SERVICE))
                    .getActiveSessions(new android.content.ComponentName(getContext(), Ouvinte.class)))
                if (ctrl == null || (mc.getPlaybackState() != null && mc.getPlaybackState().getState() == android.media.session.PlaybackState.STATE_PLAYING)) ctrl = mc;
        } catch (SecurityException semPermissao) { ctrl = null; }
        android.media.MediaMetadata md = ctrl == null ? null : ctrl.getMetadata();
        if (md != null) {
            String t = md.getString(android.media.MediaMetadata.METADATA_KEY_TITLE), ar = md.getString(android.media.MediaMetadata.METADATA_KEY_ARTIST);
            musTitulo.setText(t == null ? "tocando" : t);
            musArtista.setText(ar == null ? "" : ar);
            Bitmap capa = md.getBitmap(android.media.MediaMetadata.METADATA_KEY_ALBUM_ART);
            if (capa == null) capa = md.getBitmap(android.media.MediaMetadata.METADATA_KEY_ART);
            musCapa.setImageBitmap(capa);
            long dur = md.getLong(android.media.MediaMetadata.METADATA_KEY_DURATION);
            android.media.session.PlaybackState st = ctrl.getPlaybackState();
            long pos = st == null ? 0 : st.getPosition() + (st.getState() == android.media.session.PlaybackState.STATE_PLAYING
                    ? (long) ((SystemClock.elapsedRealtime() - st.getLastPositionUpdateTime()) * st.getPlaybackSpeed()) : 0);
            musTempo.setText(dur > 0 ? mmss(pos) + " / " + mmss(dur) : "");
            progresso(dur > 0 ? Math.min(1f, pos / (float) dur) : 0);
        } else {
            musTitulo.setText(tocando ? "tocando música" : "nada tocando");
            musArtista.setText(tocando ? "toque aqui pra ver o nome" : "toque ▶ pra começar");
            musTempo.setText(""); musCapa.setImageBitmap(null);
            progresso(0);
        }
    }

    void progresso(float f) {
        View trilho = (View) musBarra.getParent();
        ViewGroup.LayoutParams l = musBarra.getLayoutParams();
        int w = (int) (trilho.getWidth() * f);
        if (l.width != w) { l.width = w; musBarra.setLayoutParams(l); }
    }

    static String mmss(long ms) { long s = ms / 1000; return s / 60 + ":" + String.format(Locale.US, "%02d", s % 60); }

    /** bateria e RAM em anéis (CPU de outros apps o Android não deixa ler desde a versão 8) */
    class Aneis extends View {
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        float bat = -1, ram = -1;
        Aneis() { super(Arch.this.getContext()); }
        @Override protected void onDraw(Canvas c) {
            ActivityManager.MemoryInfo m = new ActivityManager.MemoryInfo();
            ((ActivityManager) getContext().getSystemService(Context.ACTIVITY_SERVICE)).getMemoryInfo(m);
            float alvoBat = bateria() / 100f, alvoRam = 1 - m.availMem / (float) m.totalMem;
            bat = bat < 0 ? alvoBat : bat + (alvoBat - bat) * 0.25f;  // anima até o valor novo
            ram = ram < 0 ? alvoRam : ram + (alvoRam - ram) * 0.25f;
            float w = getWidth(), h = getHeight();
            anel(c, w * 0.27f, h / 2, Math.min(w * 0.21f, h * 0.36f), bat, AZUL, "BAT");
            anel(c, w * 0.73f, h / 2, Math.min(w * 0.21f, h * 0.36f), ram, VERDE, "RAM");
            if (Math.abs(bat - alvoBat) > 0.002f || Math.abs(ram - alvoRam) > 0.002f) postInvalidateOnAnimation();
        }
        void anel(Canvas c, float cx, float cy, float r, float v, int cor, String nome) {
            float d = getResources().getDisplayMetrics().density;
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(5 * d); p.setStrokeCap(Paint.Cap.ROUND);
            p.setColor(SURF0); c.drawCircle(cx, cy, r, p);
            p.setColor(cor); c.drawArc(cx - r, cy - r, cx + r, cy + r, -90, 360 * v, false, p);
            p.setStyle(Paint.Style.FILL); p.setTextAlign(Paint.Align.CENTER); p.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
            p.setColor(SUB); p.setTextSize(9 * d); c.drawText(nome, cx, cy - 2 * d, p);
            p.setColor(TEXTO); p.setTextSize(11 * d); c.drawText(Math.round(v * 100) + "%", cx, cy + 11 * d, p);
        }
    }

    // ---------- 4. calendário + recentes ----------
    class Calendario extends View {
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        int desloc;  // meses a partir do atual (setas ‹ ›)
        final java.util.Set<Integer> comEvento = new java.util.HashSet<>();
        String carregado = "";

        /** dias do mês com evento na agenda (só com a permissão READ_CALENDAR) */
        void carregarEventos(Calendar cal) {
            String chave = cal.get(Calendar.YEAR) + "-" + cal.get(Calendar.MONTH);
            if (chave.equals(carregado)) return;
            carregado = chave;
            comEvento.clear();
            if (getContext().checkSelfPermission(android.Manifest.permission.READ_CALENDAR) != android.content.pm.PackageManager.PERMISSION_GRANTED) return;
            Calendar fim = (Calendar) cal.clone(); fim.add(Calendar.MONTH, 1);
            android.net.Uri.Builder u = android.provider.CalendarContract.Instances.CONTENT_URI.buildUpon();
            android.content.ContentUris.appendId(u, cal.getTimeInMillis()); android.content.ContentUris.appendId(u, fim.getTimeInMillis());
            try (android.database.Cursor c = getContext().getContentResolver().query(u.build(), new String[]{"startDay", "endDay"}, null, null, null)) {
                Calendar k = Calendar.getInstance();
                while (c != null && c.moveToNext())
                    for (int jd = c.getInt(0); jd <= c.getInt(1); jd++) {  // dia juliano → data
                        k.setTimeInMillis((jd - 2440588L) * 86_400_000L + 43_200_000L);
                        if (k.get(Calendar.MONTH) == cal.get(Calendar.MONTH) && k.get(Calendar.YEAR) == cal.get(Calendar.YEAR)) comEvento.add(k.get(Calendar.DAY_OF_MONTH));
                    }
            } catch (RuntimeException semAgenda) { /* celular sem provedor de agenda */ }
        }
        void recarregar() { carregado = ""; invalidate(); }
        final android.view.GestureDetector g = new android.view.GestureDetector(getContext(), new android.view.GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onDown(android.view.MotionEvent e) { return true; }
            @Override public void onLongPress(android.view.MotionEvent e) { performLongClick(); }
            @Override public boolean onSingleTapUp(android.view.MotionEvent e) { toque(e.getX(), e.getY()); return true; }
            @Override public boolean onFling(android.view.MotionEvent e1, android.view.MotionEvent e2, float vx, float vy) {
                if (Math.abs(vx) < Math.abs(vy) * 1.5f || Math.abs(vx) < 400) return false;
                desloc += vx < 0 ? 1 : -1;  // arrastar pra esquerda = próximo mês
                invalidate();
                return true;
            }
        });
        Calendario() { super(Arch.this.getContext()); }
        @Override public boolean onTouchEvent(android.view.MotionEvent e) { return g.onTouchEvent(e); }

        /** altura de cada semana: até 13,5 dp, menos se o bloco for baixo (6 semanas precisam caber) */
        float lh() { float d = getResources().getDisplayMetrics().density; return Math.min(13.5f * d, (getHeight() - 55 * d) / 6f); }

        Calendar mesAtual() { Calendar c = Calendar.getInstance(); c.set(Calendar.DAY_OF_MONTH, 1); c.add(Calendar.MONTH, desloc); return c; }

        /** topo: ‹ volta um mês, › avança, meio volta pro mês atual; dia: abre o menu do dia */
        void toque(float x, float y) {
            float d = getResources().getDisplayMetrics().density, w = getWidth(), x0 = 10 * d;
            if (y < 44 * d) {
                desloc += x < w / 3 ? -1 : x > w * 2 / 3 ? 1 : -desloc;
                invalidate(); return;
            }
            Calendar cal = mesAtual();
            float cw = (w - 2 * x0) / 7, lh = lh(), y0 = 51 * d;
            int col = (int) ((x - x0) / cw), lin = (int) Math.floor((y - y0 + lh * 0.7f) / lh) - 1;
            int dia = lin * 7 + col - (cal.get(Calendar.DAY_OF_WEEK) - 1) + 1;
            if (col < 0 || col > 6 || lin < 0 || dia < 1 || dia > cal.getActualMaximum(Calendar.DAY_OF_MONTH)) return;
            a.diaCalendario(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), dia);
        }

        @Override protected void onDraw(Canvas c) {
            float d = getResources().getDisplayMetrics().density, w = getWidth(), x0 = 10 * d;
            p.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)); p.setTextAlign(Paint.Align.LEFT);
            p.setTextSize(10.5f * d); p.setColor(AZUL); c.drawText("› calendário", x0, 18 * d, p);
            tracejado(c, x0, 25 * d, w - x0, p, d);
            Calendar hoje = Calendar.getInstance(), cal = mesAtual();
            carregarEventos(cal);
            java.util.Map<String, String> fer = Feriados.doAno(cal.get(Calendar.YEAR));
            String mes = new java.text.SimpleDateFormat("MMMM yyyy", new Locale("pt", "BR")).format(cal.getTime());
            p.setTextAlign(Paint.Align.CENTER); p.setColor(TEXTO); p.setTextSize(10 * d);
            c.drawText(mes, w / 2, 38 * d, p);
            p.setColor(AZUL); p.setTextSize(13 * d);
            c.drawText("‹", x0 + 6 * d, 39 * d, p); c.drawText("›", w - x0 - 6 * d, 39 * d, p);
            p.setTextSize(10 * d);
            float cw = (w - 2 * x0) / 7, y = 51 * d, lh = lh();
            String[] sem = {"do", "se", "te", "qu", "qu", "se", "sá"};
            p.setTypeface(Typeface.MONOSPACE); p.setTextSize(8.5f * d); p.setColor(OVERLAY);
            for (int i = 0; i < 7; i++) c.drawText(sem[i], x0 + cw * (i + 0.5f), y, p);
            int pri = cal.get(Calendar.DAY_OF_WEEK) - 1, dias = cal.getActualMaximum(Calendar.DAY_OF_MONTH), dHoje = desloc == 0 ? hoje.get(Calendar.DAY_OF_MONTH) : -1;
            p.setTextSize(9.5f * d);
            for (int dia = 1; dia <= dias; dia++) {
                int pos = pri + dia - 1;
                float cx = x0 + cw * (pos % 7 + 0.5f), cy = y + lh * (pos / 7 + 1);
                if (dia == dHoje) {
                    p.setColor(AZUL); c.drawRoundRect(cx - 9 * d, cy - 9 * d, cx + 9 * d, cy + 3.5f * d, 4 * d, 4 * d, p);
                    p.setColor(CRUST); p.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
                } else if (fer.containsKey(cal.get(Calendar.MONTH) + "-" + dia)) {
                    p.setColor(PESSEGO); p.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));  // feriado
                } else { p.setColor(pos % 7 == 0 ? VERMELHO : TEXTO); p.setTypeface(Typeface.MONOSPACE); }
                c.drawText(String.valueOf(dia), cx, cy, p);
                if (comEvento.contains(dia)) { p.setColor(dia == dHoje ? CRUST : AMARELO); c.drawCircle(cx, cy + 2.2f * d, 1.4f * d, p); }
            }
        }
    }

    static void tracejado(Canvas c, float x0, float y, float x1, Paint p, float d) {
        int cor = p.getColor(); p.setColor(SURF1); p.setStrokeWidth(1 * d);
        for (float x = x0; x < x1; x += 6 * d) c.drawLine(x, y, Math.min(x1, x + 3 * d), y, p);
        p.setColor(cor);
    }

    void montarRecentes(List<ResolveInfo> apps) {
        recentes.removeAllViews();
        TextView t = txt("› apps recentes", 10.5f, AZUL, true);
        recentes.addView(t);
        View tr = new View(getContext()) {
            final Paint p = new Paint();
            @Override protected void onDraw(Canvas c) { tracejado(c, 0, getHeight() / 2f, getWidth(), p, getResources().getDisplayMetrics().density); }
        };
        recentes.addView(tr, lp(-1, dp(8), 0, 3));
        for (int i = 0; i < Math.min(4, apps.size()); i++) {
            ResolveInfo r = apps.get(i);
            LinearLayout l = new LinearLayout(getContext()); l.setGravity(Gravity.CENTER_VERTICAL);
            ImageView ic = new ImageView(getContext()); ic.setImageBitmap(icone(r, PALETA[i % PALETA.length], 40));
            l.addView(ic, new LayoutParams(dp(18), dp(18)));
            TextView n = txt(curto(a.nome(r), 14), 10.5f, TEXTO, false); n.setPadding(dp(8), 0, 0, 0);
            l.addView(n);
            l.setOnClickListener(v -> a.abrir(r));
            recentes.addView(l, lp(-1, dp(23), 0, 1));
        }
        if (apps.isEmpty()) recentes.addView(txt("libere o acesso ao uso\nde apps pra ver aqui", 9.5f, OVERLAY, false));
    }

    // ---------- 5. grade 4x2 e dock ----------
    void montarGrade(List<ResolveInfo> apps) {
        grade.removeAllViews();
        for (int lin = 0; lin < 2; lin++) {
            LinearLayout l = new LinearLayout(getContext());
            for (int col = 0; col < 4; col++) {
                int i = lin * 4 + col;
                if (i >= apps.size()) { l.addView(new View(getContext()), new LayoutParams(0, 1, 1f)); continue; }
                ResolveInfo r = apps.get(i);
                LinearLayout item = new LinearLayout(getContext());
                item.setOrientation(VERTICAL); item.setGravity(Gravity.CENTER_HORIZONTAL);
                ImageView ic = new ImageView(getContext());
                ic.setImageBitmap(icone(r, PALETA[i % PALETA.length], 64));
                ic.setPadding(dp(8), dp(8), dp(8), dp(8));
                ic.setBackground(cartao(SURF0, 0, 10, 0, getContext()));
                item.addView(ic, new LayoutParams(dp(38), dp(38)));
                TextView n = txt(curto(a.nome(r), 8), 9, SUB, false); n.setGravity(Gravity.CENTER);
                item.addView(n, lp(-1, -2, 0, 4));
                item.setOnClickListener(v -> { v.animate().scaleX(0.9f).scaleY(0.9f).setDuration(70).withEndAction(() -> v.animate().scaleX(1).scaleY(1).setDuration(110).start()).start(); a.abrir(r); });
                item.setOnLongClickListener(v -> { a.menuApp(v, r); return true; });
                LayoutParams li = new LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f); li.topMargin = dp(lin == 0 ? 0 : 6);
                l.addView(item, li);
            }
            grade.addView(l);
        }
    }

    void montarDock(List<ResolveInfo> apps) {
        dock.removeAllViews();
        int[] cores = {AZUL, ROSA, VERDE, PESSEGO, LILAS};
        for (int i = 0; i < Math.min(5, apps.size()); i++) {
            ResolveInfo r = apps.get(i);
            ImageView ic = new ImageView(getContext());
            ic.setImageBitmap(icone(r, cores[i], 64));
            ic.setPadding(dp(10), dp(10), dp(10), dp(10));
            ic.setOnClickListener(v -> a.abrir(r));
            ic.setOnLongClickListener(v -> { a.menuApp(v, r); return true; });
            dock.addView(ic, new LayoutParams(dp(46), dp(46)));
        }
        View sep = new View(getContext()); sep.setBackgroundColor(SURF1);
        LayoutParams ls = new LayoutParams(dp(1), dp(24)); ls.setMargins(dp(4), 0, dp(4), 0);
        dock.addView(sep, ls);
        TextView todos = txt("⠿", 22, TEXTO, true);
        todos.setGravity(Gravity.CENTER);
        todos.setOnClickListener(v -> a.abrirGaveta(false));
        dock.addView(todos, new LayoutParams(dp(46), dp(46)));
    }

    /**
     * ícone do app em tom da paleta mantendo o desenho: claro vira a cor, escuro fica escuro (duotom).
     * Em ícone adaptável usa só a camada da frente (o fundo branco/colorido viraria um bloco).
     */
    Bitmap icone(ResolveInfo r, int cor, int px) {
        Drawable d = r.loadIcon(a.getPackageManager());
        Bitmap b = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        Drawable desenho = d;
        int extra = 0;
        if (d instanceof AdaptiveIconDrawable && ((AdaptiveIconDrawable) d).getForeground() != null) {
            desenho = ((AdaptiveIconDrawable) d).getForeground();
            extra = Math.round(px * 0.25f);  // a frente tem 108dp, a área visível 72dp
        }
        float cr = Color.red(cor) / 255f, cg = Color.green(cor) / 255f, cb = Color.blue(cor) / 255f, k = 1.15f;
        ColorMatrix m = new ColorMatrix(new float[]{
                cr * .299f * k, cr * .587f * k, cr * .114f * k, 0, 18 * cr,
                cg * .299f * k, cg * .587f * k, cg * .114f * k, 0, 18 * cg,
                cb * .299f * k, cb * .587f * k, cb * .114f * k, 0, 18 * cb,
                0, 0, 0, 1, 0});
        desenho.setBounds(-extra, -extra, px + extra, px + extra);
        desenho.setColorFilter(new ColorMatrixColorFilter(m));
        desenho.draw(c);
        desenho.setColorFilter(null);
        return b;
    }

    static String curto(String s, int max) {
        s = s.toLowerCase(new Locale("pt", "BR"));
        return s.length() <= max ? s : s.substring(0, max - 1) + "…";
    }

    // ---------- 6. busca ----------
    View busca() {
        LinearLayout b = new LinearLayout(getContext());
        b.setGravity(Gravity.CENTER_VERTICAL);
        b.setBackground(cartao(0xEE181825, AZUL, 12, 1.2f, getContext()));
        b.setPadding(dp(12), 0, dp(6), 0);
        TextView t = txt("", 13, SUB, false);
        SpannableStringBuilder s = new SpannableStringBuilder();
        add(s, "❯ ", VERDE); add(s, "buscar app", SUB); add(s, "_", AZUL);
        t.setText(s);
        b.addView(t, new LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        b.setOnClickListener(v -> a.abrirGaveta(true));
        View sep = new View(getContext()); sep.setBackgroundColor(SURF1);
        b.addView(sep, new LayoutParams(dp(1), dp(20)));
        View mic = new View(getContext());
        mic.setForeground(new Mic(AZUL));
        mic.setContentDescription("assistente de voz");
        mic.setOnClickListener(v -> a.ouvir());
        b.addView(mic, new LayoutParams(dp(40), dp(36)));
        return b;
    }

    // ---------- dados ----------
    /** recarrega apps (chamado pelo Main): dock = 5 mais usados/fixados; grade = os 8 seguintes; recentes = últimos abertos */
    void atualizar(List<ResolveInfo> ordemUso) {
        montarDock(ordemUso.subList(0, Math.min(5, ordemUso.size())));
        montarGrade(ordemUso.size() > 5 ? ordemUso.subList(5, Math.min(13, ordemUso.size())) : new ArrayList<>());
        List<ResolveInfo> rec = new ArrayList<>();
        try {
            long agora = System.currentTimeMillis();
            java.util.Map<String, android.app.usage.UsageStats> uso = ((android.app.usage.UsageStatsManager) getContext().getSystemService(Context.USAGE_STATS_SERVICE))
                    .queryAndAggregateUsageStats(agora - 86_400_000L * 3, agora);
            for (ResolveInfo r : a.todos) { android.app.usage.UsageStats u = uso.get(r.activityInfo.packageName); if (u != null && u.getLastTimeUsed() > 0 && !a.escondido(r)) rec.add(r); }
            rec.sort((x, y) -> Long.compare(uso.get(y.activityInfo.packageName).getLastTimeUsed(), uso.get(x.activityInfo.packageName).getLastTimeUsed()));
        } catch (RuntimeException semPermissao) { rec.clear(); }
        montarRecentes(rec);
        extras.montarHtop();
        vCal.recarregar();  // evento novo criado na agenda aparece ao voltar pra tela
        atualizarInfo();
    }

    void atualizarVivo() {
        if (SystemClock.uptimeMillis() / 1000 % 10 == 0) atualizarInfo();  // uptime, RAM e disco a cada 10 s
        atualizarMusica();
        aneis.invalidate();
        extras.vivo();
    }

    @Override protected void onAttachedToWindow() { super.onAttachedToWindow(); post(tique); }
    @Override protected void onDetachedFromWindow() { super.onDetachedFromWindow(); removeCallbacks(tique); }
    @Override protected void onWindowVisibilityChanged(int v) {
        super.onWindowVisibilityChanged(v);
        removeCallbacks(tique);
        if (v == VISIBLE) post(tique);  // fora da tela não atualiza nada (bateria)
    }

    // ---------- papel de parede: montanhas lilás (desenhado, sem imagem) ----------
    static final String[][] FUNDOS = {{"montanhas", "montanhas"}, {"noite", "noite"}, {"oled", "oled"}, {"foto", "foto…"}};

    /** fundo escolhido no editor: montanhas, noite (só céu), oled (preto puro) ou foto da galeria com véu escuro */
    static void desenharFundo(Canvas c, Rect r, String tipo, Bitmap foto) {
        if (tipo.equals("oled")) { c.drawColor(Color.BLACK); return; }
        if (tipo.equals("foto") && foto != null) {
            float esc = Math.max(r.width() / (float) foto.getWidth(), r.height() / (float) foto.getHeight());
            float w = foto.getWidth() * esc, h = foto.getHeight() * esc;
            RectF dst = new RectF((r.width() - w) / 2, (r.height() - h) / 2, (r.width() + w) / 2, (r.height() + h) / 2);
            c.drawBitmap(foto, null, dst, new Paint(Paint.FILTER_BITMAP_FLAG));
            c.drawColor(0x8C11111B);  // véu escuro: o texto continua legível
            return;
        }
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        int horizonte = mistura(BASE, LILAS, 0.12f);
        p.setShader(new LinearGradient(0, 0, 0, r.height(), new int[]{CRUST, BASE, horizonte}, new float[]{0, 0.55f, 1}, Shader.TileMode.CLAMP));
        c.drawRect(r, p);
        p.setShader(null);
        // estrelas fixas (mesma semente sempre)
        java.util.Random rnd = new java.util.Random(42);
        for (int i = 0; i < 70; i++) {
            p.setColor(alfa(TEXTO, 40 + rnd.nextInt(90)));
            c.drawCircle(rnd.nextFloat() * r.width(), rnd.nextFloat() * r.height() * 0.75f, 1 + rnd.nextFloat() * 1.6f, p);
        }
        if (tipo.equals("noite")) return;
        float h = r.height(), w = r.width();
        int[][] camadas = {{alfa(LILAS, 0x55), alfa(LILAS, 0x22)}, {alfa(SURF1, 0x88), alfa(SURF0, 0x55)},
                {mistura(BASE, LILAS, 0.1f), BASE}, {mistura(MANTLE, LILAS, 0.05f), CRUST}};
        float[] base = {0.74f, 0.79f, 0.85f, 0.91f}, amp = {0.07f, 0.06f, 0.05f, 0.035f};
        for (int k = 0; k < camadas.length; k++) {
            Path m = new Path();
            m.moveTo(0, h);
            java.util.Random rr = new java.util.Random(7 + k * 31);
            int picos = 5 + k * 2;
            for (int i = 0; i <= picos; i++) {
                float x = w * i / picos, y = h * (base[k] - amp[k] * (0.35f + rr.nextFloat() * 0.65f) * (i % 2 == 0 ? 1 : 0.45f));
                m.lineTo(x, y);
            }
            m.lineTo(w, h); m.close();
            p.setShader(new LinearGradient(0, h * (base[k] - amp[k]), 0, h, camadas[k][0], camadas[k][1], Shader.TileMode.CLAMP));
            c.drawPath(m, p);
        }
        p.setShader(null);
    }
}
