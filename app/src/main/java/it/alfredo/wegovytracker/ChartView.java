package it.alfredo.wegovytracker;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.DashPathEffect;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.view.View;

import java.util.List;

/** Grafico del peso: linea morbida, area sfumata, obiettivo tratteggiato. */
public class ChartView extends View {
    private List<Db.Weight> data;
    private Double target;
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint area = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dotRing = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint grid = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint targetPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint targetText = new Paint(Paint.ANTI_ALIAS_FLAG);

    public ChartView(Context ctx) {
        super(ctx);
        float d = getResources().getDisplayMetrics().density;
        line.setColor(Color.rgb(11, 122, 85));
        line.setStrokeWidth(3.5f * d);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeCap(Paint.Cap.ROUND);
        line.setStrokeJoin(Paint.Join.ROUND);
        area.setStyle(Paint.Style.FILL);
        dot.setColor(Color.rgb(11, 122, 85)); dot.setStyle(Paint.Style.FILL);
        dotRing.setColor(Color.WHITE); dotRing.setStyle(Paint.Style.FILL);
        grid.setColor(Color.rgb(232, 238, 235)); grid.setStrokeWidth(1f * d);
        text.setColor(Color.rgb(112, 126, 119)); text.setTextSize(12f * d);
        targetPaint.setColor(Color.rgb(194, 106, 42));
        targetPaint.setStrokeWidth(2f * d);
        targetPaint.setStyle(Paint.Style.STROKE);
        targetPaint.setPathEffect(new DashPathEffect(new float[]{8f * d, 7f * d}, 0));
        targetText.setColor(Color.rgb(194, 106, 42));
        targetText.setTextSize(12f * d);
        targetText.setTypeface(Typeface.DEFAULT_BOLD);
        setMinimumHeight((int) (230 * d));
    }

    public void setData(List<Db.Weight> weights, Double targetKg) {
        data = weights; target = targetKg; invalidate();
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth(), h = getHeight();
        float d = getResources().getDisplayMetrics().density;
        float padL = 44f * d, padR = 14f * d, padT = 22f * d, padB = 30f * d;
        if (data == null || data.isEmpty()) {
            String msg = "Nessun peso registrato";
            canvas.drawText(msg, (w - text.measureText(msg)) / 2f, h / 2f, text);
            return;
        }
        double min = Double.MAX_VALUE, max = -Double.MAX_VALUE;
        for (Db.Weight x : data) { min = Math.min(min, x.kg); max = Math.max(max, x.kg); }
        if (target != null) { min = Math.min(min, target); max = Math.max(max, target); }
        double span = Math.max(2.0, max - min);
        min -= span * 0.18; max += span * 0.18;

        for (int i = 0; i <= 3; i++) {
            double v = min + (max - min) * i / 3.0;
            float y = (float) (padT + (h - padT - padB) * (1 - i / 3.0));
            canvas.drawLine(padL, y, w - padR, y, grid);
            String lab = Util.fmt1(v);
            canvas.drawText(lab, padL - text.measureText(lab) - 8f * d, y + 4f * d, text);
        }
        if (target != null) {
            float y = yFor(target, min, max, h, padT, padB);
            Path tp = new Path();
            tp.moveTo(padL, y); tp.lineTo(w - padR, y);
            canvas.drawPath(tp, targetPaint);
            String lab = "obiettivo " + Util.fmt1(target);
            canvas.drawText(lab, w - padR - targetText.measureText(lab), y - 7f * d, targetText);
        }

        long t0 = Util.parseDate(data.get(0).date).getTime();
        long t1 = Util.parseDate(data.get(data.size() - 1).date).getTime();
        if (t1 == t0) t1 = t0 + 86400000L;
        int n = data.size();
        float[] xs = new float[n], ys = new float[n];
        for (int i = 0; i < n; i++) {
            xs[i] = (float) (padL + (w - padL - padR) * (Util.parseDate(data.get(i).date).getTime() - t0) / (double) (t1 - t0));
            ys[i] = yFor(data.get(i).kg, min, max, h, padT, padB);
        }
        Path path = smoothPath(xs, ys);
        if (n > 1) {
            Path fill = new Path(path);
            fill.lineTo(xs[n - 1], h - padB);
            fill.lineTo(xs[0], h - padB);
            fill.close();
            area.setShader(new LinearGradient(0, padT, 0, h - padB,
                    Color.argb(64, 11, 122, 85), Color.argb(0, 11, 122, 85), Shader.TileMode.CLAMP));
            canvas.drawPath(fill, area);
            canvas.drawPath(path, line);
        }
        for (int i = 0; i < n; i++) {
            boolean last = i == n - 1;
            canvas.drawCircle(xs[i], ys[i], (last ? 7f : 4.5f) * d, dotRing);
            canvas.drawCircle(xs[i], ys[i], (last ? 5f : 3f) * d, dot);
        }
        canvas.drawText(Util.fmtDate(data.get(0).date), padL, h - 8f * d, text);
        String last = Util.fmtDate(data.get(n - 1).date);
        canvas.drawText(last, w - padR - text.measureText(last), h - 8f * d, text);
    }

    /** Curva morbida tipo Catmull-Rom convertita in Bézier cubiche. */
    private Path smoothPath(float[] xs, float[] ys) {
        Path p = new Path();
        int n = xs.length;
        p.moveTo(xs[0], ys[0]);
        if (n == 2) { p.lineTo(xs[1], ys[1]); return p; }
        for (int i = 0; i < n - 1; i++) {
            float x0 = xs[Math.max(0, i - 1)], y0 = ys[Math.max(0, i - 1)];
            float x1 = xs[i], y1 = ys[i];
            float x2 = xs[i + 1], y2 = ys[i + 1];
            float x3 = xs[Math.min(n - 1, i + 2)], y3 = ys[Math.min(n - 1, i + 2)];
            p.cubicTo(x1 + (x2 - x0) / 6f, y1 + (y2 - y0) / 6f,
                      x2 - (x3 - x1) / 6f, y2 - (y3 - y1) / 6f, x2, y2);
        }
        return p;
    }

    private float yFor(double kg, double min, double max, int h, float padT, float padB) {
        return (float) (padT + (h - padT - padB) * (1 - (kg - min) / (max - min)));
    }
}
