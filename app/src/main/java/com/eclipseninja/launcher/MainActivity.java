package com.eclipseninja.launcher;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.os.*;
import android.view.*;
import android.webkit.*;
import android.widget.*;

public class MainActivity extends Activity {
    private static final String PADRAO = "https://eclipseninja-teste.duckdns.org/launcher/jogar/";
    private static final String UA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0 Safari/537.36";
    /* Pede ao Ruffle para escalar o jogo, mesmo que o SWF peça tamanho fixo. */
    private static final String CONFIG = "(function(){var F={scale:'showAll',forceScale:true,letterbox:'on',contextMenu:'off'};"
            + "var r=window.RufflePlayer||{};if(r.__f)return;r.__f=1;var c=Object.assign({},r.config,F);"
            + "Object.defineProperty(r,'config',{configurable:true,get:function(){return c},"
            + "set:function(v){c=Object.assign({},v,F)}});window.RufflePlayer=r;})();";
    /* O jogo recebe uma area maior (altura/k) e e reduzido por k: mostra mais, sem borda.
       Automatico: garante 600 px de altura para o jogo. */
    private static final String FIT = "(function(K){function f(d,top){var w=d.defaultView;"
            + "var p=d.querySelector('ruffle-player,ruffle-embed,ruffle-object,object,embed');var fr=false;"
            + "if(!p){var i=d.querySelector('iframe');try{if(i&&f(i.contentDocument,false)){p=i;fr=true}}catch(e){}}if(!p)return false;"
            + "for(var e=p.parentElement;e;e=e.parentElement)e.style.setProperty('transform','none','important');"
            + "var W=w.innerWidth,H=w.innerHeight,k=top?(K>0?K:Math.min(1,H/600)):1;"
            + "var c={position:'fixed',left:'0',top:'0',width:(W/k)+'px',height:(H/k)+'px','max-width':'none','max-height':'none',"
            + "'min-width':'0','min-height':'0',margin:'0',border:'0',transform:'scale('+k+')','transform-origin':'0 0','z-index':'2147483646'};"
            + "for(var n in c)p.style.setProperty(n,c[n],'important');"
            + "d.documentElement.style.overflow='hidden';return true}return f(document,true)})";

    private final Handler handler = new Handler(Looper.getMainLooper());
    private SharedPreferences prefs;
    private WebView web;

    private Login login;
    private Mouse mouse;
    /* So na memoria: serve para entrar de novo se o jogo travar e a tela reiniciar. */
    private static String[] voltar;
    private static long ultimaTrava;
    private String[] conta;
    private boolean entrando, jogando;
    private String[] ultima;
    private int sumiu, quedas;
    private long primeiraQueda;

    /* O jogo sumiu (voltou para outra pagina): entra de novo, no maximo 3 vezes em 3 minutos. */
    private void reconectar() {
        jogando = false;
        sumiu = 0;
        long agora = SystemClock.elapsedRealtime();
        if (agora - primeiraQueda > 180000) { primeiraQueda = agora; quedas = 0; }
        login.setVisibility(View.VISIBLE);
        if (ultima == null || ++quedas > 3) {
            aviso("A conexão caiu. Entre novamente.");
            return;
        }
        conta = ultima;
        entrando = true;
        login.carregando(true);
        handler.postDelayed(demora, 30000);
        web.loadUrl(prefs.getString("url", PADRAO));
    }

    /* Se o jogo nao aparecer a tempo, mostra a pagina para dar para ver o motivo. */
    private final Runnable demora = new Runnable() {
        @Override public void run() { liberar(); aviso("O jogo demorou. Veja a página ou toque em ☰"); }
    };

    private void liberar() {
        entrando = false;
        handler.removeCallbacks(demora);
        login.carregando(false);
        login.setVisibility(View.GONE);
    }

    /* Preenche o login da pagina uma vez, somente no servidor do jogo. */
    private void preencher() {
        String u = web.getUrl();
        if (conta == null || u == null || !u.startsWith("https://eclipseninja-teste.duckdns.org/")) return;
        String js = "(function(u,s){var p=document.querySelector('input[type=password]');if(!p)return false;"
                + "var f=p.form||document;var n=f.querySelector('input[type=text],input[type=email],input:not([type])');if(!n)return false;"
                + "n.value=u;p.value=s;[n,p].forEach(function(e){e.dispatchEvent(new Event('input',{bubbles:true}));"
                + "e.dispatchEvent(new Event('change',{bubbles:true}))});"
                + "var b=f.querySelector('button,input[type=submit]');if(b)b.click();else if(p.form)p.form.submit();return true})("
                + org.json.JSONObject.quote(conta[0]) + "," + org.json.JSONObject.quote(conta[1]) + ")";
        web.evaluateJavascript(js, new ValueCallback<String>() {
            @Override public void onReceiveValue(String v) { if ("true".equals(v)) conta = null; }
        });
    }

    private final Runnable vigia = new Runnable() {
        @Override public void run() {
            web.evaluateJavascript(FIT + "(" + prefs.getFloat("k", 0f) + ")", new ValueCallback<String>() {
                @Override public void onReceiveValue(String v) {
                    boolean achou = "true".equals(v);
                    if (entrando && achou) { liberar(); jogando = true; sumiu = 0; }
                    else if (jogando) {
                        sumiu = achou ? 0 : sumiu + 1;
                        if (sumiu >= 2) reconectar();
                    }
                }
            });
            String px = pixels();
            if (px.length() > 0) web.evaluateJavascript(px, null);
            preencher();
            handler.postDelayed(this, entrando ? 700 : 3000);
        }
    };

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = getSharedPreferences("launcher", MODE_PRIVATE);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        if (Build.VERSION.SDK_INT >= 28) {
            WindowManager.LayoutParams lp = getWindow().getAttributes();
            lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
            getWindow().setAttributes(lp);
        }
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);
        web = new WebView(this);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setUseWideViewPort(true);
        s.setLoadWithOverviewMode(true);
        s.setSupportZoom(true);
        s.setBuiltInZoomControls(true);
        s.setDisplayZoomControls(false);
        s.setUserAgentString(UA);
        CookieManager.getInstance().setAcceptCookie(true);
        web.setWebChromeClient(new WebChromeClient());
        web.setWebViewClient(new WebViewClient() {
            @Override public void onPageStarted(WebView v, String u, Bitmap i) { v.evaluateJavascript(config(), null); }
            @Override public void onPageFinished(WebView v, String u) { v.evaluateJavascript(config(), null); preencher(); }
            @Override public boolean onRenderProcessGone(WebView v, RenderProcessGoneDetail d) {
                /* Travou: passa para SUPER LEVE e entra de novo (no maximo uma vez por minuto). */
                long agora = SystemClock.elapsedRealtime();
                voltar = ultimaTrava == 0 || agora - ultimaTrava > 60000 ? ultima : null;
                ultimaTrava = agora;
                prefs.edit().putInt("d", 0).apply();
                handler.removeCallbacks(vigia);
                handler.removeCallbacks(demora);
                recreate();
                return true;
            }
        });
        root.addView(web, new FrameLayout.LayoutParams(-1, -1));
        mouse = new Mouse(this, web);
        mouse.modo(prefs.getInt("controle", Mouse.CORRIGIDO));
        root.addView(mouse, new FrameLayout.LayoutParams(-1, -1));
        Button menu = new Button(this);
        menu.setText("☰");
        menu.setAlpha(0.6f);
        menu.setTextColor(Color.WHITE);
        menu.setBackground(caixa(0x99812033, 0xAAC0264A, 24));
        menu.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { menu(); }
        });
        root.addView(menu, new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.LEFT));
        arrastavel(menu, "m", 0f);
        final Button troca = new Button(this);
        troca.setText("\uD83D\uDDB1");
        troca.setAlpha(0.6f);
        troca.setBackground(caixa(0x99812033, 0xAAC0264A, 24));
        troca.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                controle(prefs.getInt("controle", Mouse.CORRIGIDO) == Mouse.VIRTUAL ? Mouse.CORRIGIDO : Mouse.VIRTUAL);
            }
        });
        root.addView(troca, new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.LEFT));
        arrastavel(troca, "t", 60 * getResources().getDisplayMetrics().density);
        web.setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_IMPORTANT, false);
        login = new Login(this, prefs, new Login.Acoes() {
            @Override public void entrar(String u, String s) {
                conta = ultima = new String[] {u, s};
                jogando = false;
                quedas = 0;
                entrando = true;
                handler.removeCallbacks(demora);
                handler.postDelayed(demora, 30000);
                ((android.view.inputmethod.InputMethodManager) getSystemService(INPUT_METHOD_SERVICE))
                        .hideSoftInputFromWindow(login.getWindowToken(), 0);
                if (u.equals(prefs.getString("ultimo", "")) && web.getUrl() != null) {
                    preencher();
                } else {
                    prefs.edit().putString("ultimo", u).apply();
                    CookieManager.getInstance().removeAllCookies(new ValueCallback<Boolean>() {
                        @Override public void onReceiveValue(Boolean x) { web.loadUrl(prefs.getString("url", PADRAO)); }
                    });
                }
                imersivo();
            }
            @Override public void novidades() { aviso("Novidades: ainda sem endereço configurado"); }
            @Override public void reparar() { web.clearCache(true); web.reload(); aviso("Cache do jogo limpo"); }
            @Override public void configurar() { menu(); }
        });
        root.addView(login, new FrameLayout.LayoutParams(-1, -1));
        setContentView(root);
        menu.bringToFront();
        troca.bringToFront();
        if (voltar != null) {
            conta = ultima = voltar;
            voltar = null;
            entrando = true;
            login.carregando(true);
            handler.postDelayed(demora, 30000);
            aviso("O jogo travou. Entrando de novo no modo SUPER LEVE");
        }
        web.loadUrl(prefs.getString("url", PADRAO));
        handler.postDelayed(vigia, 1500);
    }

    /* passo 0 = automatico */
    private void tamanho(float passo) {
        float k = prefs.getFloat("k", 0f);
        if (k == 0f) k = 0.75f;
        k = passo == 0f ? 0f : Math.max(0.4f, Math.min(1.4f, k + passo));
        prefs.edit().putFloat("k", k).apply();
        String t = k == 0f ? "Automático" : "Tamanho do jogo: " + Math.round(k * 100) + "%";
        Toast.makeText(this, t, Toast.LENGTH_SHORT).show();
    }

    private void menu() {
        final String[] op = {"Jogo maior", "Jogo menor (mostra mais)", "Automático (recomendado)", "Recarregar", "Trocar endereço", "Desempenho: " + QUALIDADES[qualidade()], "Controle: " + CONTROLES[prefs.getInt("controle", Mouse.CORRIGIDO)]};
        final Dialog d = new Dialog(this);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout painel = new LinearLayout(this);
        painel.setOrientation(LinearLayout.VERTICAL);
        painel.setPadding(30, 24, 30, 24);
        painel.setBackground(caixa(0xD9120A0E, 0xFF812033, 36));
        TextView titulo = linha("Eclipse Ninja", 20, 0xFFF4ECEC);
        titulo.setTypeface(Typeface.SERIF);
        painel.addView(titulo);
        for (int n = 0; n < op.length; n++) {
            final int i = n;
            TextView t = linha(op[n], 15, 0xFFF4ECEC);
            t.setBackground(caixa(0x66812033, 0x66C0264A, 16));
            t.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    d.dismiss();
                    if (i == 0) tamanho(0.05f);
                else if (i == 1) tamanho(-0.05f);
                else if (i == 2) tamanho(0f);
                else if (i == 3) web.reload();
                else if (i == 4) endereco();
                else if (i == 5) {
                    prefs.edit().putInt("d", (qualidade() + 2) % 3).apply();
                    web.reload();
                    aviso("Desempenho: " + QUALIDADES[qualidade()]);
                }
                else controle((prefs.getInt("controle", Mouse.CORRIGIDO) + 1) % 3);
                imersivo();
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.topMargin = 12;
            painel.addView(t, lp);
        }
        ScrollView rolagem = new ScrollView(this);
        rolagem.addView(painel);
        d.setContentView(rolagem);
        d.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
        d.getWindow().setDimAmount(0.25f);
        d.show();
        d.getWindow().setLayout((int) (280 * getResources().getDisplayMetrics().density), -2);
    }

    private android.graphics.drawable.GradientDrawable caixa(int cor, int borda, int raio) {
        android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable();
        g.setColor(cor); g.setStroke(2, borda); g.setCornerRadius(raio);
        return g;
    }

    private TextView linha(String texto, int sp, int cor) {
        TextView t = new TextView(this);
        t.setText(texto); t.setTextSize(sp); t.setTextColor(cor);
        t.setGravity(Gravity.CENTER); t.setPadding(16, 18, 16, 18);
        return t;
    }

    private static final String[] QUALIDADES = {"SUPER LEVE", "LEVE", "BONITO"};
    private static final String[] CONTROLES = {"TOQUE CORRIGIDO", "MOUSE", "TOQUE ORIGINAL"};

    private int qualidade() { return prefs.getInt("d", 1); }

    private void controle(int m) {
        prefs.edit().putInt("controle", m).apply();
        mouse.modo(m);
        aviso("Controle: " + CONTROLES[m]);
    }

    /* Quantos pixels desenhar. O jogo e ampliado por 1/k e depois reduzido, entao
       multiplicar por k evita desenhar pixels que a tela nem mostra. */
    private String pixels() {
        int q = qualidade();
        if (q == 2) return "";
        return "(function(F,K){function f(w){try{Object.defineProperty(w,'devicePixelRatio',{configurable:true,get:function(){"
                + "return F*(K>0?K:Math.min(1,window.innerHeight/600))}});for(var i=0;i<w.frames.length;i++)f(w.frames[i])}catch(e){}}"
                + "f(window)})(" + (q == 0 ? "0.7" : "1") + "," + prefs.getFloat("k", 0f) + ");";
    }

    private String config() {
        if (qualidade() == 2) return CONFIG.replace("letterbox:'on'", "letterbox:'on',quality:'high'");
        return pixels() + CONFIG.replace("letterbox:'on'", "letterbox:'on',quality:'low',preferredRenderer:'webgl',logLevel:'error'");
    }

    /* Arrastar move o botao; um toque abre o menu. A posicao fica salva. */
    private void arrastavel(final View b, final String chave, float yInicial) {
        b.setX(prefs.getFloat(chave + "x", 0f));
        b.setY(prefs.getFloat(chave + "y", yInicial));
        b.setOnTouchListener(new View.OnTouchListener() {
            float x, y, bx, by;
            boolean moveu;
            @Override public boolean onTouch(View v, MotionEvent e) {
                if (e.getAction() == MotionEvent.ACTION_DOWN) {
                    x = e.getRawX(); y = e.getRawY(); bx = v.getX(); by = v.getY(); moveu = false;
                } else if (e.getAction() == MotionEvent.ACTION_MOVE) {
                    float dx = e.getRawX() - x, dy = e.getRawY() - y;
                    if (Math.abs(dx) > 15 || Math.abs(dy) > 15) moveu = true;
                    if (moveu) {
                        View pai = (View) v.getParent();
                        v.setX(Math.max(0, Math.min(pai.getWidth() - v.getWidth(), bx + dx)));
                        v.setY(Math.max(0, Math.min(pai.getHeight() - v.getHeight(), by + dy)));
                    }
                } else if (e.getAction() == MotionEvent.ACTION_UP) {
                    if (moveu) prefs.edit().putFloat(chave + "x", v.getX()).putFloat(chave + "y", v.getY()).apply();
                    else v.performClick();
                }
                return true;
            }
        });
    }

    private void endereco() {
        final EditText campo = new EditText(this);
        campo.setSingleLine();
        campo.setText(prefs.getString("url", PADRAO));
        new AlertDialog.Builder(this).setTitle("Endereço do jogo").setView(campo)
            .setPositiveButton("Abrir", new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface d, int w) {
                    String u = campo.getText().toString().trim();
                    if (!u.startsWith("https://")) u = PADRAO;
                    prefs.edit().putString("url", u).apply();
                    web.loadUrl(u);
                }
            }).show();
    }

    private void aviso(String t) { Toast.makeText(this, t, Toast.LENGTH_SHORT).show(); }

    private void imersivo() {
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
            | View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
            | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
    }

    @Override public void onWindowFocusChanged(boolean f) { super.onWindowFocusChanged(f); if (f) imersivo(); }
    @Override public void onBackPressed() { menu(); }
    @Override protected void onDestroy() { handler.removeCallbacks(vigia); web.destroy(); super.onDestroy(); }
}
