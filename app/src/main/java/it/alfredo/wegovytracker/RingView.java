package it.alfredo.wegovytracker;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

/** Anelli concentrici di avanzamento (es. calorie, proteine, acqua di oggi). */
public class RingView extends View {
    private float[] progress = new float[0];
    private int[] colors = new int[0];
    private final Paint track = new Paint(Paint.ANTI_ALIAS_FLAG), arc = new Paint(Paint.ANTI_ALIAS_FLAG);

    public RingView(Context ctx) {
        super(ctx);
        track.setStyle(Paint.Style.STROKE); track.setStrokeCap(Paint.Cap.ROUND);
        arc.setStyle(Paint.Style.STROKE); arc.setStrokeCap(Paint.Cap.ROUND);
    }

    /** progress: 0..1 (oltre 1 l'anello fa un secondo giro più scuro), dall'esterno all'interno. */
    public void setData(float[] progress, int[] colors) { this.progress = progress; this.colors = colors; invalidate(); }

    @Override protected void onDraw(Canvas c) {
        super.onDraw(c);
        float d = getResources().getDisplayMetrics().density;
        float size = Math.min(getWidth(), getHeight());
        float stroke = Math.max(10f * d, size * 0.11f), gap = stroke * 0.22f;
        track.setStrokeWidth(stroke); arc.setStrokeWidth(stroke);
        float cx = getWidth() / 2f, cy = getHeight() / 2f;
        for (int i = 0; i < progress.length; i++) {
            float r = size / 2f - stroke / 2f - i * (stroke + gap);
            if (r <= stroke / 2f) break;
            RectF o = new RectF(cx - r, cy - r, cx + r, cy + r);
            int col = colors[i];
            track.setColor(Color.argb(MainActivity.DARK ? 70 : 45, Color.red(col), Color.green(col), Color.blue(col)));
            c.drawArc(o, 0, 360, false, track);
            float p = Math.max(0, progress[i]);
            if (p <= 0) continue;
            arc.setColor(col);
            c.drawArc(o, -90, Math.min(p, 1f) * 360f, false, arc);
            if (p > 1f) { // oltre l'obiettivo: secondo giro più scuro
                arc.setColor(MainActivity.darker(MainActivity.darker(col)));
                c.drawArc(o, -90, Math.min(p - 1f, 1f) * 360f, false, arc);
            }
        }
    }
}
