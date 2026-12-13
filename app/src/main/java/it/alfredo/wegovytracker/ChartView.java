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

import java.util.ArrayList;
import java.util.List;

/**
 * Grafico del peso stile app Salute: punti per le singole pesate, linea della
 * media mobile a 7 giorni (la tendenza), area sfumata e obiettivo tratteggiato.
 */
public class ChartView extends View {
    private final int COLOR = MainActivity.WEIGHT;
    private final int TARGET = MainActivity.GREEN;

    private List<Db.Weight> data;
    private double[] avg;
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
        line.setColor(COLOR);
        line.setStrokeWidth(2.6f * d);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeCap(Paint.Cap.ROUND);
        line.setStrokeJoin(Paint.Join.ROUND);
        area.setStyle(Paint.Style.FILL);
        dot.setStyle(Paint.Style.FILL);
        dotRing.setColor(MainActivity.CARD); dotRing.setStyle(Paint.Style.FILL);
        grid.setColor(MainActivity.DARK ? Color.rgb(58, 58, 60) : Color.rgb(229, 229, 234)); grid.setStrokeWidth(Math.max(1f, 0.6f * d));
        text.setColor(MainActivity.MUTED); text.setTextSize(11.5f * d);
        targetPaint.setColor(TARGET);
        targetPaint.setStrokeWidth(1.6f * d);
        targetPaint.setStyle(Paint.Style.STROKE);
        targetPaint.setPathEffect(new DashPathEffect(new float[]{6f * d, 5f * d}, 0));
        targetText.setColor(TARGET);
        targetText.setTextSize(11.5f * d);
        targetText.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        setMinimumHeight((int) (230 * d));
    }

    public void setData(List<Db.Weight> weights, Double targetKg) {
        data = weights; target = targetKg;
        avg = null;
        if (weights != null && !weights.isEmpty()) {
            List<String> ds = new ArrayList<>(); List<Double> ks = new ArrayList<>();
            for (Db.Weight w : weights) { ds.add(w.date); ks.add(w.kg); }
            avg = Util.movingAverage(ds, ks, 7);
        }
        invalidate();
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth(), h = getHeight();
        float d = getResources().getDisplayMetrics().density;
        float padL = 6f * d, padR = 40f * d, padT = 26f * d, padB = 26f * d;
        if (data == null || data.isEmpty()) {
            String msg = "Nessun peso registrato";
            canvas.drawText(msg, (w - text.measureText(msg)) / 2f, h / 2f, text);
            return;
        }
        double min = Double.MAX_VALUE, max = -Double.MAX_VALUE;
        for (Db.Weight x : data) { min = Math.min(min, x.kg); max = Math.max(max, x.kg); }
        if (target != null) { min = Math.min(min, target); max = Math.max(max, target); }
        double span = Math.max(2.0, max - min);
        min -= span * 0.12; max += span * 0.12;

        // griglia orizzontale con etichette a destra (come iOS)
        for (int i = 0; i <= 3; i++) {
            double v = min + (max - min) * i / 3.0;
            float y = (float) (padT + (h - padT - padB) * (1 - i / 3.0));
            canvas.drawLine(padL, y, w - padR, y, grid);
            canvas.drawText(Util.fmt1(v), w - padR + 6f * d, y + 4f * d, text);
        }

        // legenda
        float lx = padL;
        canvas.drawCircle(lx + 4f * d, 10f * d, 3.5f * d, dotLegend());
        lx += 12f * d;
        canvas.drawText("pesate", lx, 14f * d, text);
        lx += text.measureText("pesate") + 14f * d;
        canvas.drawLine(lx, 10f * d, lx + 14f * d, 10f * d, line);
        lx += 20f * d;
        canvas.drawText("media 7 giorni", lx, 14f * d, text);

        if (target != null) {
            float y = yFor(target, min, max, h, padT, padB);
            Path tp = new Path();
            tp.moveTo(padL, y); tp.lineTo(w - padR, y);
            canvas.drawPath(tp, targetPaint);
            String lab = "Obiettivo " + Util.fmt1(target);
            canvas.drawText(lab, w - padR - targetText.measureText(lab), y - 6f * d, targetText);
        }

        long t0 = Util.parseDate(data.get(0).date).getTime();
        long t1 = Util.parseDate(data.get(data.size() - 1).date).getTime();
        int n = data.size();
        float[] xs = new float[n], ys = new float[n], ya = new float[n];
        for (int i = 0; i < n; i++) {
            double frac = t1 == t0 ? (n == 1 ? 0.5 : (double) i / (n - 1))
                    : (Util.parseDate(data.get(i).date).getTime() - t0) / (double) (t1 - t0);
            xs[i] = (float) (padL + 8f * d + (w - padL - padR - 16f * d) * frac);
            ys[i] = yFor(data.get(i).kg, min, max, h, padT, padB);
            ya[i] = yFor(avg != null ? avg[i] : data.get(i).kg, min, max, h, padT, padB);
        }
        if (n > 1) {
            Path path = smoothPath(xs, ya);
            Path fill = new Path(path);
            fill.lineTo(xs[n - 1], h - padB);
            fill.lineTo(xs[0], h - padB);
            fill.close();
            area.setShader(new LinearGradient(0, padT, 0, h - padB,
                    Color.argb(46, Color.red(COLOR), Color.green(COLOR), Color.blue(COLOR)),
                    Color.argb(0, Color.red(COLOR), Color.green(COLOR), Color.blue(COLOR)), Shader.TileMode.CLAMP));
            canvas.drawPath(fill, area);
            canvas.drawPath(path, line);
        }
        dot.setColor(Color.argb(110, Color.red(COLOR), Color.green(COLOR), Color.blue(COLOR)));
        for (int i = 0; i < n - 1; i++) canvas.drawCircle(xs[i], ys[i], 3f * d, dot);
        dot.setColor(COLOR);
        canvas.drawCircle(xs[n - 1], ys[n - 1], 6.5f * d, dotRing);
        canvas.drawCircle(xs[n - 1], ys[n - 1], 4.5f * d, dot);

        String first = Util.fmtDate(data.get(0).date);
        canvas.drawText(first, padL, h - 7f * d, text);
        if (n > 1) {
            String last = Util.fmtDate(data.get(n - 1).date);
            canvas.drawText(last, w - padR - text.measureText(last), h - 7f * d, text);
        }
    }

    private Paint dotLegend() {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(Color.argb(110, Color.red(COLOR), Color.green(COLOR), Color.blue(COLOR)));
        return p;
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
