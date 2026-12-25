package com.eclipseninja.launcher;

import android.content.Context;
import android.graphics.*;
import android.os.SystemClock;
import android.view.*;
import android.webkit.WebView;

/* Camada sobre o jogo: toque corrigido (0), mouse virtual (1) ou toque original (2).
   Antes de clicar, move o "mouse" ate o ponto, para o Flash reconhecer o botao. */
class Mouse extends View {
    static final int CORRIGIDO = 0, VIRTUAL = 1, ORIGINAL = 2;
    private final WebView web;
    private int modo;
    private final float dp;
    private final Paint tinta = new Paint(Paint.ANTI_ALIAS_FLAG);
    private float cx = -1, cy, ax, ay, ix, iy, px, py, rolagemY;
    private long inicio, quando;
    private boolean apertado, pendente, moveu, rolando;

    Mouse(Context c, WebView w) {
        super(c);
        web = w;
        dp = c.getResources().getDisplayMetrics().density;
    }

    void modo(int m) {
        soltarTudo();
        modo = m;
        invalidate();
    }

    private void soltarTudo() {
        removeCallbacks(apertar);
        removeCallbacks(soltar);
        removeCallbacks(segurar);
        pendente = false;
        if (apertado) toque(MotionEvent.ACTION_CANCEL);
    }

    private void toque(int acao) {
        long agora = SystemClock.uptimeMillis();
        if (acao == MotionEvent.ACTION_DOWN) { quando = agora; apertado = true; web.requestFocus(); }
        MotionEvent e = MotionEvent.obtain(quando, agora, acao, px, py, 0);
        e.setSource(InputDevice.SOURCE_TOUCHSCREEN);
        web.dispatchTouchEvent(e);
        e.recycle();
        if (acao == MotionEvent.ACTION_UP || acao == MotionEvent.ACTION_CANCEL) apertado = false;
    }

    private void generico(int acao, float rolar) {
        MotionEvent.PointerProperties p = new MotionEvent.PointerProperties();
        p.id = 0;
        p.toolType = MotionEvent.TOOL_TYPE_MOUSE;
        MotionEvent.PointerCoords c = new MotionEvent.PointerCoords();
        c.x = px;
        c.y = py;
        c.setAxisValue(MotionEvent.AXIS_VSCROLL, rolar);
        long agora = SystemClock.uptimeMillis();
        MotionEvent e = MotionEvent.obtain(agora, agora, acao, 1, new MotionEvent.PointerProperties[] {p},
                new MotionEvent.PointerCoords[] {c}, 0, 0, 1f, 1f, 0, 0, InputDevice.SOURCE_MOUSE, 0);
        web.dispatchGenericMotionEvent(e);
        e.recycle();
    }

    private void pairar(float x, float y) {
        px = x;
        py = y;
        generico(MotionEvent.ACTION_HOVER_MOVE, 0);
    }

    private final Runnable apertar = new Runnable() {
        @Override public void run() { pendente = false; toque(MotionEvent.ACTION_DOWN); }
    };
    private final Runnable soltar = new Runnable() {
        @Override public void run() {
            if (pendente) { removeCallbacks(apertar); apertar.run(); }
            if (apertado) toque(MotionEvent.ACTION_UP);
        }
    };
    /* Modo mouse: segurar o dedo parado prende o botao, para arrastar itens. */
    private final Runnable segurar = new Runnable() {
        @Override public void run() {
            pairar(cx, cy);
            toque(MotionEvent.ACTION_DOWN);
            performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
            invalidate();
        }
    };

    @Override public boolean onTouchEvent(MotionEvent e) {
        if (modo == ORIGINAL) return false;
        if (modo == CORRIGIDO) corrigido(e);
        else virtual(e);
        return true;
    }

    private void corrigido(MotionEvent e) {
        int a = e.getActionMasked();
        if (a == MotionEvent.ACTION_DOWN) {
            /* termina o clique anterior antes de comecar outro */
            removeCallbacks(soltar);
            if (pendente || apertado) soltar.run();
            ix = e.getX();
            iy = e.getY();
            moveu = false;
            pairar(ix, iy);
            pendente = true;
            postDelayed(apertar, 90);
        } else if (a == MotionEvent.ACTION_MOVE) {
            if (Math.abs(e.getX() - ix) > 10 * dp || Math.abs(e.getY() - iy) > 10 * dp) moveu = true;
            if (moveu && apertado) { px = e.getX(); py = e.getY(); toque(MotionEvent.ACTION_MOVE); }
        } else if (a == MotionEvent.ACTION_UP) {
            postDelayed(soltar, pendente ? 170 : 40);
        } else if (a == MotionEvent.ACTION_CANCEL) {
            soltarTudo();
        }
    }

    private void virtual(MotionEvent e) {
        int a = e.getActionMasked();
        if (a == MotionEvent.ACTION_DOWN) {
            removeCallbacks(soltar);
            if (pendente || apertado) soltar.run();
            ax = ix = e.getX();
            ay = iy = e.getY();
            inicio = SystemClock.uptimeMillis();
            moveu = rolando = false;
            postDelayed(segurar, 450);
        } else if (a == MotionEvent.ACTION_POINTER_DOWN) {
            removeCallbacks(segurar);
            if (apertado) toque(MotionEvent.ACTION_UP);
            rolando = true;
            rolagemY = e.getY(0);
        } else if (a == MotionEvent.ACTION_MOVE) {
            if (rolando) {
                float d = e.getY(0) - rolagemY;
                if (e.getPointerCount() > 1 && Math.abs(d) > 24 * dp) {
                    px = cx; py = cy;
                    generico(MotionEvent.ACTION_SCROLL, d > 0 ? 1 : -1);
                    rolagemY = e.getY(0);
                }
                return;
            }
            if (Math.abs(e.getX() - ix) > 8 * dp || Math.abs(e.getY() - iy) > 8 * dp) {
                moveu = true;
                removeCallbacks(segurar);
            }
            if (moveu) {
                cx = Math.max(0, Math.min(getWidth() - 1, cx + (e.getX() - ax) * 1.3f));
                cy = Math.max(0, Math.min(getHeight() - 1, cy + (e.getY() - ay) * 1.3f));
                if (apertado) { px = cx; py = cy; toque(MotionEvent.ACTION_MOVE); }
                else pairar(cx, cy);
                invalidate();
            }
            ax = e.getX();
            ay = e.getY();
        } else if (a == MotionEvent.ACTION_UP) {
            removeCallbacks(segurar);
            if (apertado) toque(MotionEvent.ACTION_UP);
            else if (!moveu && !rolando && SystemClock.uptimeMillis() - inicio < 450) {
                pairar(cx, cy);
                pendente = true;
                postDelayed(apertar, 90);
                postDelayed(soltar, 180);
            }
            invalidate();
        } else if (a == MotionEvent.ACTION_CANCEL) {
            soltarTudo();
        }
    }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
        if (cx < 0 || cx >= w || cy >= h) { cx = w / 2f; cy = h / 2f; }
    }

    @Override protected void onDraw(Canvas c) {
        if (modo != VIRTUAL) return;
        Path p = new Path();
        float[][] v = {{0, 0}, {0, 20}, {5, 15}, {9, 23}, {13, 21}, {9, 14}, {15, 14}};
        p.moveTo(cx, cy);
        for (int i = 1; i < v.length; i++) p.lineTo(cx + v[i][0] * dp, cy + v[i][1] * dp);
        p.close();
        tinta.setStyle(Paint.Style.FILL);
        tinta.setColor(apertado ? 0xFFFFC107 : Color.WHITE);
        c.drawPath(p, tinta);
        tinta.setStyle(Paint.Style.STROKE);
        tinta.setStrokeWidth(1.5f * dp);
        tinta.setColor(Color.BLACK);
        c.drawPath(p, tinta);
    }
}
