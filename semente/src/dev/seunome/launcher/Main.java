package dev.seunome.launcher;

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
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.GestureDetector;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.InputMethodManager;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridView;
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

/**
 * A base que todo launcher precisa: lista de apps, gaveta, menu de segurar app e gestos.
 * O visual da tela inicial fica em Tela.java; as cores em Cores.java.
 */
public class Main extends Activity {
    List<ResolveInfo> todos = new ArrayList<>();
    final List<ResolveInfo> visiveis = new ArrayList<>();
    final Map<String, Drawable> icones = new HashMap<>();
    SharedPreferences sp;
    Tela tela;
    LinearLayout gaveta;
    EditText busca;
    TextView titulo;
    GridView grade;
    BaseAdapter adaptador;
    GestureDetector gestos;
    boolean mostrarEscondidos;

    int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }
    String chave(ResolveInfo r) { return r.activityInfo.packageName + "/" + r.activityInfo.name; }
    String nome(ResolveInfo r) { return sp.getString("nome:" + chave(r), r.loadLabel(getPackageManager()).toString()); }
    boolean escondido(ResolveInfo r) { return sp.getStringSet("escondidos", new HashSet<>()).contains(chave(r)); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        sp = getSharedPreferences("launcher", MODE_PRIVATE);
        getWindow().setStatusBarColor(0);
        aplicarFundo();

        raiz = new FrameLayout(this);
        tela = new Tela(this);
        raiz.addView(tela);
        raiz.addView(montarGaveta());
        setContentView(raiz);

        // deslizar pra cima abre a gaveta; pra baixo (com a lista no topo) fecha
        gestos = new GestureDetector(this, new GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onFling(MotionEvent e1, MotionEvent e2, float vx, float vy) {
                if (e1 == null || tela.gestoUsado) return false;
                if (Math.abs(vx) > Math.abs(vy) * 1.5f && Math.abs(vx) > 600 && gaveta.getVisibility() != View.VISIBLE) { tela.trocarPagina(vx < 0 ? 1 : -1); return true; }
                if (Math.abs(vy) < Math.abs(vx) || tela.editando) return false;
                if (vy < -800 && gaveta.getVisibility() != View.VISIBLE) { abrirGaveta(false); return true; }
                if (vy > 800 && gaveta.getVisibility() == View.VISIBLE && listaNoTopo()) { fecharGaveta(); return true; }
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
    @Override protected void onResume() { super.onResume(); tela.atualizar(ordemDeUso()); tela.calendario.recarregar(); }
    @Override public boolean dispatchTouchEvent(MotionEvent e) {
        if (e.getActionMasked() == MotionEvent.ACTION_DOWN) tela.gestoUsado = false;
        if (arrastarApp(e)) return true;
        boolean r = super.dispatchTouchEvent(e);  // primeiro os blocos: se o calendário usou o arrasto, a tela não troca
        gestos.onTouchEvent(e);
        return r;
    }
    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); fecharGaveta(); tela.sairEdicao(); }  // botão home fecha a gaveta
    @Override public void onBackPressed() { if (tela.editando) tela.sairEdicao(); else fecharGaveta(); }  // o voltar nunca fecha o launcher

    // ---------- apps ----------
    void carregarApps() {
        List<ResolveInfo> l = getPackageManager().queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0);
        l.removeIf(r -> r.activityInfo.packageName.equals(getPackageName()));
        l.sort((x, y) -> nome(x).compareToIgnoreCase(nome(y)));
        todos = l;
        filtrar();
        if (tela != null) tela.atualizar(ordemDeUso());
    }

    /** fixados primeiro, depois os mais usados nos últimos 7 dias */
    List<ResolveInfo> ordemDeUso() {
        Map<String, Long> tempo = new HashMap<>();
        try {
            long agora = System.currentTimeMillis();
            for (Map.Entry<String, android.app.usage.UsageStats> e : ((android.app.usage.UsageStatsManager) getSystemService(USAGE_STATS_SERVICE))
                    .queryAndAggregateUsageStats(agora - 86_400_000L * 7, agora).entrySet())
                tempo.put(e.getKey(), e.getValue().getTotalTimeInForeground());
        } catch (RuntimeException semPermissao) { /* sem "acesso ao uso": fica em ordem alfabética */ }
        List<String> fixos = fixos();
        List<ResolveInfo> l = new ArrayList<>();
        for (ResolveInfo r : todos) if (!escondido(r)) l.add(r);
        l.sort((x, y) -> {
            int fx = fixos.indexOf(chave(x)), fy = fixos.indexOf(chave(y));
            if (fx >= 0 || fy >= 0) return fx < 0 ? 1 : fy < 0 ? -1 : fx - fy;
            return Long.compare(tempo.getOrDefault(y.activityInfo.packageName, 0L), tempo.getOrDefault(x.activityInfo.packageName, 0L));
        });
        return l;
    }

    List<String> fixos() {
        List<String> l = new ArrayList<>(List.of(sp.getString("fixos", "").split("\n")));
        l.remove("");
        return l;
    }

    Drawable icone(ResolveInfo r) {
        Drawable d = icones.get(chave(r));
        if (d == null) { d = r.loadIcon(getPackageManager()); icones.put(chave(r), d); }
        return d;
    }

    void abrir(ResolveInfo r) {
        abrirSeguro(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                .setComponent(new ComponentName(r.activityInfo.packageName, r.activityInfo.name))
                .addFlags(Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED));
    }

    void abrirSeguro(Intent i) {
        try { startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); }
        catch (RuntimeException e) { android.widget.Toast.makeText(this, "não deu pra abrir", android.widget.Toast.LENGTH_SHORT).show(); }
    }

    // ---------- blocos e widgets ----------
    static final int PEDIR_WIDGET = 31, CONFIG_WIDGET = 32, PEDIR_PASSOS = 33, PEDIR_AGENDA = 34;

    @Override public void onRequestPermissionsResult(int pedido, String[] perms, int[] res) {
        super.onRequestPermissionsResult(pedido, perms, res);
        tela.montarBlocos(); tela.atualizar(ordemDeUso());
    }
    android.appwidget.AppWidgetHost hostW;
    int widgetPendente = -1;
    /** uma view por widget, reaproveitada: recriar a cada mudança fazia o widget piscar e recarregar */
    final Map<Integer, View> widgetsVistos = new HashMap<>();

    android.appwidget.AppWidgetHost hospedeiro() { if (hostW == null) hostW = new android.appwidget.AppWidgetHost(this, 1024); return hostW; }
    android.appwidget.AppWidgetManager awm() { return android.appwidget.AppWidgetManager.getInstance(this); }

    List<String> blocos() {
        List<String> l = new ArrayList<>(List.of(sp.getString("blocos", Tela.BLOCOS_PADRAO).split(",")));
        l.remove("");
        return l;
    }
    void salvarBlocos(List<String> l) { sp.edit().putString("blocos", String.join(",", l)).apply(); }

    String nomeBloco(String id) {
        for (String[] b : Tela.BLOCOS) if (b[0].equals(id)) return b[1];
        android.appwidget.AppWidgetProviderInfo i = id.startsWith("w:") ? awm().getAppWidgetInfo(Integer.parseInt(id.substring(2))) : null;
        return "widget: " + (i == null ? "?" : i.loadLabel(getPackageManager()));
    }

    /** widget do Android num cartão do tema; null se o app dele foi desinstalado */
    View widget(int id) {
        android.appwidget.AppWidgetProviderInfo info = awm().getAppWidgetInfo(id);
        if (info == null) return null;
        View pronto = widgetsVistos.get(id);
        if (pronto != null) return pronto;
        android.appwidget.AppWidgetHostView v = hospedeiro().createView(getApplicationContext(), id, info);
        v.setPadding(dp(6), dp(6), dp(6), dp(6));
        FrameLayout f = new FrameLayout(this) {
            // o widget fica com todos os toques: aqui o segurar é interceptado pra abrir o menu dele
            final Runnable segurou = () -> { pegou = true; menuWidget(id); };
            boolean pegou; float x0, y0;
            @Override public boolean onInterceptTouchEvent(MotionEvent e) {
                if (getChildCount() > 1) return false;  // redimensionando: a moldura recebe
                switch (e.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN: pegou = false; x0 = e.getX(); y0 = e.getY(); postDelayed(segurou, android.view.ViewConfiguration.getLongPressTimeout()); break;
                    case MotionEvent.ACTION_MOVE: if (Math.hypot(e.getX() - x0, e.getY() - y0) > dp(10)) removeCallbacks(segurou); break;
                    case MotionEvent.ACTION_UP: case MotionEvent.ACTION_CANCEL: removeCallbacks(segurou); break;
                }
                return pegou;
            }
            @Override public boolean onTouchEvent(MotionEvent e) { return pegou; }
        };
        f.setBackground(Cores.cartao(this, Cores.CARTAO, Cores.BORDA, 18));
        f.setClipToOutline(true);
        f.addView(v, new FrameLayout.LayoutParams(-1, -1));
        widgetsVistos.put(id, f);
        return f;
    }

    void apagarWidget(int id) { widgetsVistos.remove(id); hospedeiro().deleteAppWidgetId(id); }

    void menuWidget(int id) {
        View f = widgetsVistos.get(id);
        if (f != null) { tela.entrarEdicao(); return; }  // como no Android: segurar o widget edita a tela
        menuWidgetLista(id);
    }

    void menuWidgetLista(int id) {
        tela.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS);
        LinearLayout m = folha();
        TextView t = texto(nomeBloco("w:" + id), 18, Cores.TEXTO, true); t.setPadding(dp(4), 0, 0, dp(10));
        m.addView(t);
        m.addView(divisoria());
        AlertDialog d = janela(m);
        opcao(m, "✕", "Remover widget", "tira da tela", Cores.PERIGO, () -> {
            List<String> l = blocos(); l.remove("w:" + id); salvarBlocos(l);
            apagarWidget(id);
            d.dismiss(); tela.montarBlocos();
        });
        opcao(m, "▦", "Editar tela", "blocos e widgets", Cores.DESTAQUE, () -> { d.dismiss(); editarTela(); });
        mostrar(d);
    }

    static String simbolo(String id) {
        switch (id) {
            case "relogio": return "⊙"; case "info": return "▤"; case "musica": return "♪"; case "calendario": return "▦";
            case "grade": return "⠿"; case "recentes": return "↺"; case "tempo": return "⧗";
            case "rede": return "⇅"; case "tarefas": return "☑"; case "crono": return "⧖"; case "passos": return "⚑";
        }
        return "▣";
    }

    /** botão "Widgets" do modo de edição: blocos que não estão na tela e os widgets do Android */
    void adicionar() {
        LinearLayout m = folha();
        TextView t = texto("Adicionar à tela", 20, Cores.TEXTO, true); t.setPadding(dp(4), 0, 0, dp(10));
        m.addView(t);
        AlertDialog d = janela(m);
        opcao(m, "+", "Widget do Android", "relógio, clima, notas, música...", Cores.VERDE, () -> { d.dismiss(); escolherWidget(); });
        m.addView(secao("Blocos do launcher"));
        List<String> ativos = blocos();
        LinearLayout linha = null; int n = 0;
        for (String[] b : Tela.BLOCOS) {
            if (ativos.contains(b[0])) continue;
            if (n % 3 == 0) { linha = new LinearLayout(this); LinearLayout.LayoutParams ll = new LinearLayout.LayoutParams(-1, -2); ll.bottomMargin = dp(8); m.addView(linha, ll); }
            LinearLayout c = new LinearLayout(this);
            c.setOrientation(LinearLayout.VERTICAL); c.setGravity(Gravity.CENTER);
            c.setPadding(dp(4), dp(12), dp(4), dp(10));
            c.setBackground(Cores.cartao(this, Cores.CARTAO, Cores.BORDA, 14));
            TextView g = texto(simbolo(b[0]), 20, Cores.DESTAQUE, true); g.setGravity(Gravity.CENTER); c.addView(g);
            TextView nm = texto(b[1], 11, Cores.TEXTO, false); nm.setGravity(Gravity.CENTER); nm.setMaxLines(2);
            c.addView(nm);
            c.setOnClickListener(v -> {
                d.dismiss();
                List<String> l = blocos(); l.add(b[0]);
                caber(() -> salvarBlocos(l));
                tela.montarBlocos();
            });
            LinearLayout.LayoutParams lc = new LinearLayout.LayoutParams(0, dp(78), 1f); if (n % 3 > 0) lc.leftMargin = dp(8);
            linha.addView(c, lc);
            n++;
        }
        if (linha != null) for (int k = n % 3; k > 0 && k < 3; k++) { LinearLayout.LayoutParams lc = new LinearLayout.LayoutParams(0, 1, 1f); lc.leftMargin = dp(8); linha.addView(new View(this), lc); }
        if (n == 0) m.addView(texto("todos os blocos já estão na tela", 13, Cores.SUB, false));
        mostrar(d);
    }

    void editarTela() { tela.entrarEdicao(); }

    // ---------- fundo: escuro, preto (OLED) ou foto da galeria ----------
    static final int PEDIR_FOTO = 35;
    android.graphics.Bitmap fotoFundo;

    void aplicarFundo() {
        String f = sp.getString("fundo", "escuro");
        fotoFundo = f.equals("foto") ? android.graphics.BitmapFactory.decodeFile(new java.io.File(getFilesDir(), "fundo.jpg").getPath()) : null;
        int cor = f.equals("oled") ? 0xFF000000 : Cores.FUNDO;
        getWindow().setBackgroundDrawable(new Drawable() {
            final android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG);
            @Override public void draw(android.graphics.Canvas c) {
                android.graphics.Rect b = getBounds();
                c.drawColor(cor);
                if (fotoFundo == null) return;
                float s = Math.max(b.width() / (float) fotoFundo.getWidth(), b.height() / (float) fotoFundo.getHeight());  // preenche cortando as sobras
                float w = fotoFundo.getWidth() * s, h = fotoFundo.getHeight() * s;
                c.drawBitmap(fotoFundo, null, new android.graphics.RectF((b.width() - w) / 2, (b.height() - h) / 2, (b.width() + w) / 2, (b.height() + h) / 2), p);
                c.drawColor(0x59000000);  // véu escuro: o texto continua legível
            }
            @Override public void setAlpha(int a) {}
            @Override public void setColorFilter(android.graphics.ColorFilter f) {}
            @Override public int getOpacity() { return android.graphics.PixelFormat.OPAQUE; }
        });
        getWindow().setNavigationBarColor(fotoFundo != null ? 0 : cor);
    }

    void escolherFundo() {
        LinearLayout m = folha();
        TextView t = texto("Fundo", 20, Cores.TEXTO, true); t.setPadding(dp(4), 0, 0, dp(10));
        m.addView(t);
        AlertDialog d = janela(m);
        String atual = sp.getString("fundo", "escuro");
        String[][] op = {{"escuro", "●", "Escuro", "a cor do tema"}, {"oled", "◯", "Preto (OLED)", "gasta menos bateria em tela OLED"}, {"foto", "▨", "Foto da galeria", "escolher uma imagem"}};
        for (String[] o : op) opcao(m, o[1], o[2] + (o[0].equals(atual) ? "  ✓" : ""), o[3], o[0].equals(atual) ? Cores.DESTAQUE : Cores.SUB, () -> {
            d.dismiss();
            if (o[0].equals("foto")) {
                try { startActivityForResult(new Intent(Intent.ACTION_GET_CONTENT).setType("image/*"), PEDIR_FOTO); }
                catch (RuntimeException e) { android.widget.Toast.makeText(this, "sem galeria", android.widget.Toast.LENGTH_SHORT).show(); }
                return;
            }
            sp.edit().putString("fundo", o[0]).apply();
            aplicarFundo();
        });
        mostrar(d);
    }

    /** guarda a foto já reduzida ao tamanho da tela (uma foto da câmera inteira gastaria ~50 MB de RAM) */
    void salvarFoto(Uri u) {
        try {
            android.graphics.BitmapFactory.Options o = new android.graphics.BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            try (java.io.InputStream in = getContentResolver().openInputStream(u)) { android.graphics.BitmapFactory.decodeStream(in, null, o); }
            int alvo = Math.max(getResources().getDisplayMetrics().widthPixels, getResources().getDisplayMetrics().heightPixels);
            o.inSampleSize = 1;
            while (Math.max(o.outWidth, o.outHeight) / (o.inSampleSize * 2) >= alvo) o.inSampleSize *= 2;
            o.inJustDecodeBounds = false;
            android.graphics.Bitmap bm;
            try (java.io.InputStream in = getContentResolver().openInputStream(u)) { bm = android.graphics.BitmapFactory.decodeStream(in, null, o); }
            if (bm == null) throw new java.io.IOException("imagem inválida");
            try (java.io.FileOutputStream out = new java.io.FileOutputStream(new java.io.File(getFilesDir(), "fundo.jpg"))) { bm.compress(android.graphics.Bitmap.CompressFormat.JPEG, 90, out); }
            sp.edit().putString("fundo", "foto").apply();
            aplicarFundo();
        } catch (Exception e) {
            android.widget.Toast.makeText(this, "não deu pra usar essa imagem", android.widget.Toast.LENGTH_SHORT).show();
        }
    }

    TextView secao(String s) { TextView t = texto(s, 13, Cores.SUB, true); t.setPadding(dp(4), dp(18), 0, dp(8)); return t; }

    /** botão só de ícone, sem caixa */
    TextView icone(String s, int cor, Runnable acao) {
        TextView b = texto(s, 17, cor, true);
        b.setGravity(Gravity.CENTER);
        android.util.TypedValue tv = new android.util.TypedValue();
        getTheme().resolveAttribute(android.R.attr.selectableItemBackgroundBorderless, tv, true);
        b.setBackgroundResource(tv.resourceId);
        b.setOnClickListener(v -> acao.run());
        b.setLayoutParams(new LinearLayout.LayoutParams(dp(36), dp(40)));
        return b;
    }

    /** aplica a mudança só se tudo achar lugar na grade da tela; senão desfaz e avisa */
    boolean caber(Runnable mudanca) {
        Map<String, ?> antes = new HashMap<>(sp.getAll());
        mudanca.run();
        tela.montarBlocos();
        if (!tela.faltouLugar) return true;
        SharedPreferences.Editor e = sp.edit();
        for (String k : sp.getAll().keySet()) if (k.equals("blocos") || k.startsWith("pos:")) e.remove(k);
        for (Map.Entry<String, ?> k : antes.entrySet())
            if (k.getKey().equals("blocos") || k.getKey().startsWith("pos:")) e.putString(k.getKey(), (String) k.getValue());
        e.apply();
        tela.montarBlocos();
        android.widget.Toast.makeText(this, "não cabe na tela: tire ou diminua outro bloco", android.widget.Toast.LENGTH_SHORT).show();
        return false;
    }

    /** lista própria, agrupada por app, com filtro: o seletor de widgets do sistema fecha sozinho no Xiaomi */
    void escolherWidget() {
        List<android.appwidget.AppWidgetProviderInfo> ws = awm().getInstalledProviders();
        android.content.pm.PackageManager pm = getPackageManager();
        Map<String, String> app = new HashMap<>();
        for (android.appwidget.AppWidgetProviderInfo w : ws) {
            String p = w.provider.getPackageName();
            if (!app.containsKey(p)) try { app.put(p, pm.getApplicationLabel(pm.getApplicationInfo(p, 0)).toString()); } catch (Exception e) { app.put(p, p); }
        }
        ws.sort((x, y) -> {
            int c = app.get(x.provider.getPackageName()).compareToIgnoreCase(app.get(y.provider.getPackageName()));
            return c != 0 ? c : x.loadLabel(pm).compareToIgnoreCase(y.loadLabel(pm));
        });
        LinearLayout m = folha();
        TextView t = texto("Widgets (" + ws.size() + ")", 18, Cores.TEXTO, true); t.setPadding(dp(4), 0, 0, dp(8));
        m.addView(t);
        EditText filtro = new EditText(this);
        filtro.setSingleLine(true); filtro.setHint("filtrar");
        filtro.setHintTextColor(Cores.SUB); filtro.setTextColor(Cores.TEXTO); filtro.setTextSize(14);
        filtro.setBackground(Cores.cartao(this, Cores.CARTAO, Cores.BORDA, 12));
        filtro.setPadding(dp(12), dp(8), dp(12), dp(8));
        m.addView(filtro);
        LinearLayout lista = new LinearLayout(this); lista.setOrientation(LinearLayout.VERTICAL);
        android.widget.ScrollView rol = new android.widget.ScrollView(this);
        rol.addView(lista);
        m.addView(rol, new LinearLayout.LayoutParams(-1, Math.round(getResources().getDisplayMetrics().heightPixels * 0.5f)));
        AlertDialog d = janela(m);
        Runnable preencher = () -> {
            lista.removeAllViews();
            String q = filtro.getText().toString().trim().toLowerCase(Locale.ROOT);
            String grupo = null;
            for (android.appwidget.AppWidgetProviderInfo w : ws) {
                String nomeApp = app.get(w.provider.getPackageName()), nome = w.loadLabel(pm);
                if (!q.isEmpty() && !(nome + " " + nomeApp).toLowerCase(Locale.ROOT).contains(q)) continue;
                if (!nomeApp.equals(grupo)) {
                    grupo = nomeApp;
                    TextView g = texto(nomeApp, 12, Cores.DESTAQUE, true);
                    g.setPadding(dp(4), dp(12), 0, dp(2));
                    lista.addView(g);
                }
                int col = Math.max(1, (w.minWidth + dp(30)) / dp(70)), lin = Math.max(1, (w.minHeight + dp(30)) / dp(70));
                TextView l = texto(nome + "   " + col + "×" + lin, 14, Cores.TEXTO, false);
                l.setSingleLine(true); l.setEllipsize(android.text.TextUtils.TruncateAt.END);
                l.setPadding(dp(4), dp(8), 0, dp(8));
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
        tela.montarBlocos();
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

    // ---------- música ----------
    boolean temOuvinte() {
        String s = Settings.Secure.getString(getContentResolver(), "enabled_notification_listeners");
        return s != null && s.contains(getPackageName());
    }

    void tecla(int codigo) {
        android.media.AudioManager am = (android.media.AudioManager) getSystemService(AUDIO_SERVICE);
        am.dispatchMediaKeyEvent(new android.view.KeyEvent(android.view.KeyEvent.ACTION_DOWN, codigo));
        am.dispatchMediaKeyEvent(new android.view.KeyEvent(android.view.KeyEvent.ACTION_UP, codigo));
    }

    /** título/artista da música tocando agora (só com o acesso às notificações liberado) */
    android.media.MediaMetadata musicaTocando() {
        if (!temOuvinte()) return null;
        try {
            android.media.session.MediaController escolhido = null;
            for (android.media.session.MediaController mc : ((android.media.session.MediaSessionManager) getSystemService(MEDIA_SESSION_SERVICE))
                    .getActiveSessions(new ComponentName(this, Ouvinte.class)))
                if (escolhido == null || (mc.getPlaybackState() != null && mc.getPlaybackState().getState() == android.media.session.PlaybackState.STATE_PLAYING)) escolhido = mc;
            return escolhido == null ? null : escolhido.getMetadata();
        } catch (SecurityException semPermissao) { return null; }
    }

    // ---------- gaveta ----------
    View montarGaveta() {
        gaveta = new LinearLayout(this);
        gaveta.setOrientation(LinearLayout.VERTICAL);
        gaveta.setBackgroundColor(Cores.FUNDO);
        gaveta.setFitsSystemWindows(true);
        gaveta.setPadding(dp(14), dp(10), dp(14), 0);
        gaveta.setVisibility(View.GONE);

        LinearLayout topo = new LinearLayout(this);
        topo.setGravity(Gravity.CENTER_VERTICAL);
        titulo = texto("", 14, Cores.DESTAQUE, true);
        topo.addView(titulo, new LinearLayout.LayoutParams(0, -2, 1f));
        TextView ocultos = texto("ocultos", 12, Cores.SUB, false);
        ocultos.setPadding(dp(10), dp(6), dp(10), dp(6));
        ocultos.setBackground(Cores.cartao(this, Cores.CARTAO, Cores.BORDA, 8));
        ocultos.setOnClickListener(v -> { mostrarEscondidos = !mostrarEscondidos; ocultos.setTextColor(mostrarEscondidos ? Cores.DESTAQUE : Cores.SUB); filtrar(); });
        topo.addView(ocultos);
        gaveta.addView(topo);

        busca = new EditText(this);
        busca.setSingleLine(true);
        busca.setHint("buscar app");
        busca.setHintTextColor(Cores.SUB); busca.setTextColor(Cores.TEXTO); busca.setTextSize(15);
        busca.setBackground(Cores.cartao(this, Cores.CARTAO, Cores.DESTAQUE, 12));
        busca.setPadding(dp(12), dp(10), dp(12), dp(10));
        busca.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            public void onTextChanged(CharSequence s, int a, int b, int c) {}
            public void afterTextChanged(Editable s) { filtrar(); }
        });
        busca.setOnEditorActionListener((v, acao, ev) -> { if (!visiveis.isEmpty()) abrir(visiveis.get(0)); return true; });  // Enter abre o 1º
        LinearLayout.LayoutParams lb = new LinearLayout.LayoutParams(-1, -2); lb.topMargin = dp(10);
        gaveta.addView(busca, lb);

        grade = new GridView(this);
        grade.setNumColumns(4);
        grade.setVerticalSpacing(dp(14));
        grade.setPadding(0, dp(14), 0, dp(14));
        grade.setClipToPadding(false);
        grade.setSelector(new ColorDrawable(0));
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
                    item.addView(new ImageView(Main.this), new LinearLayout.LayoutParams(dp(52), dp(52)));
                    TextView n = texto("", 11, Cores.SUB, false);
                    n.setGravity(Gravity.CENTER); n.setSingleLine(true); n.setEllipsize(android.text.TextUtils.TruncateAt.END);
                    LinearLayout.LayoutParams ln = new LinearLayout.LayoutParams(-1, -2); ln.topMargin = dp(5);
                    item.addView(n, ln);
                }
                ((ImageView) item.getChildAt(0)).setImageDrawable(icone(r));
                item.getChildAt(0).setAlpha(escondido(r) ? 0.4f : 1f);
                ((TextView) item.getChildAt(1)).setText(nome(r));
                item.setOnClickListener(x -> abrir(r));
                item.setOnLongClickListener(x -> { menuApp(x, r); segurado = r; return true; });
                return item;
            }
        };
        grade.setAdapter(adaptador);
        gaveta.addView(grade, new LinearLayout.LayoutParams(-1, 0, 1f));
        return gaveta;
    }

    android.widget.PopupWindow menuAberto;
    FrameLayout raiz;

    // ---------- arrastar um app da gaveta pra tela inicial ----------
    /** app segurado na gaveta (o menu está aberto); se o dedo mexer, vira arrasto */
    ResolveInfo segurado;
    ImageView fantasma;  // o ícone que segue o dedo
    float toqueX, toqueY;

    /** devolve true quando o toque foi usado pelo arrasto */
    boolean arrastarApp(MotionEvent e) {
        int acao = e.getActionMasked();
        if (acao == MotionEvent.ACTION_DOWN) { toqueX = e.getRawX(); toqueY = e.getRawY(); segurado = null; }
        if (fantasma == null && segurado != null && acao == MotionEvent.ACTION_MOVE && Math.hypot(e.getRawX() - toqueX, e.getRawY() - toqueY) > dp(20)) {
            if (menuAberto != null) menuAberto.dismiss();
            fantasma = new ImageView(this);
            fantasma.setImageDrawable(icone(segurado));
            fantasma.setScaleX(1.15f); fantasma.setScaleY(1.15f);
            fantasma.setElevation(dp(10));
            View naTela = tela.appsNaTela.get(chave(segurado));
            if (naTela != null && naTela.getParent() != null) naTela.setAlpha(0.25f);
            raiz.addView(fantasma, new FrameLayout.LayoutParams(dp(56), dp(56)));
            fecharGaveta();
        }
        if (fantasma == null) return false;
        int[] o = new int[2];
        raiz.getLocationOnScreen(o);
        fantasma.setX(e.getRawX() - o[0] - dp(28)); fantasma.setY(e.getRawY() - o[1] - dp(56));
        tela.bordaArrasto(e.getRawX());  // perto da borda: passa pra tela do lado
        if (acao == MotionEvent.ACTION_UP || acao == MotionEvent.ACTION_CANCEL) {
            raiz.removeView(fantasma);
            fantasma = null;
            if (acao == MotionEvent.ACTION_UP) {
                int[] a = new int[2];
                tela.area.getLocationOnScreen(a);
                tela.soltarApp(chave(segurado), e.getRawX() - a[0], e.getRawY() - dp(28) - a[1]);
            }
            tela.bordaArrasto(-1);
            segurado = null;
        }
        return true;
    }

    boolean listaNoTopo() { return grade.getChildCount() == 0 || (grade.getFirstVisiblePosition() == 0 && grade.getChildAt(0).getTop() >= grade.getPaddingTop()); }

    void filtrar() {
        String q = busca == null ? "" : busca.getText().toString().trim().toLowerCase(Locale.ROOT);
        visiveis.clear();
        for (ResolveInfo r : todos)
            if ((mostrarEscondidos || !escondido(r)) && (q.isEmpty() || nome(r).toLowerCase(Locale.ROOT).contains(q))) visiveis.add(r);
        if (titulo != null) titulo.setText("apps (" + visiveis.size() + ")");
        if (adaptador != null) adaptador.notifyDataSetChanged();
    }

    void abrirGaveta(boolean digitar) {
        gaveta.setVisibility(View.VISIBLE);
        gaveta.setAlpha(0); gaveta.setTranslationY(dp(40));
        gaveta.animate().alpha(1).translationY(0).setDuration(180).start();
        // a tela inicial fica escondida de verdade: o que atualiza sozinho para (bateria)
        tela.animate().alpha(0).setDuration(150).start();  // transparente, não escondida: recebe o app arrastado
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
        tela.setVisibility(View.VISIBLE);
        tela.animate().alpha(1).setDuration(180).start();
    }

    // ---------- janelas: todas com a mesma "folha", que sobe de baixo ----------
    LinearLayout folha() {
        LinearLayout m = new LinearLayout(this);
        m.setOrientation(LinearLayout.VERTICAL);
        m.setPadding(dp(18), dp(10), dp(18), dp(18));
        android.graphics.drawable.GradientDrawable g = Cores.cartao(this, Cores.FOLHA, 0, 0);
        float r = dp(24);
        g.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});  // só os cantos de cima arredondados
        m.setBackground(g);
        View alca = new View(this);  // a "alça" de folha que sobe
        alca.setBackground(Cores.cartao(this, Cores.BORDA, 0, 3));
        LinearLayout.LayoutParams la = new LinearLayout.LayoutParams(dp(40), dp(5)); la.gravity = Gravity.CENTER_HORIZONTAL; la.bottomMargin = dp(12);
        m.addView(alca, la);
        return m;
    }

    AlertDialog janela(View conteudo) { return new AlertDialog.Builder(this).setView(conteudo).create(); }

    void mostrar(AlertDialog d) {
        d.show();
        android.view.Window w = d.getWindow();
        w.setBackgroundDrawable(new ColorDrawable(0));
        w.setGravity(Gravity.BOTTOM);
        w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        w.getDecorView().setPadding(0, 0, 0, 0);
    }

    /** uma linha de opção: ícone (letra/símbolo) num quadrado colorido, título e explicação */
    void opcao(LinearLayout m, String simbolo, String titulo, String sub, int cor, Runnable acao) {
        LinearLayout l = new LinearLayout(this);
        l.setGravity(Gravity.CENTER_VERTICAL);
        l.setPadding(dp(4), dp(9), dp(4), dp(9));
        android.util.TypedValue tv = new android.util.TypedValue();
        getTheme().resolveAttribute(android.R.attr.selectableItemBackground, tv, true);
        l.setBackgroundResource(tv.resourceId);  // efeito de toque
        TextView ic = texto(simbolo, 16, cor, true);
        ic.setGravity(Gravity.CENTER);
        ic.setBackground(Cores.cartao(this, (cor & 0x00FFFFFF) | 0x26000000, 0, 12));  // a cor da opção bem clarinha
        l.addView(ic, new LinearLayout.LayoutParams(dp(40), dp(40)));
        LinearLayout t = new LinearLayout(this); t.setOrientation(LinearLayout.VERTICAL); t.setPadding(dp(14), 0, 0, 0);
        t.addView(texto(titulo, 15, cor == Cores.PERIGO ? Cores.PERIGO : Cores.TEXTO, true));
        if (sub != null) t.addView(texto(sub, 12, Cores.SUB, false));
        l.addView(t, new LinearLayout.LayoutParams(0, -2, 1f));
        l.setOnClickListener(v -> acao.run());
        m.addView(l);
    }

    View divisoria() {
        View v = new View(this); v.setBackgroundColor(Cores.BORDA);
        v.setLayoutParams(new LinearLayout.LayoutParams(-1, Math.max(1, dp(1) / 2)));
        return v;
    }

    // ---------- menu de segurar um app ----------
    /** menu compacto colado no ícone, como o do Android */
    android.widget.PopupWindow popup(View origem, LinearLayout conteudo) {
        conteudo.setBackground(Cores.cartao(this, Cores.FOLHA, Cores.BORDA, 16));
        conteudo.setPadding(dp(4), dp(6), dp(4), dp(6));
        android.widget.PopupWindow p = new android.widget.PopupWindow(conteudo, dp(230), ViewGroup.LayoutParams.WRAP_CONTENT, true);
        p.setElevation(dp(12));
        p.setOutsideTouchable(true);
        conteudo.measure(View.MeasureSpec.makeMeasureSpec(dp(230), View.MeasureSpec.EXACTLY), View.MeasureSpec.UNSPECIFIED);
        int[] pos = new int[2];
        origem.getLocationOnScreen(pos);
        int h = conteudo.getMeasuredHeight(), tela = getResources().getDisplayMetrics().heightPixels, larg = getResources().getDisplayMetrics().widthPixels;
        int x = Math.max(dp(8), Math.min(larg - dp(238), pos[0] + origem.getWidth() / 2 - dp(115)));
        int y = pos[1] - h - dp(6) > dp(30) ? pos[1] - h - dp(6) : Math.min(tela - h - dp(8), pos[1] + origem.getHeight() + dp(6));
        p.showAtLocation(origem, Gravity.NO_GRAVITY, x, y);
        return p;
    }

    /** uma linha do menu compacto */
    void item(LinearLayout m, android.widget.PopupWindow[] p, String simbolo, String titulo, int cor, Runnable acao) {
        LinearLayout l = new LinearLayout(this);
        l.setGravity(Gravity.CENTER_VERTICAL);
        l.setPadding(dp(12), 0, dp(12), 0);
        android.util.TypedValue tv = new android.util.TypedValue();
        getTheme().resolveAttribute(android.R.attr.selectableItemBackground, tv, true);
        l.setBackgroundResource(tv.resourceId);
        TextView ic = texto(simbolo, 15, cor, true);
        ic.setGravity(Gravity.CENTER);
        l.addView(ic, new LinearLayout.LayoutParams(dp(24), dp(24)));
        TextView t = texto(titulo, 14, cor == Cores.PERIGO ? Cores.PERIGO : Cores.TEXTO, false);
        t.setPadding(dp(14), 0, 0, 0);
        l.addView(t);
        l.setOnClickListener(v -> { if (p[0] != null) p[0].dismiss(); acao.run(); });
        m.addView(l, new LinearLayout.LayoutParams(-1, dp(44)));
    }

    ResolveInfo porChave(String k) { for (ResolveInfo r : todos) if (chave(r).equals(k)) return r; return null; }

    void menuApp(View origem, ResolveInfo r) {
        origem.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS);
        boolean sistema = (r.activityInfo.applicationInfo.flags & ApplicationInfo.FLAG_SYSTEM) != 0;
        List<String> fixos = fixos(), blocos = blocos();
        boolean fixado = fixos.contains(chave(r)), esc = escondido(r), naMesa = blocos.contains("a:" + chave(r));
        String pacote = r.activityInfo.packageName;
        LinearLayout m = new LinearLayout(this);
        m.setOrientation(LinearLayout.VERTICAL);
        android.widget.PopupWindow[] p = new android.widget.PopupWindow[1];
        item(m, p, "i", "Informações do app", Cores.VERDE, () ->
                abrirSeguro(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + pacote))));
        item(m, p, naMesa ? "−" : "+", naMesa ? "Tirar da tela inicial" : "Pôr na tela inicial", Cores.DESTAQUE, () -> {
            if (naMesa) { blocos.remove("a:" + chave(r)); salvarBlocos(blocos); }
            else { blocos.add("a:" + chave(r)); caber(() -> salvarBlocos(blocos)); }
            fecharGaveta(); tela.montarBlocos();
        });
        item(m, p, "★", fixado ? "Tirar do dock" : "Fixar no dock", Cores.AMARELO, () -> {
            if (fixado) fixos.remove(chave(r)); else fixos.add(0, chave(r));
            sp.edit().putString("fixos", String.join("\n", fixos)).apply();
            tela.atualizar(ordemDeUso());
        });
        item(m, p, "✎", "Renomear", Cores.ROXO, () -> renomear(r));
        item(m, p, "◐", esc ? "Mostrar" : "Esconder", Cores.SUB, () -> {
            Set<String> s = new HashSet<>(sp.getStringSet("escondidos", new HashSet<>()));
            if (esc) s.remove(chave(r)); else s.add(chave(r));
            sp.edit().putStringSet("escondidos", s).apply();
            filtrar(); tela.atualizar(ordemDeUso());
        });
        if (!sistema) item(m, p, "✕", "Desinstalar", Cores.PERIGO, () ->
                abrirSeguro(new Intent(Intent.ACTION_DELETE, Uri.parse("package:" + pacote))));  // precisa de REQUEST_DELETE_PACKAGES
        p[0] = popup(origem, m);
        menuAberto = p[0];
    }

    /** tocar num dia do calendário: feriado, eventos, criar evento, abrir agenda */
    void diaCalendario(int ano, int mes, int dia) {
        java.util.Calendar c = java.util.Calendar.getInstance();
        c.set(ano, mes, dia, 9, 0, 0);
        LinearLayout m = folha();
        TextView t = texto(new java.text.SimpleDateFormat("EEEE, d 'de' MMMM", new Locale("pt", "BR")).format(c.getTime()), 18, Cores.TEXTO, true);
        t.setPadding(dp(4), 0, 0, dp(4));
        m.addView(t);
        String fer = Feriados.doAno(ano).get(mes + "-" + dia);
        if (fer != null) { TextView f = texto("feriado: " + fer, 13, Cores.AMARELO, true); f.setPadding(dp(4), 0, 0, dp(6)); m.addView(f); }
        AlertDialog d = janela(m);
        if (checkSelfPermission(android.Manifest.permission.READ_CALENDAR) == android.content.pm.PackageManager.PERMISSION_GRANTED) {
            java.util.Calendar fim = (java.util.Calendar) c.clone(); fim.set(java.util.Calendar.HOUR_OF_DAY, 0); java.util.Calendar ini = (java.util.Calendar) fim.clone(); fim.add(java.util.Calendar.DAY_OF_MONTH, 1);
            android.net.Uri.Builder u = android.provider.CalendarContract.Instances.CONTENT_URI.buildUpon();
            android.content.ContentUris.appendId(u, ini.getTimeInMillis()); android.content.ContentUris.appendId(u, fim.getTimeInMillis());
            int n = 0;
            try (android.database.Cursor cur = getContentResolver().query(u.build(), new String[]{android.provider.CalendarContract.Instances.TITLE,
                    android.provider.CalendarContract.Instances.BEGIN, android.provider.CalendarContract.Instances.ALL_DAY}, null, null, android.provider.CalendarContract.Instances.BEGIN)) {
                while (cur != null && cur.moveToNext()) {
                    String hora = cur.getInt(2) == 1 ? "dia todo" : new java.text.SimpleDateFormat("HH:mm", Locale.ROOT).format(new java.util.Date(cur.getLong(1)));
                    TextView e = texto(hora + "  " + cur.getString(0), 14, Cores.TEXTO, false); e.setPadding(dp(4), dp(4), 0, dp(4));
                    m.addView(e); n++;
                }
            } catch (RuntimeException e) { /* agenda indisponível */ }
            if (n == 0) { TextView e = texto("nenhum evento", 13, Cores.SUB, false); e.setPadding(dp(4), dp(2), 0, dp(6)); m.addView(e); }
        } else opcao(m, "◷", "Ver eventos", "pede permissão pra ler a agenda", Cores.DESTAQUE, () -> {
            d.dismiss(); requestPermissions(new String[]{android.Manifest.permission.READ_CALENDAR}, PEDIR_AGENDA);
        });
        m.addView(divisoria());
        opcao(m, "+", "Novo evento neste dia", null, Cores.VERDE, () -> {
            d.dismiss();
            abrirSeguro(new Intent(Intent.ACTION_INSERT).setData(android.provider.CalendarContract.Events.CONTENT_URI)
                    .putExtra(android.provider.CalendarContract.EXTRA_EVENT_BEGIN_TIME, c.getTimeInMillis())
                    .putExtra(android.provider.CalendarContract.EXTRA_EVENT_END_TIME, c.getTimeInMillis() + 3_600_000L));
        });
        opcao(m, "▦", "Abrir agenda nesse dia", null, Cores.SUB, () -> {
            d.dismiss();
            abrirSeguro(new Intent(Intent.ACTION_VIEW, Uri.parse("content://com.android.calendar/time/" + c.getTimeInMillis())));
        });
        mostrar(d);
    }

    void renomear(ResolveInfo r) {
        EditText e = new EditText(this);
        e.setText(nome(r)); e.setSelectAllOnFocus(true); e.setTextColor(Cores.TEXTO);
        new AlertDialog.Builder(this).setTitle("renomear").setView(e)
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
        t.setTypeface(Typeface.create("sans-serif", negrito ? Typeface.BOLD : Typeface.NORMAL));
        return t;
    }
}
