package dev.seunome.launcher;

import java.util.Calendar;
import java.util.HashMap;
import java.util.Map;

/** Feriados nacionais do Brasil calculados no próprio app (sem internet e sem depender da agenda). */
class Feriados {
    /** chave "mês-dia" (mês de 0 a 11, como o Calendar) → nome */
    static Map<String, String> doAno(int ano) {
        Map<String, String> f = new HashMap<>();
        f.put("0-1", "Confraternização Universal");
        f.put("3-21", "Tiradentes");
        f.put("4-1", "Dia do Trabalho");
        f.put("8-7", "Independência do Brasil");
        f.put("9-12", "Nossa Senhora Aparecida");
        f.put("10-2", "Finados");
        f.put("10-15", "Proclamação da República");
        if (ano >= 2024) f.put("10-20", "Consciência Negra");
        f.put("11-25", "Natal");
        Calendar p = pascoa(ano);
        poe(f, p, -48, "Carnaval");
        poe(f, p, -47, "Carnaval");
        poe(f, p, -2, "Sexta-feira Santa");
        poe(f, p, 0, "Páscoa");
        poe(f, p, 60, "Corpus Christi");
        return f;
    }

    static void poe(Map<String, String> f, Calendar pascoa, int dias, String nome) {
        Calendar c = (Calendar) pascoa.clone();
        c.add(Calendar.DAY_OF_MONTH, dias);
        f.put(c.get(Calendar.MONTH) + "-" + c.get(Calendar.DAY_OF_MONTH), nome);
    }

    /** domingo de Páscoa (algoritmo de Meeus/Jones/Butcher, calendário gregoriano) */
    static Calendar pascoa(int ano) {
        int a = ano % 19, b = ano / 100, c = ano % 100, d = b / 4, e = b % 4, f = (b + 8) / 25, g = (b - f + 1) / 3;
        int h = (19 * a + b - d - g + 15) % 30, i = c / 4, k = c % 4, l = (32 + 2 * e + 2 * i - h - k) % 7, m = (a + 11 * h + 22 * l) / 451;
        int mes = (h + l - 7 * m + 114) / 31, dia = (h + l - 7 * m + 114) % 31 + 1;
        Calendar p = Calendar.getInstance();
        p.clear();
        p.set(ano, mes - 1, dia);
        return p;
    }

    /** teste: java src/dev/seunome/launcher/Feriados.java */
    public static void main(String[] x) {
        int[][] pascoas = {{2024, 2, 31}, {2025, 3, 20}, {2026, 3, 5}, {2027, 2, 28}};
        for (int[] t : pascoas) {
            Calendar p = pascoa(t[0]);
            if (p.get(Calendar.MONTH) != t[1] || p.get(Calendar.DAY_OF_MONTH) != t[2]) throw new AssertionError("páscoa " + t[0]);
        }
        Map<String, String> f = doAno(2026);
        if (!"Carnaval".equals(f.get("1-17")) || !"Sexta-feira Santa".equals(f.get("3-3")) || !"Corpus Christi".equals(f.get("5-4")))
            throw new AssertionError("móveis 2026: " + f);
        System.out.println("ok: feriados");
    }
}
