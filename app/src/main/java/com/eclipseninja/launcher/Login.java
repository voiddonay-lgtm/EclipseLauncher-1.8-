package com.eclipseninja.launcher;

import android.content.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.view.*;
import android.view.inputmethod.EditorInfo;
import android.widget.*;

/* Tela inicial. Coordenadas medidas no print (1080 x 639). */
class Login extends FrameLayout {
    interface Acoes { void entrar(String u, String s); void novidades(); void reparar(); void configurar(); }

    private final FrameLayout caixa;
    private final TextView botao, status;
    private final ProgressBar barra;

    Login(Context c, final SharedPreferences prefs, final Acoes acoes) {
        super(c);
        setClickable(true);
        ImageView fundo = new ImageView(c);
        fundo.setImageResource(R.drawable.fundo);
        fundo.setScaleType(ImageView.ScaleType.CENTER_CROP);
        addView(fundo, new LayoutParams(-1, -1));
        caixa = new FrameLayout(c);
        addView(caixa, new LayoutParams(1080, 639));

        View painel = new View(c);
        GradientDrawable g = new GradientDrawable();
        g.setColor(0xB3120A0E); g.setCornerRadius(24); g.setStroke(1, 0xFF4A1C28);
        painel.setBackground(g);
        por(painel, 380, 287, 333, 298);
        texto("Eclipse Ninja", 34, 0xFFF4ECEC, Gravity.CENTER, 380, 282, 333, 46).setTypeface(Typeface.SERIF);
        texto("Usuário", 13, 0xFFB9A9AE, Gravity.LEFT, 415, 337, 200, 18);
        final EditText usuario = campo(355);
        texto("Senha", 13, 0xFFB9A9AE, Gravity.LEFT, 415, 401, 200, 18);
        final EditText senha = campo(419);
        senha.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        senha.setImeOptions(EditorInfo.IME_ACTION_DONE | EditorInfo.IME_FLAG_NO_EXTRACT_UI);

        View faixa = new View(c);
        faixa.setBackgroundColor(0xFF22131A);
        por(faixa, 415, 460, 262, 26);
        final TextView salvar = texto("", 13, 0xFFF4ECEC, Gravity.LEFT, 415, 460, 190, 26);
        salvar.setPadding(8, 0, 0, 0);
        final boolean[] marcado = { prefs.contains("usuario") };
        final Runnable pintar = new Runnable() { public void run() {
            salvar.setText((marcado[0] ? "\u2611" : "\u2610") + "  Salvar login e senha");
        } };
        pintar.run();
        clique(salvar, new Runnable() { public void run() { marcado[0] = !marcado[0]; pintar.run(); } });
        usuario.setText(prefs.getString("usuario", ""));
        senha.setText(prefs.getString("senha", ""));

        clique(texto("Esquecer", 12, 0xFFC0264A, Gravity.CENTER, 615, 460, 62, 26), new Runnable() { public void run() {
            prefs.edit().remove("usuario").remove("senha").apply();
            usuario.setText(""); senha.setText(""); marcado[0] = false; pintar.run();
        } });
        final TextView entrar = botao = texto("Entrar", 14, 0xFFFFFFFF, Gravity.CENTER, 415, 489, 262, 34);
        entrar.setBackgroundColor(0xFF812033);
        clique(entrar, new Runnable() { public void run() {
            String u = usuario.getText().toString().trim(), s = senha.getText().toString();
            if (u.length() == 0 || s.length() == 0) {
                Toast.makeText(getContext(), "Preencha usuário e senha", Toast.LENGTH_SHORT).show();
                return;
            }
            if (marcado[0]) prefs.edit().putString("usuario", u).putString("senha", s).apply();
            else prefs.edit().remove("usuario").remove("senha").apply();
            carregando(true);
            acoes.entrar(u, s);
        } });
        clique(texto("Novidades", 13, 0xFFFFFFFF, Gravity.CENTER, 410, 536, 76, 28), new Runnable() { public void run() { acoes.novidades(); } });
        clique(texto("Reparar cliente", 13, 0xFFFFFFFF, Gravity.CENTER, 494, 536, 104, 28), new Runnable() { public void run() { acoes.reparar(); } });
        clique(texto("Configurar", 13, 0xFFFFFFFF, Gravity.CENTER, 606, 536, 76, 28), new Runnable() { public void run() { acoes.configurar(); } });
        status = texto("Carregando o jogo...", 14, 0xFFF4ECEC, Gravity.CENTER, 380, 590, 333, 22);
        barra = new ProgressBar(c, null, android.R.attr.progressBarStyleHorizontal);
        barra.setIndeterminate(true);
        barra.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(0xFFC0264A));
        por(barra, 415, 612, 262, 10);
        carregando(false);
    }

    void carregando(boolean sim) {
        botao.setEnabled(!sim);
        botao.setText(sim ? "Entrando..." : "Entrar");
        status.setVisibility(sim ? View.VISIBLE : View.GONE);
        barra.setVisibility(sim ? View.VISIBLE : View.GONE);
    }

    private void por(View v, int x, int y, int w, int h) {
        LayoutParams p = new LayoutParams(w, h);
        p.leftMargin = x; p.topMargin = y;
        caixa.addView(v, p);
    }

    private TextView texto(String t, int tam, int cor, int grav, int x, int y, int w, int h) {
        TextView v = new TextView(getContext());
        v.setText(t); v.setTextSize(0, tam); v.setTextColor(cor);
        v.setGravity(grav | Gravity.CENTER_VERTICAL);
        por(v, x, y, w, h);
        return v;
    }

    private EditText campo(int y) {
        EditText e = new EditText(getContext());
        GradientDrawable g = new GradientDrawable();
        g.setColor(0xFF28171F); g.setStroke(1, 0xFF4B303A);
        e.setBackground(g);
        e.setTextColor(0xFFFFFFFF); e.setTextSize(0, 15);
        e.setSingleLine(); e.setPadding(10, 0, 10, 0);
        e.setImeOptions(EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        por(e, 415, y, 262, 35);
        return e;
    }

    private void clique(View v, final Runnable r) {
        v.setOnClickListener(new OnClickListener() { @Override public void onClick(View x) { r.run(); } });
    }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        float e = Math.min(w / 1080f, h / 639f);
        caixa.setPivotX(0); caixa.setPivotY(0);
        caixa.setScaleX(e); caixa.setScaleY(e);
        caixa.setTranslationX((w - 1080 * e) / 2);
        caixa.setTranslationY((h - 639 * e) / 2 - 114 * e);
    }
}
