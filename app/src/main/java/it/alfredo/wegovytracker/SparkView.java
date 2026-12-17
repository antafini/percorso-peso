package it.alfredo.wegovytracker;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.view.View;

/** Mini grafico a linea (sparkline) senza assi, con area sfumata e punto finale. */
public class SparkView extends View {
    private float[] values = new float[0];
    private final int color;
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG), fill = new Paint(Paint.ANTI_ALIAS_FLAG), dot = new Paint(Paint.ANTI_ALIAS_FLAG);

    public SparkView(Context ctx, int color) {
        super(ctx);
        this.color = color;
        float d = getResources().getDisplayMetrics().density;
        line.setStyle(Paint.Style.STROKE); line.setStrokeWidth(2.4f * d); line.setColor(color);
        line.setStrokeJoin(Paint.Join.ROUND); line.setStrokeCap(Paint.Cap.ROUND);
        dot.setColor(color);
    }

    public void setValues(float[] v) { values = v; invalidate(); }

    @Override protected void onDraw(Canvas c) {
        super.onDraw(c);
        int n = values.length;
        if (n < 2) return;
        float d = getResources().getDisplayMetrics().density;
        float w = getWidth(), h = getHeight(), pad = 6f * d;
        float min = Float.MAX_VALUE, max = -Float.MAX_VALUE;
        for (float v : values) { min = Math.min(min, v); max = Math.max(max, v); }
        if (max - min < 0.5f) { float m = (max + min) / 2f; min = m - 0.25f; max = m + 0.25f; }
        Path p = new Path();
        float[] xs = new float[n], ys = new float[n];
        for (int i = 0; i < n; i++) {
            xs[i] = pad + (w - 2 * pad) * i / (n - 1);
            ys[i] = pad + (h - 2 * pad) * (1 - (values[i] - min) / (max - min));
            if (i == 0) p.moveTo(xs[i], ys[i]);
            else { float mx = (xs[i - 1] + xs[i]) / 2f; p.cubicTo(mx, ys[i - 1], mx, ys[i], xs[i], ys[i]); }
        }
        Path area = new Path(p);
        area.lineTo(xs[n - 1], h); area.lineTo(xs[0], h); area.close();
        fill.setShader(new LinearGradient(0, 0, 0, h, Color.argb(70, Color.red(color), Color.green(color), Color.blue(color)),
                Color.argb(0, Color.red(color), Color.green(color), Color.blue(color)), Shader.TileMode.CLAMP));
        c.drawPath(area, fill);
        c.drawPath(p, line);
        dot.setColor(MainActivity.CARD);
        c.drawCircle(xs[n - 1], ys[n - 1], 5.5f * d, dot);
        dot.setColor(color);
        c.drawCircle(xs[n - 1], ys[n - 1], 3.8f * d, dot);
    }
}
