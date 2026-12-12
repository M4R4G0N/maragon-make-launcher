package dev.maragon.arch;

import android.app.AlertDialog;
import android.content.Context;
import android.content.pm.ResolveInfo;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.net.TrafficStats;
import android.text.SpannableStringBuilder;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;

/** Widgets próprios do launcher (sem depender de widget de outro app): relógio, htop, rede, cava, todo e fortune. */
class Extras {
    final Arch t;
    final Main a;
    Grande relogio;
    TextView fortune;
    LinearLayout htop, notas;
    Rede rede;
    Cava cava;
    LinearLayout crono;
    TextView cronoTempo, cronoBotao;
    Passos passos;
    int frase = -1;

    Extras(Arch t, Main a) {
        this.t = t; this.a = a;
        relogio = new Grande();
        relogio.setBackground(t.cartao());
        relogio.setMinimumHeight(t.dp(96));
        relogio.setOnClickListener(v -> a.abrirSeguro(new android.content.Intent(android.provider.AlarmClock.ACTION_SHOW_ALARMS)));

        htop = coluna();
        notas = coluna();
        rede = new Rede(); rede.setBackground(t.cartao());
        cava = new Cava(); cava.setBackground(t.cartao());

        montarCrono();
        passos = new Passos(); passos.setBackground(t.cartao());

        fortune = t.txt("", 10, Arch.TEXTO, false);
        fortune.setPadding(t.dp(12), t.dp(10), t.dp(12), t.dp(10));
        fortune.setBackground(t.cartao());
        fortune.setOnClickListener(v -> proximaFrase());
        proximaFrase();
        montarNotas();
    }

    LinearLayout coluna() {
        LinearLayout l = new LinearLayout(a);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setBackground(t.cartao());
        l.setPadding(t.dp(12), t.dp(10), t.dp(12), t.dp(8));
        return l;
    }

    TextView titulo(String s) {
        TextView v = t.txt("❯ " + s, 11, Arch.AZUL, true);
        v.setPadding(0, 0, 0, t.dp(6));
        return v;
    }

    /** chamado a cada 1 s com a tela visível */
    void vivo() {
        relogio.invalidate();
        rede.amostra();
        atualizarCrono();
        passos.invalidate();
        if (System.currentTimeMillis() / 1000 % 60 == 0) montarHtop();
    }

    // ---------- relógio grande em blocos ----------
    /** dígitos 3x5: cada string tem 15 posições, linha por linha (1 = bloco aceso) */
    static final String[] F = {"111101101101111", "010110010010111", "111001111100111", "111001111001111", "101101111001001",
            "111100111001111", "111100111101111", "111001001001001", "111101111101111", "111101111001111"};

    /** relógio HH:MM desenhado em blocos (com texto, os █ se sobrepunham) */
    class Grande extends View {
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        Grande() { super(a); }
        @Override protected void onDraw(Canvas c) {
            String hm = new java.text.SimpleDateFormat("HH:mm", Locale.ROOT).format(new java.util.Date());
            float d = getResources().getDisplayMetrics().density;
            // 4 dígitos de 3 colunas, 1 coluna entre eles e o ":" com 1 coluna = 17 colunas
            float px = Math.min((getWidth() - 32 * d) / 17f, (getHeight() - 24 * d) / 5f), gap = px * 0.14f;
            float x = (getWidth() - px * 17) / 2, y0 = (getHeight() - px * 5) / 2;
            p.setColor(Arch.AZUL);
            for (char ch : hm.toCharArray()) {
                if (ch == ':') {
                    for (int lin : new int[]{1, 3}) c.drawRoundRect(x + gap, y0 + lin * px + gap, x + px - gap, y0 + (lin + 1) * px - gap, gap, gap, p);
                    x += px * 2; continue;
                }
                String f = F[ch - '0'];
                for (int lin = 0; lin < 5; lin++)
                    for (int col = 0; col < 3; col++)
                        if (f.charAt(lin * 3 + col) == '1')
                            c.drawRoundRect(x + col * px + gap, y0 + lin * px + gap, x + (col + 1) * px - gap, y0 + (lin + 1) * px - gap, gap, gap, p);
                x += px * 4;
            }
        }
    }

    // ---------- htop: tempo de tela hoje ----------
    void montarHtop() {
        htop.removeAllViews();
        Calendar c = Calendar.getInstance();
        c.set(Calendar.HOUR_OF_DAY, 0); c.set(Calendar.MINUTE, 0); c.set(Calendar.SECOND, 0);
        List<Object[]> uso = new ArrayList<>();
        long total = 0;
        try {
            Map<String, android.app.usage.UsageStats> m = ((android.app.usage.UsageStatsManager) a.getSystemService(Context.USAGE_STATS_SERVICE))
                    .queryAndAggregateUsageStats(c.getTimeInMillis(), System.currentTimeMillis());
            for (ResolveInfo r : a.todos) {
                android.app.usage.UsageStats u = m.get(r.activityInfo.packageName);
                long ms = u == null ? 0 : u.getTotalTimeInForeground();
                if (ms < 60_000) continue;
                total += ms;
                uso.add(new Object[]{a.nome(r), ms});
            }
        } catch (RuntimeException semPermissao) { /* sem acesso ao uso */ }
        uso.sort((x, y) -> Long.compare((long) y[1], (long) x[1]));
        htop.addView(titulo("htop · tela hoje: " + tempo(total)));
        if (uso.isEmpty()) { htop.addView(t.txt("libere o \"acesso ao uso\" pra ver", 10, Arch.SUB, false)); return; }
        long maior = (long) uso.get(0)[1];
        int[] cores = {Arch.VERDE, Arch.AZUL, Arch.LILAS, Arch.PESSEGO, Arch.AMARELO};
        for (int i = 0; i < Math.min(5, uso.size()); i++) {
            long ms = (long) uso.get(i)[1];
            int cheio = (int) Math.max(1, Math.round(14.0 * ms / maior));
            SpannableStringBuilder s = new SpannableStringBuilder();
            Arch.add(s, String.format(Locale.ROOT, "%-11s", Arch.curto((String) uso.get(i)[0], 11)), Arch.TEXTO);
            Arch.add(s, "█".repeat(cheio), cores[i]);
            Arch.add(s, "░".repeat(14 - cheio), Arch.SURF1);
            Arch.add(s, " " + tempo(ms), Arch.SUB);
            TextView l = t.txt(s, 10, Arch.TEXTO, false);
            l.setPadding(0, t.dp(2), 0, t.dp(2));
            htop.addView(l);
        }
    }

    static String tempo(long ms) {
        long min = ms / 60_000;
        return min >= 60 ? (min / 60) + "h" + String.format(Locale.ROOT, "%02d", min % 60) : min + "min";
    }

    // ---------- rede: velocidade ao vivo ----------
    class Rede extends View {
        final float[] desce = new float[40], sobe = new float[40];
        long rx = -1, tx = -1;
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        Rede() { super(a); }

        void amostra() {
            long r = TrafficStats.getTotalRxBytes(), s = TrafficStats.getTotalTxBytes();
            if (rx >= 0) {
                System.arraycopy(desce, 1, desce, 0, desce.length - 1);
                System.arraycopy(sobe, 1, sobe, 0, sobe.length - 1);
                desce[desce.length - 1] = Math.max(0, r - rx);
                sobe[sobe.length - 1] = Math.max(0, s - tx);
            }
            rx = r; tx = s;
            invalidate();
        }

        String vel(float b) { return b > 1e6 ? String.format(Locale.ROOT, "%.1f MB/s", b / 1e6) : String.format(Locale.ROOT, "%.0f KB/s", b / 1e3); }

        @Override protected void onDraw(Canvas c) {
            float d = getResources().getDisplayMetrics().density, w = getWidth(), h = getHeight();
            p.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
            p.setTextSize(11 * d); p.setColor(Arch.AZUL);
            c.drawText("❯ rede", 12 * d, 20 * d, p);
            p.setTypeface(Typeface.MONOSPACE); p.setTextSize(10 * d);
            p.setColor(Arch.VERDE); c.drawText("↓ " + vel(desce[desce.length - 1]), 12 * d, 36 * d, p);
            p.setColor(Arch.AZUL); c.drawText("↑ " + vel(sobe[sobe.length - 1]), w / 2, 36 * d, p);
            float max = 1;
            for (int i = 0; i < desce.length; i++) max = Math.max(max, Math.max(desce[i], sobe[i]));
            float topo = 46 * d, base = h - 10 * d, x0 = 12 * d, x1 = w - 12 * d;
            for (int k = 0; k < 2; k++) {
                float[] v = k == 0 ? desce : sobe;
                Path path = new Path();
                for (int i = 0; i < v.length; i++) {
                    float x = x0 + (x1 - x0) * i / (v.length - 1), y = base - (base - topo) * v[i] / max;
                    if (i == 0) path.moveTo(x, y); else path.lineTo(x, y);
                }
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.6f * d);
                p.setColor(k == 0 ? Arch.VERDE : Arch.AZUL);
                c.drawPath(path, p);
                p.setStyle(Paint.Style.FILL);
            }
        }
    }

    // ---------- cava: barras dançando com a música ----------
    class Cava extends View {
        final float[] barra = new float[16];
        final Random rnd = new Random();
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        Cava() { super(a); }

        @Override protected void onDraw(Canvas c) {
            float d = getResources().getDisplayMetrics().density, w = getWidth(), h = getHeight();
            boolean toca = ((android.media.AudioManager) a.getSystemService(Context.AUDIO_SERVICE)).isMusicActive();
            p.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
            p.setTextSize(11 * d); p.setColor(Arch.AZUL);
            c.drawText(toca ? "❯ cava" : "❯ cava · sem música", 12 * d, 20 * d, p);
            float topo = 30 * d, base = h - 10 * d, x0 = 12 * d, lw = (w - 24 * d) / barra.length;
            for (int i = 0; i < barra.length; i++) {
                float alvo = toca ? 0.15f + rnd.nextFloat() * (0.85f - Math.abs(i - barra.length / 2f) / barra.length) : 0.04f;
                barra[i] += (alvo - barra[i]) * 0.45f;
                float topoB = base - (base - topo) * barra[i];
                p.setColor(Arch.PALETA[i * Arch.PALETA.length / barra.length]);
                c.drawRoundRect(x0 + i * lw + lw * 0.15f, topoB, x0 + (i + 1) * lw - lw * 0.15f, base, 2 * d, 2 * d, p);
            }
            // só anima quando tem música e a tela está visível (bateria)
            if (isShown()) postInvalidateDelayed(toca ? 90 : 1500);
        }
    }

    // ---------- cronômetro (continua contando com o app fechado: guarda a hora de início) ----------
    void montarCrono() {
        crono = coluna();
        crono.addView(titulo("cronômetro"));
        cronoTempo = t.txt("00:00:00", 20, Arch.TEXTO, true);
        cronoTempo.setGravity(Gravity.CENTER);
        crono.addView(cronoTempo, new LinearLayout.LayoutParams(-1, 0, 1f));
        LinearLayout bt = new LinearLayout(a);
        bt.setGravity(Gravity.CENTER);
        cronoBotao = t.txt("▶", 13, Arch.CRUST, true);
        cronoBotao.setGravity(Gravity.CENTER);
        cronoBotao.setOnClickListener(v -> {
            long agora = System.currentTimeMillis(), ini = a.sp.getLong("cronoIni", 0);
            if (ini > 0) a.sp.edit().putLong("cronoAcum", a.sp.getLong("cronoAcum", 0) + agora - ini).putLong("cronoIni", 0).apply();
            else a.sp.edit().putLong("cronoIni", agora).apply();
            atualizarCrono();
        });
        TextView zera = t.txt("↺", 13, Arch.SUB, true);
        zera.setGravity(Gravity.CENTER);
        zera.setBackground(Arch.cartao(Arch.SURF0, 0, 7, 0, a));
        zera.setOnClickListener(v -> { a.sp.edit().putLong("cronoIni", 0).putLong("cronoAcum", 0).apply(); atualizarCrono(); });
        bt.addView(cronoBotao, new LinearLayout.LayoutParams(t.dp(44), t.dp(24)));
        LinearLayout.LayoutParams lz = new LinearLayout.LayoutParams(t.dp(36), t.dp(24)); lz.leftMargin = t.dp(8);
        bt.addView(zera, lz);
        crono.addView(bt);
        atualizarCrono();
    }

    void atualizarCrono() {
        long ini = a.sp.getLong("cronoIni", 0), ms = a.sp.getLong("cronoAcum", 0) + (ini > 0 ? System.currentTimeMillis() - ini : 0);
        long s = ms / 1000;
        cronoTempo.setText(String.format(Locale.ROOT, "%02d:%02d:%02d", s / 3600, s / 60 % 60, s % 60));
        cronoTempo.setTextColor(ini > 0 ? Arch.VERDE : Arch.TEXTO);
        cronoBotao.setText(ini > 0 ? "⏸" : "▶");
        cronoBotao.setBackground(Arch.cartao(ini > 0 ? Arch.PESSEGO : Arch.AZUL, 0, 7, 0, a));
    }

    // ---------- passos hoje (sensor de passos do celular) ----------
    class Passos extends View implements android.hardware.SensorEventListener {
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        final android.hardware.SensorManager sm = (android.hardware.SensorManager) a.getSystemService(Context.SENSOR_SERVICE);
        final android.hardware.Sensor sensor = sm.getDefaultSensor(android.hardware.Sensor.TYPE_STEP_COUNTER);
        boolean ouvindo;
        static final int META = 6000;
        Passos() { super(a); setOnClickListener(v -> { if (!permitido()) a.requestPermissions(new String[]{"android.permission.ACTIVITY_RECOGNITION"}, Main.PEDIR_PASSOS); }); }

        boolean permitido() {
            return android.os.Build.VERSION.SDK_INT < 29  // no Android 9 o sensor de passos não pede permissão
                    || a.checkSelfPermission("android.permission.ACTIVITY_RECOGNITION") == android.content.pm.PackageManager.PERMISSION_GRANTED;
        }

        String hoje() { return new java.text.SimpleDateFormat("yyyyMMdd", Locale.ROOT).format(new java.util.Date()); }

        /**
         * o sensor conta desde que o celular ligou; a base do dia é a primeira leitura do dia.
         * shortcut: passos dados antes de a tela inicial aparecer no dia não entram; contar tudo pede um serviço à meia-noite.
         */
        @Override public void onSensorChanged(android.hardware.SensorEvent e) {
            long total = (long) e.values[0];
            String dia = hoje();
            if (!dia.equals(a.sp.getString("passosDia", "")) || total < a.sp.getLong("passosBase", 0))
                a.sp.edit().putString("passosDia", dia).putLong("passosBase", total).apply();
            a.sp.edit().putLong("passosHoje", total - a.sp.getLong("passosBase", total)).apply();
            invalidate();
        }
        @Override public void onAccuracyChanged(android.hardware.Sensor s, int acc) {}

        void ligar(boolean visivel) {
            if (visivel && sensor != null && permitido() && !ouvindo) ouvindo = sm.registerListener(this, sensor, android.hardware.SensorManager.SENSOR_DELAY_NORMAL);
            else if (!visivel && ouvindo) { sm.unregisterListener(this); ouvindo = false; }
        }
        @Override protected void onWindowVisibilityChanged(int v) { super.onWindowVisibilityChanged(v); ligar(v == VISIBLE); }

        @Override protected void onDraw(Canvas c) {
            float d = getResources().getDisplayMetrics().density, w = getWidth(), h = getHeight(), x0 = 12 * d;
            p.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
            p.setTextSize(11 * d); p.setColor(Arch.AZUL);
            c.drawText("❯ passos hoje", x0, 20 * d, p);
            if (sensor == null || !permitido()) {
                p.setTypeface(Typeface.MONOSPACE); p.setTextSize(9.5f * d); p.setColor(Arch.SUB);
                c.drawText(sensor == null ? "sem sensor de passos" : "toque pra permitir", x0, 44 * d, p);
                return;
            }
            ligar(getWindowVisibility() == VISIBLE);
            long n = hoje().equals(a.sp.getString("passosDia", "")) ? a.sp.getLong("passosHoje", 0) : 0;
            p.setTextSize(20 * d); p.setColor(Arch.TEXTO);
            c.drawText(String.valueOf(n), x0, 50 * d, p);
            p.setTypeface(Typeface.MONOSPACE); p.setTextSize(9 * d); p.setColor(Arch.SUB);
            c.drawText(String.format(Locale.ROOT, "%.1f km · meta %d", n * 0.00075, META), x0, 66 * d, p);
            float bw = w - 2 * x0, by = h - 16 * d, f = Math.min(1f, n / (float) META);
            p.setColor(Arch.SURF0); c.drawRoundRect(x0, by, x0 + bw, by + 7 * d, 3.5f * d, 3.5f * d, p);
            p.setColor(f >= 1 ? Arch.VERDE : Arch.AZUL); c.drawRoundRect(x0, by, x0 + bw * f, by + 7 * d, 3.5f * d, 3.5f * d, p);
        }
    }

    // ---------- todo.txt: lista de tarefas ----------
    List<String> tarefas() {
        List<String> l = new ArrayList<>(List.of(a.sp.getString("todo", "beber água\n[x] instalar o launcher").split("\n")));
        l.remove("");
        return l;
    }

    void salvarTarefas(List<String> l) { a.sp.edit().putString("todo", String.join("\n", l)).apply(); montarNotas(); }

    void montarNotas() {
        notas.removeAllViews();
        LinearLayout topo = new LinearLayout(a);
        topo.setGravity(Gravity.CENTER_VERTICAL);
        topo.addView(titulo("todo.txt"), new LinearLayout.LayoutParams(0, -2, 1f));
        TextView mais = t.txt("+ nova", 10.5f, Arch.VERDE, true);
        mais.setPadding(t.dp(8), 0, t.dp(8), t.dp(6));
        mais.setOnClickListener(v -> novaTarefa());
        TextView limpar = t.txt("limpar [x]", 10.5f, Arch.SUB, false);
        limpar.setPadding(t.dp(8), 0, 0, t.dp(6));
        limpar.setOnClickListener(v -> { List<String> l = tarefas(); l.removeIf(s -> s.startsWith("[x] ")); salvarTarefas(l); });
        topo.addView(mais); topo.addView(limpar);
        notas.addView(topo);
        List<String> l = tarefas();
        if (l.isEmpty()) notas.addView(t.txt("nada pra fazer 🎉", 10.5f, Arch.SUB, false));
        for (int i = 0; i < l.size(); i++) {
            String s = l.get(i);
            boolean feito = s.startsWith("[x] ");
            TextView v = t.txt((feito ? "[x] " : "[ ] ") + (feito ? s.substring(4) : s), 11, feito ? Arch.OVERLAY : Arch.TEXTO, false);
            if (feito) v.setPaintFlags(v.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
            v.setPadding(0, t.dp(5), 0, t.dp(5));
            final int k = i;
            v.setOnClickListener(x -> {
                List<String> m = tarefas();
                String it = m.get(k);
                m.set(k, it.startsWith("[x] ") ? it.substring(4) : "[x] " + it);
                salvarTarefas(m);
            });
            notas.addView(v);
        }
    }

    void novaTarefa() {
        EditText e = new EditText(a);
        e.setSingleLine(true);
        e.setTextColor(Arch.TEXTO); e.setTypeface(Typeface.MONOSPACE);
        AlertDialog d = new AlertDialog.Builder(a).setTitle("❯ echo \"tarefa\" >> todo.txt").setView(e)
                .setPositiveButton("ok", (x, y) -> {
                    String s = e.getText().toString().replace("\n", " ").trim();
                    if (!s.isEmpty()) { List<String> l = tarefas(); l.add(0, s); salvarTarefas(l); }
                })
                .setNegativeButton("cancelar", null).create();
        d.show();
        e.requestFocus();
        d.getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE);
    }

    // ---------- fortune | cowsay ----------
    static final String[] FRASES = {
            "Funciona na minha máquina.", "Já tentou desligar e ligar de novo?", "sudo faz um sanduíche pra mim",
            "Não existe nuvem: é só o computador de outra pessoa.", "Backup que você não testou não é backup.",
            "rm -rf com calma, sempre.", "Primeiro faça funcionar. Depois deixe bonito.", "Ctrl+S antes que seja tarde.",
            "O bug não está no compilador.", "Commit pequeno, vida longa.", "Leia o erro inteiro. A resposta costuma estar lá.",
            "Senha forte, 2FA ligado, vida tranquila.", "Um app a menos é mais bateria.", "Hoje é um bom dia pra reiniciar o celular.",
            "Quem documenta, agradece a si mesmo depois."};

    void proximaFrase() {
        frase = (frase + 1 + new Random().nextInt(FRASES.length - 1)) % FRASES.length;
        String f = FRASES[frase];
        String borda = "-".repeat(Math.min(f.length(), 34) + 2);
        StringBuilder s = new StringBuilder(" " + borda.replace('-', '_') + "\n");
        for (String linha : quebrar(f, 34)) s.append("< ").append(String.format(Locale.ROOT, "%-" + Math.min(f.length(), 34) + "s", linha)).append(" >\n");
        s.append(" ").append(borda).append("\n");
        s.append("        \\   ^__^\n         \\  (oo)\\_______\n            (__)\\       )\\/\\\n                ||----w |\n                ||     ||");
        fortune.setText(s.toString());
    }

    static List<String> quebrar(String s, int max) {
        List<String> l = new ArrayList<>();
        StringBuilder atual = new StringBuilder();
        for (String p : s.split(" ")) {
            if (atual.length() > 0 && atual.length() + 1 + p.length() > max) { l.add(atual.toString()); atual.setLength(0); }
            if (atual.length() > 0) atual.append(' ');
            atual.append(p);
        }
        if (atual.length() > 0) l.add(atual.toString());
        return l;
    }
}
