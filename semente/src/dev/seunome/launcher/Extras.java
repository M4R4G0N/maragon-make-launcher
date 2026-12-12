package dev.seunome.launcher;

import android.app.AlertDialog;
import android.content.Context;
import android.content.pm.ResolveInfo;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.net.TrafficStats;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Blocos úteis que vêm com a semente: apps recentes, grade de apps, tempo de tela, rede, cronômetro, passos e tarefas. */
class Extras {
    final Tela t;
    final Main a;
    final LinearLayout recentes, grade, tempoTela, tarefas, crono;
    final Rede rede;
    final Passos passos;
    TextView cronoTempo, cronoBotao;

    Extras(Tela t, Main a) {
        this.t = t; this.a = a;
        recentes = t.cartao();
        grade = t.cartao();
        tempoTela = t.cartao();
        tarefas = t.cartao();
        rede = new Rede(); rede.setBackground(Cores.cartao(a, Cores.CARTAO, Cores.BORDA, 18));
        passos = new Passos(); passos.setBackground(Cores.cartao(a, Cores.CARTAO, Cores.BORDA, 18));
        crono = t.cartao();
        montarCrono();
        montarTarefas();
    }

    /** chamado a cada 2 s com a tela visível */
    void vivo() {
        rede.amostra();
        atualizarCrono();
        passos.invalidate();
    }

    /** chamado ao voltar pra tela inicial e quando os apps mudam */
    void atualizar(List<ResolveInfo> ordem) {
        montarGrade(ordem.size() > 5 ? ordem.subList(5, Math.min(13, ordem.size())) : new ArrayList<>());
        Map<String, android.app.usage.UsageStats> uso3 = uso(System.currentTimeMillis() - 86_400_000L * 3);
        List<ResolveInfo> rec = new ArrayList<>();
        if (uso3 != null) {
            for (ResolveInfo r : a.todos) { android.app.usage.UsageStats u = uso3.get(r.activityInfo.packageName); if (u != null && u.getLastTimeUsed() > 0 && !a.escondido(r)) rec.add(r); }
            rec.sort((x, y) -> Long.compare(uso3.get(y.activityInfo.packageName).getLastTimeUsed(), uso3.get(x.activityInfo.packageName).getLastTimeUsed()));
        }
        montarRecentes(rec);
        montarTempoTela();
    }

    /** uso dos apps desde "desde" (null sem a permissão "acesso ao uso") */
    Map<String, android.app.usage.UsageStats> uso(long desde) {
        try {
            return ((android.app.usage.UsageStatsManager) a.getSystemService(Context.USAGE_STATS_SERVICE)).queryAndAggregateUsageStats(desde, System.currentTimeMillis());
        } catch (RuntimeException semPermissao) { return null; }
    }

    TextView semPermissao(String s) {
        TextView v = a.texto(s, 12, Cores.SUB, false);
        v.setOnClickListener(x -> a.abrirSeguro(new android.content.Intent(android.provider.Settings.ACTION_USAGE_ACCESS_SETTINGS)));
        return v;
    }

    // ---------- apps recentes ----------
    void montarRecentes(List<ResolveInfo> apps) {
        recentes.removeAllViews();
        recentes.addView(t.rotulo("recentes"));
        for (int i = 0; i < Math.min(4, apps.size()); i++) {
            ResolveInfo r = apps.get(i);
            LinearLayout l = new LinearLayout(a); l.setGravity(Gravity.CENTER_VERTICAL);
            ImageView ic = new ImageView(a); ic.setImageDrawable(a.icone(r));
            l.addView(ic, new LinearLayout.LayoutParams(a.dp(22), a.dp(22)));
            TextView n = a.texto(a.nome(r), 13, Cores.TEXTO, false); n.setSingleLine(true); n.setPadding(a.dp(10), 0, 0, 0);
            l.addView(n);
            l.setPadding(0, a.dp(4), 0, a.dp(4));
            l.setOnClickListener(v -> a.abrir(r));
            l.setOnLongClickListener(v -> { a.menuApp(v, r); return true; });
            recentes.addView(l);
        }
        if (apps.isEmpty()) recentes.addView(semPermissao("toque pra liberar o acesso ao uso"));
    }

    // ---------- grade 4x2 com os apps seguintes ao dock ----------
    void montarGrade(List<ResolveInfo> apps) {
        grade.removeAllViews();
        for (int lin = 0; lin < 2; lin++) {
            LinearLayout l = new LinearLayout(a);
            for (int col = 0; col < 4; col++) {
                int i = lin * 4 + col;
                if (i >= apps.size()) { l.addView(new View(a), new LinearLayout.LayoutParams(0, 1, 1f)); continue; }
                ResolveInfo r = apps.get(i);
                LinearLayout item = new LinearLayout(a);
                item.setOrientation(LinearLayout.VERTICAL); item.setGravity(Gravity.CENTER_HORIZONTAL);
                ImageView ic = new ImageView(a); ic.setImageDrawable(a.icone(r));
                item.addView(ic, new LinearLayout.LayoutParams(a.dp(44), a.dp(44)));
                TextView n = a.texto(a.nome(r), 11, Cores.SUB, false);
                n.setGravity(Gravity.CENTER); n.setSingleLine(true); n.setEllipsize(android.text.TextUtils.TruncateAt.END);
                item.addView(n, new LinearLayout.LayoutParams(-1, -2));
                item.setOnClickListener(v -> a.abrir(r));
                item.setOnLongClickListener(v -> { a.menuApp(v, r); return true; });
                LinearLayout.LayoutParams li = new LinearLayout.LayoutParams(0, -2, 1f); li.topMargin = a.dp(lin == 0 ? 0 : 10);
                l.addView(item, li);
            }
            grade.addView(l);
        }
    }

    // ---------- tempo de tela hoje ----------
    void montarTempoTela() {
        tempoTela.removeAllViews();
        Calendar c = Calendar.getInstance();
        c.set(Calendar.HOUR_OF_DAY, 0); c.set(Calendar.MINUTE, 0); c.set(Calendar.SECOND, 0);
        Map<String, android.app.usage.UsageStats> m = uso(c.getTimeInMillis());
        List<Object[]> lista = new ArrayList<>();
        long total = 0;
        if (m != null) for (ResolveInfo r : a.todos) {
            android.app.usage.UsageStats u = m.get(r.activityInfo.packageName);
            long ms = u == null ? 0 : u.getTotalTimeInForeground();
            if (ms < 60_000) continue;
            total += ms;
            lista.add(new Object[]{a.nome(r), ms});
        }
        lista.sort((x, y) -> Long.compare((long) y[1], (long) x[1]));
        tempoTela.addView(t.rotulo("tempo de tela hoje · " + tempo(total)));
        if (m == null) { tempoTela.addView(semPermissao("toque pra liberar o acesso ao uso")); return; }
        long maior = lista.isEmpty() ? 1 : (long) lista.get(0)[1];
        for (int i = 0; i < Math.min(4, lista.size()); i++) {
            long ms = (long) lista.get(i)[1];
            // nome e tempo numa linha, a barra embaixo: em bloco estreito o nome não some
            LinearLayout l = new LinearLayout(a); l.setPadding(0, a.dp(4), 0, 0);
            TextView n = a.texto((String) lista.get(i)[0], 12, Cores.TEXTO, false);
            n.setSingleLine(true); n.setEllipsize(android.text.TextUtils.TruncateAt.END);
            l.addView(n, new LinearLayout.LayoutParams(0, -2, 1f));
            TextView tm = a.texto(tempo(ms), 12, Cores.SUB, false); tm.setPadding(a.dp(6), 0, 0, 0);
            l.addView(tm);
            tempoTela.addView(l);
            LinearLayout trilho = new LinearLayout(a);
            View barra = new View(a); barra.setBackground(Cores.cartao(a, Cores.DESTAQUE, 0, 2));
            trilho.addView(barra, new LinearLayout.LayoutParams(0, a.dp(4), ms));
            trilho.addView(new View(a), new LinearLayout.LayoutParams(0, a.dp(4), Math.max(0, maior - ms)));
            LinearLayout.LayoutParams lt = new LinearLayout.LayoutParams(-1, -2); lt.topMargin = a.dp(2);
            tempoTela.addView(trilho, lt);
        }
    }

    static String tempo(long ms) {
        long min = ms / 60_000;
        return min >= 60 ? (min / 60) + "h" + String.format(Locale.ROOT, "%02d", min % 60) : min + " min";
    }

    // ---------- rede ao vivo ----------
    class Rede extends View {
        final float[] desce = new float[30], sobe = new float[30];
        long rx = -1, tx = -1;
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        Rede() { super(a); setMinimumHeight(a.dp(110)); }

        void amostra() {
            long r = TrafficStats.getTotalRxBytes(), s = TrafficStats.getTotalTxBytes();
            if (rx >= 0) {
                System.arraycopy(desce, 1, desce, 0, desce.length - 1);
                System.arraycopy(sobe, 1, sobe, 0, sobe.length - 1);
                desce[desce.length - 1] = Math.max(0, r - rx) / 2f;  // amostra a cada 2 s
                sobe[sobe.length - 1] = Math.max(0, s - tx) / 2f;
            }
            rx = r; tx = s;
            invalidate();
        }

        String vel(float b) { return b > 1e6 ? String.format(Locale.ROOT, "%.1f MB/s", b / 1e6) : String.format(Locale.ROOT, "%.0f KB/s", b / 1e3); }

        @Override protected void onDraw(Canvas c) {
            float d = getResources().getDisplayMetrics().density, w = getWidth(), h = getHeight(), x0 = 16 * d;
            p.setStyle(Paint.Style.FILL);
            p.setTypeface(Typeface.create("sans-serif", Typeface.BOLD)); p.setTextSize(12 * d); p.setColor(Cores.DESTAQUE);
            c.drawText("rede", x0, 26 * d, p);
            p.setTypeface(Typeface.DEFAULT); p.setTextSize(12 * d);
            p.setColor(Cores.VERDE); c.drawText("↓ " + vel(desce[desce.length - 1]), x0, 46 * d, p);
            p.setColor(Cores.DESTAQUE); c.drawText("↑ " + vel(sobe[sobe.length - 1]), w / 2, 46 * d, p);
            float max = 1;
            for (int i = 0; i < desce.length; i++) max = Math.max(max, Math.max(desce[i], sobe[i]));
            float topo = 56 * d, base = h - 12 * d;
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2 * d);
            for (int k = 0; k < 2; k++) {
                float[] v = k == 0 ? desce : sobe;
                Path path = new Path();
                for (int i = 0; i < v.length; i++) {
                    float x = x0 + (w - 2 * x0) * i / (v.length - 1), y = base - (base - topo) * v[i] / max;
                    if (i == 0) path.moveTo(x, y); else path.lineTo(x, y);
                }
                p.setColor(k == 0 ? Cores.VERDE : Cores.DESTAQUE);
                c.drawPath(path, p);
            }
        }
    }

    // ---------- cronômetro (guarda a hora de início: continua contando com o app fechado) ----------
    void montarCrono() {
        crono.addView(t.rotulo("cronômetro"));
        cronoTempo = a.texto("00:00:00", 26, Cores.TEXTO, false);
        cronoTempo.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        crono.addView(cronoTempo);
        LinearLayout bt = new LinearLayout(a);
        cronoBotao = a.texto("", 13, Cores.FUNDO, true);
        cronoBotao.setGravity(Gravity.CENTER);
        cronoBotao.setOnClickListener(v -> {
            long agora = System.currentTimeMillis(), ini = a.sp.getLong("cronoIni", 0);
            if (ini > 0) a.sp.edit().putLong("cronoAcum", a.sp.getLong("cronoAcum", 0) + agora - ini).putLong("cronoIni", 0).apply();
            else a.sp.edit().putLong("cronoIni", agora).apply();
            atualizarCrono();
        });
        TextView zera = a.texto("zerar", 13, Cores.TEXTO, false);
        zera.setGravity(Gravity.CENTER);
        zera.setBackground(Cores.cartao(a, Cores.BORDA, 0, 10));
        zera.setOnClickListener(v -> { a.sp.edit().putLong("cronoIni", 0).putLong("cronoAcum", 0).apply(); atualizarCrono(); });
        bt.addView(cronoBotao, new LinearLayout.LayoutParams(0, a.dp(34), 1f));
        LinearLayout.LayoutParams lz = new LinearLayout.LayoutParams(0, a.dp(34), 1f); lz.leftMargin = a.dp(8);
        bt.addView(zera, lz);
        LinearLayout.LayoutParams lb = new LinearLayout.LayoutParams(-1, -2); lb.topMargin = a.dp(8);
        crono.addView(bt, lb);
        atualizarCrono();
    }

    void atualizarCrono() {
        long ini = a.sp.getLong("cronoIni", 0), s = (a.sp.getLong("cronoAcum", 0) + (ini > 0 ? System.currentTimeMillis() - ini : 0)) / 1000;
        cronoTempo.setText(String.format(Locale.ROOT, "%02d:%02d:%02d", s / 3600, s / 60 % 60, s % 60));
        cronoBotao.setText(ini > 0 ? "pausar" : "iniciar");
        cronoBotao.setBackground(Cores.cartao(a, ini > 0 ? Cores.AMARELO : Cores.DESTAQUE, 0, 10));
    }

    // ---------- passos hoje (sensor de passos do celular) ----------
    class Passos extends View implements android.hardware.SensorEventListener {
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        final android.hardware.SensorManager sm = (android.hardware.SensorManager) a.getSystemService(Context.SENSOR_SERVICE);
        final android.hardware.Sensor sensor = sm.getDefaultSensor(android.hardware.Sensor.TYPE_STEP_COUNTER);
        boolean ouvindo;
        static final int META = 6000;
        Passos() {
            super(a);
            setMinimumHeight(a.dp(110));
            setOnClickListener(v -> { if (!permitido()) a.requestPermissions(new String[]{"android.permission.ACTIVITY_RECOGNITION"}, Main.PEDIR_PASSOS); });
        }

        boolean permitido() {
            return android.os.Build.VERSION.SDK_INT < 29  // no Android 9 o sensor de passos não pede permissão
                    || a.checkSelfPermission("android.permission.ACTIVITY_RECOGNITION") == android.content.pm.PackageManager.PERMISSION_GRANTED;
        }

        String hoje() { return new java.text.SimpleDateFormat("yyyyMMdd", Locale.ROOT).format(new java.util.Date()); }

        /**
         * o sensor conta desde que o celular ligou; a base do dia é a primeira leitura do dia.
         * shortcut: passos antes de a tela inicial aparecer no dia não entram; contar tudo pede um serviço à meia-noite.
         */
        @Override public void onSensorChanged(android.hardware.SensorEvent e) {
            long total = (long) e.values[0];
            if (!hoje().equals(a.sp.getString("passosDia", "")) || total < a.sp.getLong("passosBase", 0))
                a.sp.edit().putString("passosDia", hoje()).putLong("passosBase", total).apply();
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
            float d = getResources().getDisplayMetrics().density, w = getWidth(), h = getHeight(), x0 = 16 * d;
            p.setTypeface(Typeface.create("sans-serif", Typeface.BOLD)); p.setTextSize(12 * d); p.setColor(Cores.DESTAQUE);
            c.drawText("passos hoje", x0, 26 * d, p);
            p.setTypeface(Typeface.DEFAULT);
            if (sensor == null || !permitido()) {
                p.setTextSize(12 * d); p.setColor(Cores.SUB);
                c.drawText(sensor == null ? "sem sensor de passos" : "toque pra permitir", x0, 50 * d, p);
                return;
            }
            ligar(getWindowVisibility() == VISIBLE);
            long n = hoje().equals(a.sp.getString("passosDia", "")) ? a.sp.getLong("passosHoje", 0) : 0;
            p.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL)); p.setTextSize(26 * d); p.setColor(Cores.TEXTO);
            c.drawText(String.valueOf(n), x0, 60 * d, p);
            p.setTypeface(Typeface.DEFAULT); p.setTextSize(11 * d); p.setColor(Cores.SUB);
            c.drawText(String.format(Locale.ROOT, "%.1f km · meta %d", n * 0.00075, META), x0, 78 * d, p);
            float by = h - 18 * d, f = Math.min(1f, n / (float) META);
            p.setColor(Cores.BORDA); c.drawRoundRect(x0, by, w - x0, by + 6 * d, 3 * d, 3 * d, p);
            p.setColor(f >= 1 ? Cores.VERDE : Cores.DESTAQUE); c.drawRoundRect(x0, by, x0 + (w - 2 * x0) * f, by + 6 * d, 3 * d, 3 * d, p);
        }
    }

    // ---------- tarefas ----------
    List<String> lista() {
        List<String> l = new ArrayList<>(List.of(a.sp.getString("tarefas", "").split("\n")));
        l.remove("");
        return l;
    }

    void salvar(List<String> l) { a.sp.edit().putString("tarefas", String.join("\n", l)).apply(); montarTarefas(); }

    /** tocar marca/desmarca; "[x] " no começo = feita */
    void montarTarefas() {
        tarefas.removeAllViews();
        LinearLayout topo = new LinearLayout(a);
        topo.setGravity(Gravity.CENTER_VERTICAL);
        topo.addView(t.rotulo("tarefas"), new LinearLayout.LayoutParams(0, -2, 1f));
        TextView nova = a.texto("+ nova", 12, Cores.DESTAQUE, true);
        nova.setPadding(a.dp(8), 0, a.dp(8), a.dp(6));
        nova.setOnClickListener(v -> novaTarefa());
        TextView limpar = a.texto("limpar feitas", 12, Cores.SUB, false);
        limpar.setPadding(a.dp(8), 0, 0, a.dp(6));
        limpar.setOnClickListener(v -> { List<String> l = lista(); l.removeIf(s -> s.startsWith("[x] ")); salvar(l); });
        topo.addView(nova); topo.addView(limpar);
        tarefas.addView(topo);
        List<String> l = lista();
        if (l.isEmpty()) tarefas.addView(a.texto("nada pra fazer", 13, Cores.SUB, false));
        for (int i = 0; i < l.size(); i++) {
            boolean feita = l.get(i).startsWith("[x] ");
            TextView v = a.texto((feita ? "☑  " : "☐  ") + (feita ? l.get(i).substring(4) : l.get(i)), 14, feita ? Cores.SUB : Cores.TEXTO, false);
            if (feita) v.setPaintFlags(v.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
            v.setPadding(0, a.dp(5), 0, a.dp(5));
            final int k = i;
            v.setOnClickListener(x -> {
                List<String> m = lista();
                String it = m.get(k);
                m.set(k, it.startsWith("[x] ") ? it.substring(4) : "[x] " + it);
                salvar(m);
            });
            tarefas.addView(v);
        }
    }

    void novaTarefa() {
        EditText e = new EditText(a);
        e.setSingleLine(true); e.setTextColor(Cores.TEXTO);
        AlertDialog d = new AlertDialog.Builder(a).setTitle("nova tarefa").setView(e)
                .setPositiveButton("ok", (x, y) -> {
                    String s = e.getText().toString().replace("\n", " ").trim();
                    if (!s.isEmpty()) { List<String> l = lista(); l.add(0, s); salvar(l); }
                })
                .setNegativeButton("cancelar", null).create();
        d.show();
        e.requestFocus();
        d.getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE);
    }
}
