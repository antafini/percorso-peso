package it.alfredo.wegovytracker;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

import java.util.ArrayList;
import java.util.List;

/**
 * Grafico del peso dentro il paesaggio della schermata Peso: il profilo del terreno è la
 * media mobile a 7 giorni, i punti sono le singole pesate, la linea puntata è l'obiettivo.
 */
public class ChartView extends View {
    private List<Db.Weight> data;
    private double[] avg;
    private Double target;
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG), fill = new Paint(Paint.ANTI_ALIAS_FLAG),
            grid = new Paint(Paint.ANTI_ALIAS_FLAG), text = new Paint(Paint.ANTI_ALIAS_FLAG),
            goal = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float d;
    private int side = 24; // margine laterale del testo, in dp

    public ChartView(Context ctx) {
        super(ctx);
        d = getResources().getDisplayMetrics().density;
        line.setColor(MainActivity.WEIGHT); line.setStrokeWidth(5 * d); line.setStyle(Paint.Style.STROKE);
        line.setStrokeCap(Paint.Cap.ROUND); line.setStrokeJoin(Paint.Join.ROUND);
        grid.setColor(MainActivity.TEXT); grid.setAlpha(38); grid.setStrokeWidth(Math.max(1f, d));
        text.setColor(MainActivity.TEXT); text.setTextSize(13 * d); text.setTypeface(MainActivity.REG);
        goal.setColor(MainActivity.GREEN); goal.setStrokeWidth(3 * d); goal.setStyle(Paint.Style.STROKE);
        goal.setStrokeCap(Paint.Cap.ROUND); goal.setPathEffect(new DashPathEffect(new float[]{1, 8 * d}, 0));
    }

    void setSide(int dp) { side = dp; invalidate(); }

    public void setData(List<Db.Weight> weights, Double targetKg) {
        data = weights; target = targetKg;
        avg = null;
        if (weights != null && !weights.isEmpty()) {
            List<String> ds = new ArrayList<>(); List<Double> ks = new ArrayList<>();
            for (Db.Weight w : weights) { ds.add(w.date); ks.add(w.kg); }
            avg = Util.movingAverage(ds, ks, 7);
            Db.Weight last = weights.get(weights.size() - 1);
            setContentDescription("Grafico del peso: da " + Util.fmt1(weights.get(0).kg) + " a " + Util.fmt1(last.kg) + " kg");
        }
        invalidate();
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (data == null || data.isEmpty()) return;
        float w = getWidth(), h = getHeight();
        float padL = side * d, padR = (side + 38) * d, padT = 22 * d, padB = 34 * d;
        double min = Double.MAX_VALUE, max = -Double.MAX_VALUE;
        for (Db.Weight x : data) { min = Math.min(min, x.kg); max = Math.max(max, x.kg); }
        if (target != null) { min = Math.min(min, target); max = Math.max(max, target); }
        // tacche su chili interi, 3-5 linee
        double span = Math.max(2, max - min), step = 1;
        for (double s : new double[]{1, 2, 5, 10, 20, 50}) { step = s; if (span / s <= 4.5) break; }
        double lo = min - span * 0.08, hi = max + span * 0.06;

        long t0 = Util.parseDate(data.get(0).date).getTime(), t1 = Util.parseDate(data.get(data.size() - 1).date).getTime();
        int n = data.size();
        float[] xs = new float[n], ys = new float[n], ya = new float[n];
        for (int i = 0; i < n; i++) {
            double frac = t1 == t0 ? 1 : (Util.parseDate(data.get(i).date).getTime() - t0) / (double) (t1 - t0);
            xs[i] = (float) (padL + (w - padL - padR) * frac);
            ys[i] = y(data.get(i).kg, lo, hi, h, padT, padB);
            ya[i] = y(avg[i], lo, hi, h, padT, padB);
        }
        // terreno sotto la media, fino ai bordi dello schermo
        Path edge = new Path();
        edge.moveTo(-8 * d, ya[0]); edge.lineTo(xs[0], ya[0]);
        for (int i = 0; i < n - 1; i++) {
            int a = Math.max(0, i - 1), b = Math.min(n - 1, i + 2);
            edge.cubicTo(xs[i] + (xs[i + 1] - xs[a]) / 6f, ya[i] + (ya[i + 1] - ya[a]) / 6f,
                    xs[i + 1] - (xs[b] - xs[i]) / 6f, ya[i + 1] - (ya[b] - ya[i]) / 6f, xs[i + 1], ya[i + 1]);
        }
        edge.lineTo(w + 8 * d, ya[n - 1]);
        Path soil = new Path(edge);
        soil.lineTo(w + 8 * d, h + 1); soil.lineTo(-8 * d, h + 1); soil.close();
        fill.setColor(MainActivity.BG);
        canvas.drawPath(soil, fill);

        for (double v = Math.ceil(lo / step) * step; v <= hi; v += step) {
            if (target != null && Math.abs(v - target) < span * 0.05) continue; // lì c'è già l'obiettivo
            float yy = y(v, lo, hi, h, padT, padB);
            canvas.drawLine(padL, yy, w - padR + 8 * d, yy, grid);
            canvas.drawText(MainActivity.fmtNum(v), w - padR + 16 * d, yy + 4.5f * d, text);
        }
        if (target != null) {
            float yy = y(target, lo, hi, h, padT, padB);
            Path tp = new Path(); tp.moveTo(padL, yy); tp.lineTo(w - padR + 8 * d, yy);
            canvas.drawPath(tp, goal);
            Paint gt = new Paint(text); gt.setColor(MainActivity.GREEN); gt.setTypeface(MainActivity.SEMI);
            canvas.drawText(MainActivity.fmtNum(target), w - padR + 16 * d, yy + 4.5f * d, gt);
            canvas.drawText("Obiettivo", padL, yy - 9 * d, gt);
        }
        canvas.save(); canvas.clipRect(-8 * d, -h, xs[n - 1], 2 * h);
        canvas.drawPath(edge, line);
        canvas.restore();
        fill.setColor(MainActivity.TEXT); fill.setAlpha(150);
        float r = n > 60 ? 1.8f * d : 3 * d;
        for (int i = 0; i < n - 1; i++) canvas.drawCircle(xs[i], ys[i], r, fill);
        fill.setColor(MainActivity.BG); fill.setAlpha(255);
        canvas.drawCircle(xs[n - 1], ys[n - 1], 8 * d, fill);
        canvas.drawCircle(xs[n - 1], ys[n - 1], 8 * d, line);

        Paint muted = new Paint(text); muted.setColor(MainActivity.MUTED);
        String last = Util.fmtDateShort(data.get(n - 1).date);
        if (n > 1) canvas.drawText(Util.fmtDateShort(data.get(0).date), padL, h - 8 * d, muted);
        canvas.drawText(last, w - padR + 8 * d - muted.measureText(last), h - 8 * d, muted);
    }

    private static float y(double kg, double lo, double hi, float h, float padT, float padB) {
        return (float) (padT + (h - padT - padB) * (1 - (kg - lo) / (hi - lo)));
    }
}
