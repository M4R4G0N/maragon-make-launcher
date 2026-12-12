package dev.maragon.arch;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.ResolveInfo;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.GestureDetector;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.BaseAdapter;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Tela principal: lista de apps, gaveta, menu de app e gestos. O visual da tela inicial fica em Arch.java. */
public class Main extends Activity {
    List<ResolveInfo> todos = new ArrayList<>();
    final List<ResolveInfo> visiveis = new ArrayList<>();
    SharedPreferences sp;
    Arch arch;
    FrameLayout tela;
    LinearLayout gaveta;
    EditText busca;
    TextView titulo;
    BaseAdapter adaptador;
    GestureDetector gestos;
    boolean mostrarEscondidos;
    final Map<String, Drawable> icones = new HashMap<>();

    int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    String chave(ResolveInfo r) { return r.activityInfo.packageName + "/" + r.activityInfo.name; }
    String nome(ResolveInfo r) { return sp.getString("nome:" + chave(r), r.loadLabel(getPackageManager()).toString()); }
    boolean escondido(ResolveInfo r) { return sp.getStringSet("escondidos", new HashSet<>()).contains(chave(r)); }

    String host() {
        String n = Settings.Global.getString(getContentResolver(), Settings.Global.DEVICE_NAME);
        if (n == null || n.isEmpty()) n = android.os.Build.MODEL;
        return n.toLowerCase(Locale.ROOT).trim().replaceAll("[^a-z0-9]+", "-");
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        sp = getSharedPreferences("arch", MODE_PRIVATE);
        Arch.aplicarTema(Arch.TEMAS[Math.min(sp.getInt("tema", 0), Arch.TEMAS.length - 1)]);
        Arch.AZUL = sp.getInt("destaque", Arch.AZUL);
        carregarFoto();
        getWindow().setBackgroundDrawable(new Drawable() {
            @Override public void draw(Canvas c) { Arch.desenharFundo(c, getBounds(), sp.getString("fundo", "montanhas"), fotoFundo); }
            @Override public void setAlpha(int a) {}
            @Override public void setColorFilter(ColorFilter f) {}
            @Override public int getOpacity() { return PixelFormat.OPAQUE; }
        });
        getWindow().setStatusBarColor(0);
        getWindow().setNavigationBarColor(Arch.CRUST);

        tela = new FrameLayout(this);
        arch = new Arch(this);
        tela.addView(arch);
        tela.addView(montarGaveta());
        setContentView(tela);

        gestos = new GestureDetector(this, new GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onFling(MotionEvent e1, MotionEvent e2, float vx, float vy) {
                if (e1 == null || Math.abs(vy) < Math.abs(vx)) return false;
                if (vy < -800 && gaveta.getVisibility() != View.VISIBLE) { abrirGaveta(false); return true; }
                if (vy > 800 && gaveta.getVisibility() == View.VISIBLE && naoRolou()) { fecharGaveta(); return true; }
                return false;
            }
        });

        IntentFilter f = new IntentFilter(Intent.ACTION_PACKAGE_ADDED);
        f.addAction(Intent.ACTION_PACKAGE_REMOVED); f.addAction(Intent.ACTION_PACKAGE_CHANGED); f.addDataScheme("package");
        registerReceiver(mudouApps, f);
        carregarApps();
    }

    final BroadcastReceiver mudouApps = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) { icones.clear(); carregarApps(); }
    };

    @Override protected void onDestroy() { unregisterReceiver(mudouApps); super.onDestroy(); }

    @Override protected void onStart() { super.onStart(); hospedeiro().startListening(); }
    @Override protected void onStop() { super.onStop(); try { hospedeiro().stopListening(); } catch (RuntimeException e) { } }

    @Override protected void onResume() { super.onResume(); arch.atualizar(ordemDeUso()); }

    @Override public boolean dispatchTouchEvent(MotionEvent e) {
        gestos.onTouchEvent(e);
        return super.dispatchTouchEvent(e);
    }

    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); fecharGaveta(); }  // botão home fecha a gaveta

    @Override public void onBackPressed() { if (gaveta.getVisibility() == View.VISIBLE) fecharGaveta(); }

    // ---------- apps ----------
    void carregarApps() {
        Intent i = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> l = getPackageManager().queryIntentActivities(i, 0);
        l.removeIf(r -> r.activityInfo.packageName.equals(getPackageName()));
        l.sort((x, y) -> nome(x).compareToIgnoreCase(nome(y)));
        todos = l;
        filtrar();
        if (arch != null) arch.atualizar(ordemDeUso());
    }

    /** fixados primeiro, depois os mais usados nos últimos 7 dias, depois o resto */
    List<ResolveInfo> ordemDeUso() {
        Map<String, Long> tempo = new HashMap<>();
        try {
            long agora = System.currentTimeMillis();
            for (Map.Entry<String, android.app.usage.UsageStats> e : ((android.app.usage.UsageStatsManager) getSystemService(USAGE_STATS_SERVICE))
                    .queryAndAggregateUsageStats(agora - 86_400_000L * 7, agora).entrySet())
                tempo.put(e.getKey(), e.getValue().getTotalTimeInForeground());
        } catch (RuntimeException semPermissao) { /* sem "acesso ao uso": fica em ordem alfabética */ }
        List<String> fixos = new ArrayList<>(List.of(sp.getString("fixos", "").split("\n")));
        List<ResolveInfo> l = new ArrayList<>();
        for (ResolveInfo r : todos) if (!escondido(r)) l.add(r);
        l.sort((x, y) -> {
            int fx = fixos.indexOf(chave(x)), fy = fixos.indexOf(chave(y));
            if (fx >= 0 || fy >= 0) return fx < 0 ? 1 : fy < 0 ? -1 : fx - fy;
            return Long.compare(tempo.getOrDefault(y.activityInfo.packageName, 0L), tempo.getOrDefault(x.activityInfo.packageName, 0L));
        });
        return l;
    }

    void abrir(ResolveInfo r) {
        Intent i = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                .setComponent(new ComponentName(r.activityInfo.packageName, r.activityInfo.name))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
        abrirSeguro(i);
    }

    void abrirSeguro(Intent i) {
        try { startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); }
        catch (RuntimeException e) { android.widget.Toast.makeText(this, "não deu pra abrir", android.widget.Toast.LENGTH_SHORT).show(); }
    }

    void trocarDestaque(int cor) {
        sp.edit().putInt("destaque", cor).putBoolean("abaAparencia", true).apply();
        recreate();
    }

    void trocarTema(int i) {
        sp.edit().putInt("tema", i).remove("destaque").putBoolean("abaAparencia", true).apply();  // destaque volta pro do tema
        recreate();
    }

    /** seletor RGBA: 4 barras, prévia e campo hex #RRGGBBAA */
    void escolherRgba() {
        LinearLayout m = folha(Arch.AZUL);
        m.addView(texto("❯ cor rgba", 14, Arch.AZUL, true));
        int[] v = {android.graphics.Color.red(Arch.AZUL), android.graphics.Color.green(Arch.AZUL), android.graphics.Color.blue(Arch.AZUL), android.graphics.Color.alpha(Arch.AZUL)};
        View previa = new View(this);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(44)); lp.topMargin = dp(10); lp.bottomMargin = dp(6);
        m.addView(previa, lp);
        EditText hex = new EditText(this);
        hex.setSingleLine(true); hex.setTextColor(Arch.TEXTO); hex.setTypeface(android.graphics.Typeface.MONOSPACE); hex.setTextSize(13);
        hex.setBackground(Arch.cartao(Arch.MANTLE, Arch.SURF0, 8, 1, this));
        hex.setPadding(dp(10), dp(6), dp(10), dp(6));
        android.widget.SeekBar[] barras = new android.widget.SeekBar[4];
        TextView[] num = new TextView[4];
        boolean[] mexendo = {false};
        Runnable mostrar = () -> {
            int c = android.graphics.Color.argb(v[3], v[0], v[1], v[2]);
            previa.setBackground(Arch.cartao(c, Arch.SURF1, 10, 1, this));
            for (int i = 0; i < 4; i++) num[i].setText(String.format(Locale.ROOT, "%3d", v[i]));
            if (!mexendo[0]) hex.setText(String.format(Locale.ROOT, "#%02X%02X%02X%02X", v[0], v[1], v[2], v[3]));
        };
        String[] nomes = {"R", "G", "B", "A"};
        int[] cores = {0xFFF38BA8, 0xFFA6E3A1, 0xFF89B4FA, Arch.SUB};
        for (int i = 0; i < 4; i++) {
            LinearLayout linha = new LinearLayout(this);
            linha.setGravity(Gravity.CENTER_VERTICAL);
            linha.addView(texto(nomes[i], 13, cores[i], true));
            barras[i] = new android.widget.SeekBar(this);
            barras[i].setMax(255);
            barras[i].setProgress(v[i]);
            barras[i].setProgressTintList(android.content.res.ColorStateList.valueOf(cores[i]));
            barras[i].setThumbTintList(android.content.res.ColorStateList.valueOf(cores[i]));
            final int k = i;
            barras[i].setOnSeekBarChangeListener(new android.widget.SeekBar.OnSeekBarChangeListener() {
                public void onProgressChanged(android.widget.SeekBar s, int p, boolean doUsuario) { if (doUsuario) { v[k] = p; mostrar.run(); } }
                public void onStartTrackingTouch(android.widget.SeekBar s) {}
                public void onStopTrackingTouch(android.widget.SeekBar s) {}
            });
            linha.addView(barras[i], new LinearLayout.LayoutParams(0, -2, 1f));
            num[i] = texto("", 12, Arch.SUB, false);
            linha.addView(num[i]);
            m.addView(linha, new LinearLayout.LayoutParams(-1, dp(40)));
        }
        hex.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            public void onTextChanged(CharSequence s, int a, int b, int c) {}
            public void afterTextChanged(Editable s) {
                String t = s.toString().trim().replace("#", "");
                if (!t.matches("[0-9a-fA-F]{6}([0-9a-fA-F]{2})?")) return;
                long n = Long.parseLong(t, 16);
                int[] novo = t.length() == 6 ? new int[]{(int) (n >> 16) & 255, (int) (n >> 8) & 255, (int) n & 255, 255}
                        : new int[]{(int) (n >> 24) & 255, (int) (n >> 16) & 255, (int) (n >> 8) & 255, (int) n & 255};
                mexendo[0] = true;
                for (int i = 0; i < 4; i++) { v[i] = novo[i]; barras[i].setProgress(v[i]); }
                mostrar.run();
                mexendo[0] = false;
            }
        });
        LinearLayout.LayoutParams lh = new LinearLayout.LayoutParams(-1, -2); lh.topMargin = dp(6);
        m.addView(hex, lh);
        mostrar.run();
        AlertDialog d = janela(m);
        // alfa 0 deixaria botões e bordas invisíveis: o mínimo é 40
        opcao(m, "❯ aplicar", "usar essa cor no launcher inteiro", Arch.VERDE, () -> { d.dismiss(); trocarDestaque(android.graphics.Color.argb(Math.max(40, v[3]), v[0], v[1], v[2])); });
        mostrar(d);
    }

    /** a "folha" das janelas do launcher: fundo do tema, borda colorida */
    LinearLayout folha(int borda) {
        LinearLayout m = new LinearLayout(this);
        m.setOrientation(LinearLayout.VERTICAL);
        m.setPadding(dp(16), dp(14), dp(16), dp(10));
        m.setBackground(Arch.cartao(Arch.BASE, borda, 16, 1.2f, this));
        return m;
    }

    AlertDialog janela(View conteudo) { return new AlertDialog.Builder(this).setView(conteudo).create(); }

    void mostrar(AlertDialog d) {
        d.show();
        d.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0));
    }

    // ---------- fundo ----------
    static final int PEDIR_FOTO = 35;
    android.graphics.Bitmap fotoFundo;
    java.io.File arquivoFoto() { return new java.io.File(getFilesDir(), "fundo.jpg"); }

    void carregarFoto() { fotoFundo = arquivoFoto().exists() ? android.graphics.BitmapFactory.decodeFile(arquivoFoto().getPath()) : null; }

    void trocarFundo(String tipo) {
        if (tipo.equals("foto")) {
            try { startActivityForResult(new Intent(Intent.ACTION_GET_CONTENT).setType("image/*"), PEDIR_FOTO); }
            catch (RuntimeException e) { android.widget.Toast.makeText(this, "sem galeria", android.widget.Toast.LENGTH_SHORT).show(); }
            return;
        }
        aplicarFundo(tipo);
    }

    /** copia a foto escolhida reduzida ao tamanho da tela (foto da câmera inteira gastaria ~50 MB de memória) */
    void salvarFoto(Uri u) {
        int tela = Math.max(getResources().getDisplayMetrics().widthPixels, getResources().getDisplayMetrics().heightPixels);
        try {
            android.graphics.BitmapFactory.Options o = new android.graphics.BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            try (java.io.InputStream in = getContentResolver().openInputStream(u)) { android.graphics.BitmapFactory.decodeStream(in, null, o); }
            o.inSampleSize = 1;
            while (Math.max(o.outWidth, o.outHeight) / (o.inSampleSize * 2) >= tela) o.inSampleSize *= 2;
            o.inJustDecodeBounds = false;
            android.graphics.Bitmap b;
            try (java.io.InputStream in = getContentResolver().openInputStream(u)) { b = android.graphics.BitmapFactory.decodeStream(in, null, o); }
            if (b == null) throw new java.io.IOException("imagem inválida");
            try (java.io.FileOutputStream out = new java.io.FileOutputStream(arquivoFoto())) { b.compress(android.graphics.Bitmap.CompressFormat.JPEG, 90, out); }
            fotoFundo = b;
            aplicarFundo("foto");
        } catch (Exception e) {
            android.widget.Toast.makeText(this, "não deu pra usar essa foto", android.widget.Toast.LENGTH_SHORT).show();
        }
    }

    void aplicarFundo(String tipo) {
        sp.edit().putString("fundo", tipo).apply();
        getWindow().getDecorView().getBackground().invalidateSelf();
    }

    // ---------- blocos e widgets ----------
    static final int PEDIR_WIDGET = 31, CONFIG_WIDGET = 32, PEDIR_PASSOS = 33, PEDIR_AGENDA = 34;

    @Override public void onRequestPermissionsResult(int pedido, String[] perms, int[] res) {
        super.onRequestPermissionsResult(pedido, perms, res);
        arch.montarBlocos();  // passos/agenda passam a funcionar sem reabrir o app
    }

    /** toque num dia do calendário: eventos do dia, criar evento, abrir a agenda nesse dia */
    void diaCalendario(int ano, int mes, int dia) {
        java.util.Calendar ini = java.util.Calendar.getInstance();
        ini.set(ano, mes, dia, 0, 0, 0); ini.set(java.util.Calendar.MILLISECOND, 0);
        long t0 = ini.getTimeInMillis(), t1 = t0 + 86_400_000L;
        LinearLayout m = folha(Arch.AZUL);
        m.addView(texto(new java.text.SimpleDateFormat("'❯ cal' EEEE, d 'de' MMMM", new Locale("pt", "BR")).format(ini.getTime()), 14, Arch.AZUL, true));
        String feriado = Feriados.doAno(ano).get(mes + "-" + dia);
        if (feriado != null) { TextView f = texto("feriado: " + feriado, 12, Arch.PESSEGO, true); f.setPadding(0, dp(6), 0, 0); m.addView(f); }
        AlertDialog d = janela(m);
        if (checkSelfPermission(android.Manifest.permission.READ_CALENDAR) == android.content.pm.PackageManager.PERMISSION_GRANTED) {
            int n = 0;
            android.net.Uri.Builder u = android.provider.CalendarContract.Instances.CONTENT_URI.buildUpon();
            android.content.ContentUris.appendId(u, t0); android.content.ContentUris.appendId(u, t1);
            try (android.database.Cursor c = getContentResolver().query(u.build(), new String[]{"title", "begin", "allDay"}, null, null, "begin")) {
                while (c != null && c.moveToNext()) {
                    String hora = c.getInt(2) == 1 ? "o dia todo" : new java.text.SimpleDateFormat("HH:mm", Locale.ROOT).format(new java.util.Date(c.getLong(1)));
                    TextView e = texto("• " + hora + "  " + c.getString(0), 12, Arch.TEXTO, false);
                    e.setPadding(0, dp(6), 0, 0);
                    m.addView(e); n++;
                }
            } catch (RuntimeException semAgenda) { /* celular sem provedor de agenda */ }
            if (n == 0) { TextView e = texto("nenhum evento", 11, Arch.SUB, false); e.setPadding(0, dp(6), 0, 0); m.addView(e); }
        } else opcao(m, "❯ ver eventos", "permitir ler a agenda", Arch.LILAS, () -> { d.dismiss(); requestPermissions(new String[]{android.Manifest.permission.READ_CALENDAR}, PEDIR_AGENDA); });
        opcao(m, "❯ + evento neste dia", "abre a agenda já com a data", Arch.VERDE, () -> {
            d.dismiss();
            abrirSeguro(new Intent(Intent.ACTION_INSERT, android.provider.CalendarContract.Events.CONTENT_URI)
                    .putExtra(android.provider.CalendarContract.EXTRA_EVENT_BEGIN_TIME, t0 + 9 * 3_600_000L)
                    .putExtra(android.provider.CalendarContract.EXTRA_EVENT_END_TIME, t0 + 10 * 3_600_000L));
        });
        opcao(m, "❯ abrir agenda", "nesse dia", Arch.PESSEGO, () -> {
            d.dismiss();
            abrirSeguro(new Intent(Intent.ACTION_VIEW, Uri.parse("content://com.android.calendar/time/" + (t0 + 9 * 3_600_000L))));
        });
        mostrar(d);
    }

    android.appwidget.AppWidgetHost hostW;
    /** uma view por widget, reaproveitada: recriar a cada mudança no editor fazia o widget piscar e recarregar */
    final Map<Integer, View> widgetsVistos = new HashMap<>();

    void apagarWidget(int id) { widgetsVistos.remove(id); hospedeiro().deleteAppWidgetId(id); }
    int widgetPendente = -1;

    android.appwidget.AppWidgetHost hospedeiro() { if (hostW == null) hostW = new android.appwidget.AppWidgetHost(this, 2026); return hostW; }
    android.appwidget.AppWidgetManager awm() { return android.appwidget.AppWidgetManager.getInstance(this); }

    List<String> blocos() {
        List<String> l = new ArrayList<>(List.of(sp.getString("blocos", Arch.BLOCOS_PADRAO).split(",")));
        l.remove("");
        return l;
    }
    void salvarBlocos(List<String> l) { sp.edit().putString("blocos", String.join(",", l)).apply(); }

    /** widget do Android dentro de um cartão do tema; null se foi desinstalado */
    View widget(int id) {
        android.appwidget.AppWidgetProviderInfo info = awm().getAppWidgetInfo(id);
        if (info == null) return null;
        View pronto = widgetsVistos.get(id);
        if (pronto != null) return pronto;
        android.appwidget.AppWidgetHostView v = hospedeiro().createView(getApplicationContext(), id, info);
        v.setPadding(dp(6), dp(6), dp(6), dp(6));
        FrameLayout f = new FrameLayout(this) {
            // o widget fica com todos os toques; aqui o segurar é interceptado para abrir o menu do widget
            final Runnable segurou = () -> { pegou = true; menuWidget(id); };
            boolean pegou; float x0, y0;
            @Override public boolean onInterceptTouchEvent(MotionEvent e) {
                switch (e.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN: pegou = false; x0 = e.getX(); y0 = e.getY(); postDelayed(segurou, android.view.ViewConfiguration.getLongPressTimeout()); break;
                    case MotionEvent.ACTION_MOVE: if (Math.hypot(e.getX() - x0, e.getY() - y0) > dp(10)) removeCallbacks(segurou); break;
                    case MotionEvent.ACTION_UP: case MotionEvent.ACTION_CANCEL: removeCallbacks(segurou); break;
                }
                return pegou;
            }
            @Override public boolean onTouchEvent(MotionEvent e) { return pegou; }
        };
        f.setBackground(Arch.cartao(0xE6181825, Arch.SURF0, 14, 1, this));
        f.setClipToOutline(true);
        f.addView(v, new FrameLayout.LayoutParams(-1, -1));
        widgetsVistos.put(id, f);
        return f;
    }

    void menuWidget(int id) {
        arch.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS);
        LinearLayout m = folha(Arch.AZUL);
        m.addView(texto(nomeBloco("w:" + id), 14, Arch.TEXTO, true));
        AlertDialog d = janela(m);
        opcao(m, "❯ rm widget", "tira da tela", Arch.VERMELHO, () -> {
            List<String> l = blocos(); l.remove("w:" + id); salvarBlocos(l);
            apagarWidget(id);
            d.dismiss(); arch.montarBlocos();
        });
        opcao(m, "❯ editar tela", "ligar, desligar e reordenar blocos", Arch.AZUL, () -> { d.dismiss(); editarTela(); });
        mostrar(d);
    }

    int alturaWidget(int id) {
        android.appwidget.AppWidgetProviderInfo info = awm().getAppWidgetInfo(id);
        return Math.max(info == null ? 0 : info.minHeight, dp(90));
    }

    String nomeBloco(String id) {
        for (String[] b : Arch.BLOCOS) if (b[0].equals(id)) return b[1];
        if (id.startsWith("w:")) {
            android.appwidget.AppWidgetProviderInfo i = awm().getAppWidgetInfo(Integer.parseInt(id.substring(2)));
            return "widget: " + (i == null ? "?" : i.loadLabel(getPackageManager()));
        }
        return id;
    }

    /** segurar num espaço vazio: aba "aparência" (tema, cor, fundo) e aba "blocos" (liga/desliga, tamanho, ordem, widgets) */
    void editarTela() {
        arch.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS);
        LinearLayout m = folha(Arch.AZUL);
        m.addView(texto("❯ editar tela", 15, Arch.AZUL, true));
        LinearLayout abas = new LinearLayout(this);
        LinearLayout.LayoutParams la = new LinearLayout.LayoutParams(-1, -2); la.topMargin = dp(10);
        m.addView(abas, la);
        LinearLayout aparencia = new LinearLayout(this); aparencia.setOrientation(LinearLayout.VERTICAL);
        LinearLayout blocosAba = new LinearLayout(this); blocosAba.setOrientation(LinearLayout.VERTICAL);
        m.addView(aparencia); m.addView(blocosAba);
        android.widget.ScrollView rol = new android.widget.ScrollView(this);
        rol.addView(m);
        AlertDialog d = janela(rol);
        d.setOnDismissListener(x -> arch.montarBlocos());

        TextView[] botoesAba = new TextView[2];
        Runnable[] trocarAba = new Runnable[1];
        String[] nomesAba = {"aparência", "blocos"};
        for (int i = 0; i < 2; i++) {
            final int k = i;
            botoesAba[i] = texto(nomesAba[i], 12.5f, Arch.TEXTO, true);
            botoesAba[i].setGravity(Gravity.CENTER);
            botoesAba[i].setPadding(0, dp(8), 0, dp(8));
            botoesAba[i].setOnClickListener(v -> { sp.edit().putBoolean("abaAparencia", k == 0).apply(); trocarAba[0].run(); });
            LinearLayout.LayoutParams lb = new LinearLayout.LayoutParams(0, -2, 1f); if (i == 0) lb.rightMargin = dp(6);
            abas.addView(botoesAba[i], lb);
        }
        trocarAba[0] = () -> {
            boolean ap = sp.getBoolean("abaAparencia", true);
            aparencia.setVisibility(ap ? View.VISIBLE : View.GONE);
            blocosAba.setVisibility(ap ? View.GONE : View.VISIBLE);
            for (int i = 0; i < 2; i++) {
                boolean sel = (i == 0) == ap;
                botoesAba[i].setTextColor(sel ? Arch.CRUST : Arch.SUB);
                botoesAba[i].setBackground(Arch.cartao(sel ? Arch.AZUL : Arch.MANTLE, Arch.SURF0, 8, 1, this));
            }
        };

        // ----- aba aparência -----
        aparencia.addView(secao("❯ tema"));
        int temaAtual = sp.getInt("tema", 0);
        LinearLayout linhaT = null;
        for (int i = 0; i < Arch.TEMAS.length; i++) {
            if (i % 3 == 0) { linhaT = new LinearLayout(this); aparencia.addView(linhaT); }
            final int k = i;
            int[] t = Arch.TEMAS[i];
            TextView b = chip(Arch.TEMAS_NOMES[i], i == temaAtual, () -> { d.dismiss(); trocarTema(k); });
            b.setTextColor(i == temaAtual ? t[2] : t[6]);
            b.setBackground(Arch.cartao(i == temaAtual ? t[8] : t[0], t[8], 8, 1.2f, this));  // cada chip mostra as cores do tema
            linhaT.addView(b, chipLp());
        }
        if (Arch.TEMAS.length % 3 != 0) for (int i = Arch.TEMAS.length % 3; i < 3; i++) linhaT.addView(new View(this), chipLp());

        TextView tCor = secao("❯ cor   (toque aqui pra rgba)");
        tCor.setOnClickListener(v -> { d.dismiss(); escolherRgba(); });
        aparencia.addView(tCor);
        LinearLayout cores = new LinearLayout(this);
        for (int c : Arch.PALETA) {
            View q = new View(this);
            q.setBackground(Arch.cartao(c, c == Arch.AZUL ? Arch.TEXTO : 0, 6, 2, this));
            q.setOnClickListener(v -> { d.dismiss(); trocarDestaque(c); });
            LinearLayout.LayoutParams lq = new LinearLayout.LayoutParams(0, dp(28), 1f); lq.rightMargin = dp(5);
            cores.addView(q, lq);
        }
        TextView rgba = texto("rgba", 10.5f, Arch.AZUL, true);
        rgba.setGravity(Gravity.CENTER);
        rgba.setBackground(Arch.cartao(Arch.MANTLE, Arch.AZUL, 6, 1.2f, this));
        rgba.setOnClickListener(v -> { d.dismiss(); escolherRgba(); });
        cores.addView(rgba, new LinearLayout.LayoutParams(dp(44), dp(28)));
        aparencia.addView(cores);

        aparencia.addView(secao("❯ fundo"));
        LinearLayout fundos = new LinearLayout(this);
        String atual = sp.getString("fundo", "montanhas");
        for (String[] f : Arch.FUNDOS) fundos.addView(chip(f[1], f[0].equals(atual), () -> { d.dismiss(); trocarFundo(f[0]); }), chipLp());
        aparencia.addView(fundos);

        // ----- aba blocos -----
        TextView ajuda = texto("nome liga/desliga · ▭/½/⅓ largura · ↕ altura (A auto, P, M, G, T tela) · ▲▼ ordem", 10.5f, Arch.SUB, false);
        ajuda.setPadding(0, dp(10), 0, 0);
        blocosAba.addView(ajuda);
        TextView aviso = texto("", 11, Arch.AMARELO, true);
        blocosAba.addView(aviso);
        LinearLayout lista = new LinearLayout(this); lista.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams ll = new LinearLayout.LayoutParams(-1, -2); ll.topMargin = dp(8);
        blocosAba.addView(lista, ll);
        Runnable[] desenhar = new Runnable[1];
        desenhar[0] = () -> {
            lista.removeAllViews();
            arch.montarBlocos();
            boolean cabe = arch.cabe();
            aviso.setText(cabe ? "" : "⚠ passou da tela: desligue ou diminua um bloco");
            aviso.setPadding(0, cabe ? 0 : dp(6), 0, 0);
            List<String> ativos = blocos();
            List<String> todosIds = new ArrayList<>(ativos);
            for (String[] b : Arch.BLOCOS) if (!todosIds.contains(b[0])) todosIds.add(b[0]);
            for (String id : todosIds) {
                boolean on = ativos.contains(id);
                LinearLayout linha = new LinearLayout(this);
                linha.setGravity(Gravity.CENTER_VERTICAL);
                linha.setPadding(0, dp(4), 0, dp(4));
                TextView n = texto((on ? "[x] " : "[ ] ") + nomeBloco(id), 13, on ? Arch.TEXTO : Arch.OVERLAY, on);
                n.setPadding(0, dp(8), 0, dp(8));
                n.setOnClickListener(v -> {
                    List<String> l = blocos();
                    if (l.contains(id)) {
                        l.remove(id);
                        if (id.startsWith("w:")) apagarWidget(Integer.parseInt(id.substring(2)));  // widget tirado é apagado
                        salvarBlocos(l);
                    } else { l.add(id); List<String> f = l; caber(() -> salvarBlocos(f)); }
                    desenhar[0].run();
                });
                linha.addView(n, new LinearLayout.LayoutParams(0, -2, 1f));
                if (on) {
                    String larg = arch.largDe(id), alt = sp.getString("alt:" + id, "A");
                    linha.addView(botaozinho(larg.equals("1") ? "▭" : larg, () -> {
                        String prox = larg.equals("1") ? "½" : larg.equals("½") ? "⅓" : "1";
                        caber(() -> sp.edit().putString("larg:" + id, prox).apply()); desenhar[0].run();
                    }));
                    linha.addView(botaozinho("↕" + alt, () -> {
                        String ordem = "APMGT";
                        caber(() -> sp.edit().putString("alt:" + id, String.valueOf(ordem.charAt((ordem.indexOf(alt) + 1) % ordem.length()))).apply());
                        desenhar[0].run();
                    }));
                    for (int dir : new int[]{-1, 1}) linha.addView(botaozinho(dir < 0 ? "▲" : "▼", () -> {
                        List<String> l = blocos(); int i = l.indexOf(id), j = i + dir;
                        if (j < 0 || j >= l.size()) return;
                        l.set(i, l.get(j)); l.set(j, id); caber(() -> salvarBlocos(l)); desenhar[0].run();
                    }));
                }
                lista.addView(linha);
            }
        };
        desenhar[0].run();
        opcao(blocosAba, "❯ + widget do Android", "relógio, clima, notas, música...", Arch.VERDE, () -> { d.dismiss(); escolherWidget(); });

        opcao(m, "❯ trocar de launcher", "escolher outra tela inicial", Arch.PESSEGO, () -> { d.dismiss(); abrirSeguro(new Intent(Settings.ACTION_HOME_SETTINGS)); });
        opcao(m, "❯ ajustes do Android", "configurações do celular", Arch.CIANO, () -> { d.dismiss(); abrirSeguro(new Intent(Settings.ACTION_SETTINGS)); });
        trocarAba[0].run();
        mostrar(d);
    }

    TextView secao(String s) { TextView t = texto(s, 12, Arch.AZUL, true); t.setPadding(0, dp(14), 0, dp(6)); return t; }

    TextView chip(String s, boolean sel, Runnable acao) {
        TextView b = texto(s, 11, sel ? Arch.CRUST : Arch.TEXTO, sel);
        b.setGravity(Gravity.CENTER);
        b.setSingleLine(true);
        b.setPadding(dp(2), dp(9), dp(2), dp(9));
        b.setBackground(Arch.cartao(sel ? Arch.AZUL : Arch.MANTLE, Arch.SURF0, 8, 1, this));
        b.setOnClickListener(v -> acao.run());
        return b;
    }

    LinearLayout.LayoutParams chipLp() { LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(0, -2, 1f); l.setMargins(0, 0, dp(6), dp(6)); return l; }

    /** aplica a mudança só se os blocos continuarem cabendo na tela (sem rolagem); senão desfaz e avisa */
    boolean caber(Runnable mudanca) {
        Map<String, ?> antes = new HashMap<>(sp.getAll());
        int alturaAntes = arch.alturaBlocos();
        mudanca.run();
        arch.montarBlocos();
        // se já não cabia, aceita só o que não aumenta a altura (deixa arrumar aos poucos sem piorar)
        if (arch.cabe() || arch.alturaBlocos() <= alturaAntes) return true;
        SharedPreferences.Editor e = sp.edit();
        for (String k : sp.getAll().keySet()) if (k.equals("blocos") || k.startsWith("larg:") || k.startsWith("alt:")) e.remove(k);
        for (Map.Entry<String, ?> k : antes.entrySet())
            if (k.getKey().equals("blocos") || k.getKey().startsWith("larg:") || k.getKey().startsWith("alt:")) e.putString(k.getKey(), (String) k.getValue());
        e.apply();
        arch.montarBlocos();
        android.widget.Toast.makeText(this, "não cabe na tela: desligue ou diminua outro bloco", android.widget.Toast.LENGTH_SHORT).show();
        return false;
    }

    View botaozinho(String s, Runnable acao) {
        TextView b = texto(s, 12, Arch.AZUL, true);
        b.setGravity(Gravity.CENTER);
        b.setBackground(Arch.cartao(Arch.MANTLE, Arch.SURF0, 8, 1, this));
        b.setOnClickListener(v -> acao.run());
        LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(dp(38), dp(32)); l.leftMargin = dp(4);
        b.setLayoutParams(l);
        return b;
    }

    /** lista própria e compacta, com busca: o seletor de widgets do sistema (ACTION_APPWIDGET_PICK) fecha sozinho no MIUI */
    void escolherWidget() {
        List<android.appwidget.AppWidgetProviderInfo> ws = awm().getInstalledProviders();
        android.content.pm.PackageManager pm = getPackageManager();
        Map<String, String> app = new HashMap<>();
        for (android.appwidget.AppWidgetProviderInfo w : ws) {
            String p = w.provider.getPackageName();
            if (!app.containsKey(p))
                try { app.put(p, pm.getApplicationLabel(pm.getApplicationInfo(p, 0)).toString()); } catch (Exception e) { app.put(p, p); }
        }
        ws.sort((x, y) -> {  // agrupado por app, depois pelo nome do widget
            int c = app.get(x.provider.getPackageName()).compareToIgnoreCase(app.get(y.provider.getPackageName()));
            return c != 0 ? c : x.loadLabel(pm).compareToIgnoreCase(y.loadLabel(pm));
        });
        LinearLayout m = folha(Arch.VERDE);
        m.addView(texto("❯ ls widgets/  (" + ws.size() + ")", 14, Arch.VERDE, true));
        EditText filtro = new EditText(this);
        filtro.setSingleLine(true);
        filtro.setHint("❯ filtrar");
        filtro.setHintTextColor(Arch.OVERLAY); filtro.setTextColor(Arch.TEXTO); filtro.setTextSize(12);
        filtro.setTypeface(android.graphics.Typeface.MONOSPACE);
        filtro.setBackground(Arch.cartao(Arch.MANTLE, Arch.SURF0, 10, 1, this));
        filtro.setPadding(dp(10), dp(7), dp(10), dp(7));
        LinearLayout.LayoutParams lf = new LinearLayout.LayoutParams(-1, -2); lf.topMargin = dp(8); lf.bottomMargin = dp(4);
        m.addView(filtro, lf);
        LinearLayout lista = new LinearLayout(this); lista.setOrientation(LinearLayout.VERTICAL);
        android.widget.ScrollView rol = new android.widget.ScrollView(this);
        rol.addView(lista);
        m.addView(rol, new LinearLayout.LayoutParams(-1, Math.round(getResources().getDisplayMetrics().heightPixels * 0.55f)));
        AlertDialog d = janela(m);
        Runnable preencher = () -> {
            lista.removeAllViews();
            String q = filtro.getText().toString().trim().toLowerCase(Locale.ROOT);
            String grupo = null;
            for (android.appwidget.AppWidgetProviderInfo w : ws) {
                String nomeApp = app.get(w.provider.getPackageName()), nome = w.loadLabel(pm);
                if (!q.isEmpty() && !(nome + " " + nomeApp).toLowerCase(Locale.ROOT).contains(q)) continue;
                if (!nomeApp.equals(grupo)) {  // cabeçalho do app
                    grupo = nomeApp;
                    TextView g = texto(nomeApp, 10.5f, Arch.AZUL, true);
                    g.setPadding(0, dp(8), 0, dp(2));
                    lista.addView(g);
                }
                int col = Math.max(1, (w.minWidth + dp(30)) / dp(70)), lin = Math.max(1, (w.minHeight + dp(30)) / dp(70));
                TextView l = texto("  " + nome + "  " + col + "×" + lin, 12, Arch.TEXTO, false);
                l.setSingleLine(true); l.setEllipsize(android.text.TextUtils.TruncateAt.END);
                l.setPadding(0, dp(6), 0, dp(6));
                l.setOnClickListener(v -> { d.dismiss(); usarWidget(w); });
                lista.addView(l);
            }
        };
        filtro.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            public void onTextChanged(CharSequence s, int a, int b, int c) {}
            public void afterTextChanged(Editable s) { preencher.run(); }
        });
        preencher.run();
        mostrar(d);
    }

    void usarWidget(android.appwidget.AppWidgetProviderInfo w) {
        int id = hospedeiro().allocateAppWidgetId();
        widgetPendente = id;
        if (awm().bindAppWidgetIdIfAllowed(id, w.provider)) configurarWidget(id);
        else startActivityForResult(new Intent(android.appwidget.AppWidgetManager.ACTION_APPWIDGET_BIND)
                .putExtra(android.appwidget.AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                .putExtra(android.appwidget.AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, w.provider), PEDIR_WIDGET);  // o Android pergunta ao usuário
    }

    void configurarWidget(int id) {
        android.appwidget.AppWidgetProviderInfo info = awm().getAppWidgetInfo(id);
        if (info != null && info.configure != null) {
            try { hospedeiro().startAppWidgetConfigureActivityForResult(this, id, 0, CONFIG_WIDGET, null); return; }
            catch (RuntimeException e) { /* sem tela de configuração acessível: usa assim mesmo */ }
        }
        widgetPronto(id);
    }

    void widgetPronto(int id) {
        widgetPendente = -1;
        List<String> l = blocos(); l.add(0, "w:" + id);
        if (!caber(() -> salvarBlocos(l))) apagarWidget(id);
        arch.montarBlocos();
    }

    @Override protected void onActivityResult(int pedido, int resultado, Intent dados) {
        super.onActivityResult(pedido, resultado, dados);
        if (pedido == PEDIR_FOTO) { if (resultado == RESULT_OK && dados != null && dados.getData() != null) salvarFoto(dados.getData()); return; }
        if (pedido != PEDIR_WIDGET && pedido != CONFIG_WIDGET) return;
        int id = widgetPendente;
        if (id < 0) return;
        if (resultado != RESULT_OK) { apagarWidget(id); widgetPendente = -1; return; }
        if (pedido == PEDIR_WIDGET) configurarWidget(id); else widgetPronto(id);
    }

    // ---------- música e voz ----------
    boolean temOuvinte() {
        String s = Settings.Secure.getString(getContentResolver(), "enabled_notification_listeners");
        return s != null && s.contains(getPackageName());
    }

    void tecla(int codigo) {
        android.media.AudioManager am = (android.media.AudioManager) getSystemService(AUDIO_SERVICE);
        am.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, codigo));
        am.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, codigo));
    }

    /** abre o assistente do celular (Google, Gemini...); sem assistente, pesquisa por voz */
    void ouvir() {
        try { startActivity(new Intent(Intent.ACTION_VOICE_COMMAND).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); }
        catch (RuntimeException e) { abrirSeguro(new Intent(android.speech.RecognizerIntent.ACTION_WEB_SEARCH)); }
    }

    // ---------- gaveta ----------
    View montarGaveta() {
        gaveta = new LinearLayout(this);
        gaveta.setOrientation(LinearLayout.VERTICAL);
        gaveta.setBackgroundColor(Arch.CRUST);
        gaveta.setFitsSystemWindows(true);
        gaveta.setPadding(dp(14), dp(10), dp(14), 0);
        gaveta.setVisibility(View.GONE);

        LinearLayout topo = new LinearLayout(this);
        topo.setGravity(Gravity.CENTER_VERTICAL);
        titulo = texto("", 13, Arch.VERDE, true);
        topo.addView(titulo, new LinearLayout.LayoutParams(0, -2, 1f));
        TextView ls = texto("ls -a", 12, Arch.SUB, false);
        ls.setPadding(dp(10), dp(6), dp(10), dp(6));
        ls.setBackground(Arch.cartao(Arch.MANTLE, Arch.SURF0, 8, 1, this));
        ls.setOnClickListener(v -> { mostrarEscondidos = !mostrarEscondidos; ls.setTextColor(mostrarEscondidos ? Arch.AMARELO : Arch.SUB); filtrar(); });
        topo.addView(ls);
        gaveta.addView(topo);

        busca = new EditText(this);
        busca.setSingleLine(true);
        busca.setHint("❯ buscar app");
        busca.setHintTextColor(Arch.OVERLAY);
        busca.setTextColor(Arch.TEXTO);
        busca.setTextSize(14);
        busca.setTypeface(android.graphics.Typeface.MONOSPACE);
        busca.setBackground(Arch.cartao(Arch.MANTLE, Arch.AZUL, 12, 1.2f, this));
        busca.setPadding(dp(12), dp(10), dp(12), dp(10));
        busca.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            public void onTextChanged(CharSequence s, int a, int b, int c) {}
            public void afterTextChanged(Editable s) { filtrar(); }
        });
        busca.setOnEditorActionListener((v, acao, ev) -> { if (!visiveis.isEmpty()) abrir(visiveis.get(0)); return true; });
        LinearLayout.LayoutParams lb = new LinearLayout.LayoutParams(-1, -2); lb.topMargin = dp(10);
        gaveta.addView(busca, lb);

        GridView grade = new GridView(this);
        grade.setNumColumns(4);
        grade.setVerticalSpacing(dp(14));
        grade.setPadding(0, dp(14), 0, dp(14));
        grade.setClipToPadding(false);
        grade.setSelector(new android.graphics.drawable.ColorDrawable(0));
        adaptador = new BaseAdapter() {
            public int getCount() { return visiveis.size(); }
            public Object getItem(int p) { return visiveis.get(p); }
            public long getItemId(int p) { return p; }
            public View getView(int p, View v, ViewGroup pai) {
                ResolveInfo r = visiveis.get(p);
                LinearLayout item = (LinearLayout) v;
                if (item == null) {
                    item = new LinearLayout(Main.this);
                    item.setOrientation(LinearLayout.VERTICAL);
                    item.setGravity(Gravity.CENTER_HORIZONTAL);
                    ImageView ic = new ImageView(Main.this);
                    ic.setPadding(dp(9), dp(9), dp(9), dp(9));
                    ic.setBackground(Arch.cartao(Arch.MANTLE, Arch.SURF0, 14, 1, Main.this));
                    item.addView(ic, new LinearLayout.LayoutParams(dp(54), dp(54)));
                    TextView n = texto("", 10, Arch.SUB, false);
                    n.setGravity(Gravity.CENTER); n.setSingleLine(true); n.setEllipsize(android.text.TextUtils.TruncateAt.END);
                    LinearLayout.LayoutParams ln = new LinearLayout.LayoutParams(-1, -2); ln.topMargin = dp(5);
                    item.addView(n, ln);
                }
                ((ImageView) item.getChildAt(0)).setImageDrawable(icone(r));
                item.getChildAt(0).setAlpha(escondido(r) ? 0.4f : 1f);
                ((TextView) item.getChildAt(1)).setText(Arch.curto(nome(r), 11));
                item.setOnClickListener(x -> abrir(r));
                item.setOnLongClickListener(x -> { menuApp(x, r); return true; });
                return item;
            }
        };
        grade.setAdapter(adaptador);
        gaveta.addView(grade, new LinearLayout.LayoutParams(-1, 0, 1f));
        return gaveta;
    }

    GridView grade() { return (GridView) gaveta.getChildAt(2); }
    boolean naoRolou() { GridView g = grade(); return g.getChildCount() == 0 || (g.getFirstVisiblePosition() == 0 && g.getChildAt(0).getTop() >= g.getPaddingTop()); }

    Drawable icone(ResolveInfo r) {
        Drawable d = icones.get(chave(r));
        if (d == null) { d = r.loadIcon(getPackageManager()); icones.put(chave(r), d); }
        return d;
    }

    void filtrar() {
        String q = busca == null ? "" : busca.getText().toString().trim().toLowerCase(Locale.ROOT);
        visiveis.clear();
        for (ResolveInfo r : todos)
            if ((mostrarEscondidos || !escondido(r)) && (q.isEmpty() || nome(r).toLowerCase(Locale.ROOT).contains(q))) visiveis.add(r);
        if (titulo != null) titulo.setText("❯ ls /apps  (" + visiveis.size() + ")");
        if (adaptador != null) adaptador.notifyDataSetChanged();
    }

    void abrirGaveta(boolean digitar) {
        gaveta.setVisibility(View.VISIBLE);
        gaveta.setAlpha(0); gaveta.setTranslationY(dp(40));
        gaveta.animate().alpha(1).translationY(0).setDuration(180).start();
        arch.animate().alpha(0).setDuration(150).withEndAction(() -> arch.setVisibility(View.INVISIBLE)).start();
        if (digitar) {
            busca.requestFocus();
            busca.postDelayed(() -> ((InputMethodManager) getSystemService(INPUT_METHOD_SERVICE)).showSoftInput(busca, 0), 150);
        }
    }

    void fecharGaveta() {
        if (gaveta.getVisibility() != View.VISIBLE) return;
        ((InputMethodManager) getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(busca.getWindowToken(), 0);
        busca.setText("");
        busca.clearFocus();
        gaveta.animate().alpha(0).translationY(dp(40)).setDuration(150).withEndAction(() -> gaveta.setVisibility(View.GONE)).start();
        arch.setVisibility(View.VISIBLE);
        arch.animate().alpha(1).setDuration(180).start();
    }

    // ---------- menu de segurar app ----------
    void menuApp(View origem, ResolveInfo r) {
        origem.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS);
        boolean sistema = (r.activityInfo.applicationInfo.flags & ApplicationInfo.FLAG_SYSTEM) != 0;
        List<String> fixos = new ArrayList<>(List.of(sp.getString("fixos", "").split("\n")));
        fixos.remove("");
        boolean fixado = fixos.contains(chave(r));

        LinearLayout m = folha(Arch.AZUL);
        LinearLayout cab = new LinearLayout(this);
        cab.setGravity(Gravity.CENTER_VERTICAL);
        ImageView ic = new ImageView(this); ic.setImageDrawable(icone(r));
        cab.addView(ic, new LinearLayout.LayoutParams(dp(36), dp(36)));
        LinearLayout nomes = new LinearLayout(this); nomes.setOrientation(LinearLayout.VERTICAL); nomes.setPadding(dp(10), 0, 0, 0);
        nomes.addView(texto(nome(r), 14, Arch.TEXTO, true));
        nomes.addView(texto(r.activityInfo.packageName, 10, Arch.OVERLAY, false));
        cab.addView(nomes);
        m.addView(cab);

        AlertDialog d = janela(m);
        opcao(m, fixado ? "❯ desafixar --dock" : "❯ fixar --dock", fixado ? "sai do dock" : "vai pro começo do dock", Arch.AZUL, () -> {
            if (fixado) fixos.remove(chave(r)); else fixos.add(0, chave(r));
            sp.edit().putString("fixos", String.join("\n", fixos)).apply();
            arch.atualizar(ordemDeUso()); d.dismiss();
        });
        boolean esc = escondido(r);
        opcao(m, esc ? "❯ mostrar" : "❯ esconder", esc ? "volta pra lista" : "some da lista (ls -a mostra)", Arch.LILAS, () -> {
            Set<String> s = new HashSet<>(sp.getStringSet("escondidos", new HashSet<>()));
            if (esc) s.remove(chave(r)); else s.add(chave(r));
            sp.edit().putStringSet("escondidos", s).apply();
            filtrar(); arch.atualizar(ordemDeUso()); d.dismiss();
        });
        opcao(m, "❯ renomear", "muda o nome só aqui no launcher", Arch.PESSEGO, () -> { d.dismiss(); renomear(r); });
        if (!sistema) opcao(m, "❯ rm " + Arch.curto(nome(r), 18), "desinstalar (o Android confirma)", Arch.VERMELHO, () -> {
            d.dismiss();
            abrirSeguro(new Intent(Intent.ACTION_DELETE, Uri.parse("package:" + r.activityInfo.packageName)));
        });
        opcao(m, "❯ info", "informações do app no Android", Arch.CIANO, () -> {
            d.dismiss();
            abrirSeguro(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + r.activityInfo.packageName)));
        });
        mostrar(d);
    }

    void opcao(LinearLayout m, CharSequence cmd, String sub, int cor, Runnable acao) {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(dp(4), dp(10), dp(4), dp(10));
        l.addView(texto(cmd.toString(), 14, cor, true));
        l.addView(texto(sub, 11, Arch.SUB, false));
        l.setOnClickListener(v -> acao.run());
        m.addView(l);
    }

    void renomear(ResolveInfo r) {
        EditText e = new EditText(this);
        e.setText(nome(r)); e.setSelectAllOnFocus(true);
        e.setTextColor(Arch.TEXTO); e.setTypeface(android.graphics.Typeface.MONOSPACE);
        new AlertDialog.Builder(this).setTitle("❯ renomear").setView(e)
                .setPositiveButton("ok", (x, y) -> {
                    String n = e.getText().toString().trim();
                    if (n.isEmpty()) sp.edit().remove("nome:" + chave(r)).apply(); else sp.edit().putString("nome:" + chave(r), n).apply();
                    carregarApps();
                })
                .setNegativeButton("cancelar", null).show();
    }

    TextView texto(String s, float sp, int cor, boolean negrito) {
        TextView t = new TextView(this);
        t.setText(s); t.setTextSize(sp); t.setTextColor(cor);
        t.setTypeface(android.graphics.Typeface.create(android.graphics.Typeface.MONOSPACE, negrito ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL));
        return t;
    }
}
