package dev.seunome.launcher;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;

/** Todas as cores do launcher num lugar só: troque aqui pra mudar o visual inteiro. */
class Cores {
    static final int FUNDO = 0xFF15161E;     // fundo da tela
    static final int CARTAO = 0xE61E1F2B;    // cartões e janelas (com transparência)
    static final int BORDA = 0xFF2E3042;
    static final int TEXTO = 0xFFE6E8F0;
    static final int SUB = 0xFF9AA0B4;       // textos secundários
    static final int DESTAQUE = 0xFF89B4FA;  // botões, bordas ativas, títulos
    static final int PERIGO = 0xFFF38BA8;    // desinstalar, remover
    static final int VERDE = 0xFFA6E3A1, AMARELO = 0xFFF9E2AF, ROXO = 0xFFCBA6F7;  // ícones das opções
    static final int FOLHA = 0xFF1E1F2B;     // janelas (menu de app, editor)

    /** retângulo arredondado com borda opcional (raio e borda em dp) */
    static GradientDrawable cartao(Context c, int fundo, int borda, float raio) {
        float d = c.getResources().getDisplayMetrics().density;
        GradientDrawable g = new GradientDrawable();
        g.setColor(fundo);
        g.setCornerRadius(raio * d);
        if (borda != 0) g.setStroke(Math.max(1, Math.round(d)), borda);
        return g;
    }
}
