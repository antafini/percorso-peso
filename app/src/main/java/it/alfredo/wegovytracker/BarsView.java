package it.alfredo.wegovytracker;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

/** Grafico a barre semplice (es. acqua degli ultimi 7 giorni) con linea obiettivo. */
public class BarsView extends View {
    private float[] values = new float[0];
    private String[] labels = new String[0];
    private float goal;
    private boolean solid, showValues;
    private int decimals;
    private final int color;
    private final Paint bar = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint goalPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    public BarsView(Context ctx, int color) {
        super(ctx);
        this.color = color;
        float d = getResources().getDisplayMetrics().density;
        text.setColor(MainActivity.MUTED); text.setTextSize(13f * d);
        text.setTypeface(MainActivity.REG);
        text.setTextAlign(Paint.Align.CENTER);
        goalPaint.setColor(MainActivity.MUTED); goalPaint.setStyle(Paint.Style.STROKE);
        goalPaint.setStrokeWidth(2.5f * d); goalPaint.setStrokeCap(Paint.Cap.ROUND);
        goalPaint.setPathEffect(new DashPathEffect(new float[]{1, 7f * d}, 0));
        setMinimumHeight((int) (150 * d));
    }

    public void setData(float[] v, String[] l, float goal) {
        values = v; labels = l; this.goal = goal; invalidate();
    }
    /** Tutte le barre a colore pieno (altrimenti piene solo l'ultima e quelle sopra l'obiettivo). */
    public void setSolid(boolean solid) { this.solid = solid; invalidate(); }
    /** Mostra il valore sopra ogni barra non vuota, con i decimali indicati. */
    public void setShowValues(boolean show, int decimals) { this.showValues = show; this.decimals = decimals; invalidate(); }

    @Override protected void onDraw(Canvas c) {
        super.onDraw(c);
        int n = values.length;
        if (n == 0) return;
        float d = getResources().getDisplayMetrics().density;
        float w = getWidth(), h = getHeight(), padB = 22f * d, padT = (showValues ? 22f : 8f) * d;
        float max = goal;
        for (float v : values) max = Math.max(max, v);
        if (max <= 0) max = 1;
        float slot = w / n, bw = Math.min(34f * d, slot * 0.66f);
        for (int i = 0; i < n; i++) {
            float cx = slot * i + slot / 2f;
            float bh = (h - padT - padB) * values[i] / max;
            boolean reached = goal > 0 && values[i] >= goal;
            bar.setColor(solid || i == n - 1 || reached ? color : Color.argb(90, Color.red(color), Color.green(color), Color.blue(color)));
            if (bh > 0) c.drawRoundRect(new RectF(cx - bw / 2f, h - padB - Math.max(bh, 4f * d), cx + bw / 2f, h - padB), 8f * d, 8f * d, bar);
            if (showValues && values[i] > 0) {
                String t = decimals == 0 ? String.valueOf(Math.round(values[i]))
                        : String.format(java.util.Locale.ITALY, "%." + decimals + "f", values[i]);
                c.drawText(t, cx, h - padB - Math.max(bh, 4f * d) - 5f * d, text);
            }
            c.drawText(labels[i], cx, h - 5f * d, text);
        }
        if (goal > 0) {
            float y = h - padB - (h - padT - padB) * goal / max;
            c.drawLine(0, y, w, y, goalPaint);
        }
    }
}
