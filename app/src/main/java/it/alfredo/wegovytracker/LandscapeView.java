package it.alfredo.wegovytracker;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.view.View;

/**
 * Il "paesaggio" in cima alle schermate: sopra il cielo colorato (sfondo del contenitore),
 * sotto il terreno, che è lo sfondo della pagina. Il profilo del terreno è un dato vero:
 * il peso che scende, le calorie che salgono a ogni pasto, i gradini della dose.
 */
public class LandscapeView extends View {
    private static final int HILL = 0, CURVE = 1, STEPS = 2, WATER = 3;
    private int mode = HILL;
    private final int ground, line, ink;

    // CURVE: x 0..1 (tempo), kg; da todayIndex in poi è previsione
    private float[] xs = new float[0], vals = new float[0];
    private int todayIndex;
    private final Rect sky = new Rect(), soil = new Rect();
    // STEPS: x 0..1 in cui cambia il livello, livello 0..1, etichetta (anche null)
    private float start;
    private String[] labels;
    private float goal = -1;
    private String goalLabel;
    // WATER
    private float level;

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), stroke = new Paint(Paint.ANTI_ALIAS_FLAG),
            dash = new Paint(Paint.ANTI_ALIAS_FLAG), text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float d;
    private int side = 24; // margine laterale del testo, in dp

    public LandscapeView(Context ctx, int ground, int line, int ink) {
        super(ctx);
        this.ground = ground; this.line = line; this.ink = ink;
        d = getResources().getDisplayMetrics().density;
        stroke.setStyle(Paint.Style.STROKE); stroke.setColor(line); stroke.setStrokeWidth(6 * d);
        stroke.setStrokeJoin(Paint.Join.ROUND); stroke.setStrokeCap(Paint.Cap.ROUND);
        dash.setStyle(Paint.Style.STROKE); dash.setColor(line); dash.setStrokeWidth(4 * d);
        dash.setStrokeCap(Paint.Cap.ROUND);
        dash.setPathEffect(new DashPathEffect(new float[]{1, 10 * d}, 0));
        text.setTextSize(14 * d); text.setColor(ink);
    }

    void setSide(int dp) { side = dp; invalidate(); }
    void setLabelTypeface(Typeface t) { text.setTypeface(t); }

    /** Peso nel tempo. x crescente 0..1; gli elementi dopo todayIndex sono la previsione. */
    void setCurve(float[] x, float[] kg, int todayIndex) {
        mode = CURVE; xs = x; vals = kg; this.todayIndex = todayIndex; invalidate();
    }

    /** Zone occupate dai testi: la curva passa sotto quella in cielo e sopra quella nel terreno. */
    void setObstacles(Rect inSky, Rect inGround) {
        sky.set(inSky); soil.set(inGround); invalidate();
    }

    /** Gradini: parte dal livello start e a ogni x passa al livello indicato (0 = base, 1 = cima). */
    void setSteps(float start, float[] x, float[] levels, String[] labels, float goal, String goalLabel) {
        mode = STEPS; this.start = start; xs = x; vals = levels; this.labels = labels;
        this.goal = goal; this.goalLabel = goalLabel; invalidate();
    }

    /** Livello dell'acqua 0..1. */
    void setWater(float level) { mode = WATER; this.level = Math.max(0, Math.min(1, level)); invalidate(); }

    @Override protected void onDraw(Canvas c) {
        super.onDraw(c);
        if (getWidth() == 0 || getHeight() == 0) return;
        switch (mode) {
            case CURVE: drawCurve(c); break;
            case STEPS: drawSteps(c); break;
            case WATER: drawWater(c); break;
            default: drawHill(c, 0.25f, 0.8f, true);
        }
    }

    private void drawGround(Canvas c, Path edge, float endX) {
        Path g = new Path(edge);
        g.lineTo(endX, getHeight() + 1); g.lineTo(-8 * d, getHeight() + 1); g.close();
        fill.setColor(ground);
        c.drawPath(g, fill);
    }

    private void drawHill(Canvas c, float from, float to, boolean withLine) {
        float w = getWidth(), h = getHeight();
        Path p = new Path();
        p.moveTo(-8 * d, h * from);
        p.cubicTo(w * 0.22f, h * (from - 0.12f), w * 0.34f, h * to, w * 0.58f, h * (to - 0.12f));
        p.cubicTo(w * 0.76f, h * (to - 0.24f), w * 0.84f, h * to, w + 8 * d, h * (to - 0.04f));
        drawGround(c, p, w + 8 * d);
        if (withLine) c.drawPath(p, stroke);
    }

    private void drawWater(Canvas c) {
        float w = getWidth(), h = getHeight(), bottom = h - 26 * d, top = 12 * d;
        float y = bottom - (bottom - top) * level;
        Path p = new Path();
        float a = 5 * d, wave = w / 3f;
        p.moveTo(-8 * d, y);
        for (float x = -8 * d; x < w + 8 * d; x += wave) {
            p.cubicTo(x + wave * 0.25f, y - a, x + wave * 0.25f, y - a, x + wave * 0.5f, y);
            p.cubicTo(x + wave * 0.75f, y + a, x + wave * 0.75f, y + a, x + wave, y);
        }
        Path water = new Path(p);
        water.lineTo(w + wave, h); water.lineTo(-8 * d, h); water.close();
        fill.setColor(line);
        c.drawPath(water, fill);
        Path sand = new Path();
        sand.moveTo(-8 * d, h - 10 * d);
        sand.cubicTo(w * 0.3f, h - 30 * d, w * 0.65f, h + 6 * d, w + 8 * d, h - 18 * d);
        drawGround(c, sand, w + 8 * d);
    }

    private void drawCurve(Canvas c) {
        int n = xs.length;
        if (n == 0) { drawHill(c, 0.35f, 0.7f, true); return; }
        float w = getWidth(), h = getHeight();
        float max = -Float.MAX_VALUE, min = Float.MAX_VALUE;
        for (float v : vals) { max = Math.max(max, v); min = Math.min(min, v); }
        float span = max - min;
        float[] px = new float[n], nn = new float[n];
        for (int i = 0; i < n; i++) {
            px[i] = xs[i] * w;
            nn[i] = span < 0.05f ? 0 : (max - vals[i]) / span; // 0 = peso più alto, in cima
        }
        float m = 14 * d, top = 12 * d, bottom = h - 16 * d;
        // ampiezza più grande possibile (max 22 dp per kg) che non tocca i testi
        float amp = Math.min(bottom - top, span * 22 * d), a = (top + bottom) / 2;
        for (int k = 0; k <= 40; k++, amp -= amp / (41 - k)) {
            float lo = top, hi = bottom - amp;
            for (int i = 0; i < n; i++) {
                if (near(px, i, sky)) lo = Math.max(lo, sky.bottom + m - amp * nn[i]);
                if (near(px, i, soil)) hi = Math.min(hi, soil.top - m - amp * nn[i]);
            }
            if (lo <= hi) { a = (lo + hi) / 2; break; }
            if (k == 40) { amp = 0; a = sky.isEmpty() || soil.isEmpty() ? h / 2 : (sky.bottom + soil.top) / 2f; break; }
        }
        float[] py = new float[n];
        for (int i = 0; i < n; i++) py[i] = a + amp * nn[i];
        float tx = px[todayIndex], ty = py[todayIndex];

        Path edge = new Path();
        edge.moveTo(-8 * d, py[0]);
        edge.lineTo(px[0], py[0]);
        smooth(edge, px, py);
        edge.lineTo(w + 8 * d, py[n - 1]);
        drawGround(c, edge, w + 8 * d);
        c.save(); c.clipRect(-8 * d, -h, tx, 2 * h); c.drawPath(edge, stroke); c.restore();
        if (todayIndex < n - 1) { c.save(); c.clipRect(tx, -h, w + 8 * d, 2 * h); c.drawPath(edge, dash); c.restore(); }
        fill.setColor(ground);
        c.drawCircle(tx, ty, 11 * d, fill);
        c.drawCircle(tx, ty, 11 * d, stroke);
    }

    /** true se il tratto di curva attorno al punto i passa nella fascia orizzontale del testo. */
    private boolean near(float[] px, int i, Rect r) {
        if (r.isEmpty()) return false;
        float left = i > 0 ? px[i - 1] : -1, right = i < px.length - 1 ? px[i + 1] : getWidth() + 1;
        return right >= r.left && left <= r.right;
    }

    private void smooth(Path p, float[] x, float[] y) {
        int n = x.length;
        for (int i = 0; i < n - 1; i++) {
            int a = Math.max(0, i - 1), b = Math.min(n - 1, i + 2);
            p.cubicTo(x[i] + (x[i + 1] - x[a]) / 6f, y[i] + (y[i + 1] - y[a]) / 6f,
                    x[i + 1] - (x[b] - x[i]) / 6f, y[i + 1] - (y[b] - y[i]) / 6f, x[i + 1], y[i + 1]);
        }
    }

    private void drawSteps(Canvas c) {
        float w = getWidth(), h = getHeight();
        float base = h - (labels == null ? 14 : 34) * d, top = 16 * d;
        int n = xs.length;
        float prevY = base - (base - top) * start;
        Path p = new Path();
        p.moveTo(-8 * d, prevY);
        float[] ly = new float[n], lx = new float[n];
        for (int i = 0; i < n; i++) {
            float x = xs[i] * w, y = base - (base - top) * vals[i];
            float before = x - (i > 0 ? xs[i - 1] * w : 0), after = (i < n - 1 ? xs[i + 1] * w : w) - x;
            float r = Math.max(1, Math.min(18 * d, Math.min(before, after) / 2f));
            p.lineTo(x - r, prevY);
            p.cubicTo(x, prevY, x, y, x + r, y);
            prevY = y; ly[i] = y; lx[i] = i == 0 ? x : x + r + 2 * d;
        }
        p.lineTo(w + 8 * d, prevY);
        if (goal >= 0) {
            float gy = base - (base - top) * goal;
            Paint gp = new Paint(dash); gp.setColor(ink); gp.setAlpha(150); gp.setStrokeWidth(2.5f * d);
            gp.setPathEffect(new DashPathEffect(new float[]{1, 7 * d}, 0));
            float lw = goalLabel == null ? 0 : text.measureText(goalLabel);
            Path gl = new Path(); gl.moveTo(side * d, gy); gl.lineTo(w - (side + 8) * d - lw, gy);
            c.drawPath(gl, gp);
            if (goalLabel != null) c.drawText(goalLabel, w - side * d - lw, gy + 5 * d, text);
        }
        drawGround(c, p, w + 8 * d);
        c.drawPath(p, stroke);
        if (labels == null) return;
        for (int i = 0; i < n; i++) {
            if (labels[i] == null) continue;
            float x = lx[i], end = w - 16 * d;
            for (int j = i + 1; j < n; j++) if (labels[j] != null) { end = xs[j] * w; break; }
            float lw = text.measureText(labels[i]);
            boolean last = end == w - 16 * d;
            if (last) x = Math.min(x, end - lw);
            if (last || x + lw < end + 6 * d) c.drawText(labels[i], x, ly[i] + 22 * d, text);
        }
    }
}
