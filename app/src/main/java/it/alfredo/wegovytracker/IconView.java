package it.alfredo.wegovytracker;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

/**
 * Icone a linea disegnate in codice (griglia 24x24), stile simboli iOS.
 * Nessuna risorsa o libreria esterna: il colore segue lo stato (es. tab selezionata).
 */
public class IconView extends View {
    private String name;
    private int color;
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);

    public IconView(Context ctx, String name, int color) {
        super(ctx);
        this.name = name;
        this.color = color;
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeCap(Paint.Cap.ROUND);
        stroke.setStrokeJoin(Paint.Join.ROUND);
        fill.setStyle(Paint.Style.FILL);
    }

    public void setColor(int c) { color = c; invalidate(); }

    /** true se esiste un'icona disegnata per questo nome. */
    public static boolean has(String name) {
        switch (name) {
            case "home": case "scale": case "syringe": case "meal": case "more": case "drop":
            case "heart": case "sparkles": case "gear": case "flame": case "bolt": case "calendar":
            case "clock": case "chevron": case "trend": case "plus": case "target":
            case "moon": case "bell": case "person": case "cloud": case "download": case "star": case "pulse":
                return true;
            default:
                return false;
        }
    }

    @Override protected void onDraw(Canvas c) {
        super.onDraw(c);
        float size = Math.min(getWidth(), getHeight());
        if (size <= 0) return;
        float s = size / 24f;
        c.save();
        c.translate((getWidth() - size) / 2f, (getHeight() - size) / 2f);
        c.scale(s, s);
        stroke.setColor(color);
        stroke.setStrokeWidth(1.9f);
        fill.setColor(color);
        Path p = new Path();
        switch (name) {
            case "pulse":
                p.moveTo(2.5f, 12.5f); p.lineTo(7, 12.5f); p.lineTo(9.6f, 5); p.lineTo(14.2f, 19.5f); p.lineTo(16.8f, 12.5f); p.lineTo(21.5f, 12.5f);
                c.drawPath(p, stroke); break;
            case "star":
                for (int i = 0; i < 10; i++) {
                    double a = Math.toRadians(-90 + i * 36); float r = i % 2 == 0 ? 9f : 4.2f;
                    float x = 12 + (float) (r * Math.cos(a)), y = 12.6f + (float) (r * Math.sin(a));
                    if (i == 0) p.moveTo(x, y); else p.lineTo(x, y);
                }
                p.close(); c.drawPath(p, stroke); break;
            case "home":
                p.moveTo(3, 11.5f); p.lineTo(12, 3.8f); p.lineTo(21, 11.5f);
                p.moveTo(5.5f, 9.6f); p.lineTo(5.5f, 20); p.lineTo(18.5f, 20); p.lineTo(18.5f, 9.6f);
                p.moveTo(10, 20); p.lineTo(10, 14.5f); p.lineTo(14, 14.5f); p.lineTo(14, 20);
                c.drawPath(p, stroke);
                break;
            case "scale":
                c.drawRoundRect(new RectF(3.5f, 3.5f, 20.5f, 20.5f), 5, 5, stroke);
                p.addArc(new RectF(7.5f, 7, 16.5f, 16), 200, 140);
                c.drawPath(p, stroke);
                c.drawLine(12, 11.5f, 14, 8.6f, stroke);
                break;
            case "syringe":
                c.save();
                c.rotate(45, 12, 12);
                c.drawRoundRect(new RectF(9.3f, 6.5f, 14.7f, 16.5f), 1.2f, 1.2f, stroke);
                c.drawLine(12, 6.5f, 12, 2.8f, stroke);
                c.drawLine(9.6f, 2.8f, 14.4f, 2.8f, stroke);
                c.drawLine(12, 16.5f, 12, 21.6f, stroke);
                c.drawLine(9.3f, 10, 11.4f, 10, stroke);
                c.drawLine(9.3f, 13, 11.4f, 13, stroke);
                c.restore();
                break;
            case "meal":
                c.drawLine(8, 3, 8, 21, stroke);
                p.moveTo(5.3f, 3); p.lineTo(5.3f, 8.2f);
                p.quadTo(5.3f, 11, 8, 11); p.quadTo(10.7f, 11, 10.7f, 8.2f); p.lineTo(10.7f, 3);
                c.drawPath(p, stroke);
                Path k = new Path();
                k.moveTo(16.5f, 21); k.lineTo(16.5f, 3); k.cubicTo(19, 5, 19.6f, 9.5f, 19.2f, 13.2f); k.lineTo(16.5f, 13.2f);
                c.drawPath(k, stroke);
                break;
            case "more":
                c.drawCircle(5.5f, 12, 1.8f, fill);
                c.drawCircle(12, 12, 1.8f, fill);
                c.drawCircle(18.5f, 12, 1.8f, fill);
                break;
            case "drop":
                p.moveTo(12, 3);
                p.cubicTo(9.5f, 6.5f, 5.5f, 10.5f, 5.5f, 14.5f);
                p.arcTo(new RectF(5.5f, 8, 18.5f, 21), 180, -180, false);
                p.cubicTo(18.5f, 10.5f, 14.5f, 6.5f, 12, 3);
                p.close();
                c.drawPath(p, stroke);
                break;
            case "heart":
                p.moveTo(12, 20.3f);
                p.cubicTo(6.5f, 16.5f, 3, 13, 3, 9.2f);
                p.arcTo(new RectF(3, 4.6f, 12, 13.6f), 180, 180, false);
                p.arcTo(new RectF(12, 4.6f, 21, 13.6f), 180, 180, false);
                p.cubicTo(21, 13, 17.5f, 16.5f, 12, 20.3f);
                p.close();
                c.drawPath(p, stroke);
                break;
            case "sparkles":
                star(p, 10.5f, 13, 7.5f);
                star(p, 18.5f, 5.5f, 3);
                c.drawPath(p, fill);
                break;
            case "gear":
                c.drawCircle(12, 12, 3, stroke);
                c.drawCircle(12, 12, 6.6f, stroke);
                for (int i = 0; i < 8; i++) {
                    double a = Math.PI / 4 * i;
                    c.drawLine((float) (12 + 6.6 * Math.cos(a)), (float) (12 + 6.6 * Math.sin(a)),
                            (float) (12 + 9.2 * Math.cos(a)), (float) (12 + 9.2 * Math.sin(a)), stroke);
                }
                break;
            case "flame":
                p.moveTo(12, 2.5f);
                p.cubicTo(13, 6.5f, 18, 8.5f, 18, 14.5f);
                p.arcTo(new RectF(6, 8.5f, 18, 20.5f), 0, 180, false);
                p.cubicTo(6, 11, 8.5f, 9, 9, 6.5f);
                p.cubicTo(10.5f, 8, 11, 9, 11, 10);
                p.cubicTo(12.5f, 8, 12.6f, 5, 12, 2.5f);
                p.close();
                c.drawPath(p, stroke);
                break;
            case "bolt":
                p.moveTo(13.5f, 2.5f); p.lineTo(5, 13.5f); p.lineTo(11.5f, 13.5f);
                p.lineTo(10.5f, 21.5f); p.lineTo(19, 10.5f); p.lineTo(12.5f, 10.5f); p.close();
                c.drawPath(p, stroke);
                break;
            case "calendar":
                c.drawRoundRect(new RectF(3.5f, 5, 20.5f, 20.5f), 3, 3, stroke);
                c.drawLine(3.5f, 9.8f, 20.5f, 9.8f, stroke);
                c.drawLine(8, 3, 8, 6.5f, stroke);
                c.drawLine(16, 3, 16, 6.5f, stroke);
                break;
            case "clock":
                c.drawCircle(12, 12, 8.5f, stroke);
                p.moveTo(12, 7.5f); p.lineTo(12, 12); p.lineTo(15, 14);
                c.drawPath(p, stroke);
                break;
            case "chevron":
                p.moveTo(9, 5); p.lineTo(16, 12); p.lineTo(9, 19);
                c.drawPath(p, stroke);
                break;
            case "trend":
                p.moveTo(3, 17); p.lineTo(9, 11); p.lineTo(13, 14.5f); p.lineTo(21, 6.5f);
                p.moveTo(16, 6.5f); p.lineTo(21, 6.5f); p.lineTo(21, 11.5f);
                c.drawPath(p, stroke);
                break;
            case "plus":
                c.drawLine(12, 5, 12, 19, stroke);
                c.drawLine(5, 12, 19, 12, stroke);
                break;
            case "target":
                c.drawCircle(12, 12, 8.5f, stroke);
                c.drawCircle(12, 12, 4.5f, stroke);
                c.drawCircle(12, 12, 1.4f, fill);
                break;
            case "moon":
                p.addCircle(12, 12, 8, Path.Direction.CW);
                Path cut = new Path(); cut.addCircle(17, 7.5f, 7, Path.Direction.CW);
                p.op(cut, Path.Op.DIFFERENCE);
                c.drawPath(p, fill);
                break;
            case "bell":
                p.moveTo(6, 16.5f);
                p.lineTo(6, 10.5f);
                p.arcTo(new RectF(6, 4.5f, 18, 16.5f), 180, 180, false);
                p.lineTo(18, 16.5f);
                p.lineTo(19.5f, 18); p.lineTo(4.5f, 18); p.close();
                c.drawPath(p, stroke);
                c.drawLine(10.5f, 20.5f, 13.5f, 20.5f, stroke);
                break;
            case "person":
                c.drawCircle(12, 8, 3.8f, stroke);
                p.moveTo(4.5f, 20.5f);
                p.cubicTo(4.5f, 15.5f, 8, 13.5f, 12, 13.5f);
                p.cubicTo(16, 13.5f, 19.5f, 15.5f, 19.5f, 20.5f);
                c.drawPath(p, stroke);
                break;
            case "cloud":
                p.moveTo(7, 18.5f);
                p.arcTo(new RectF(2.5f, 10, 11.5f, 19), 90, 180, false);
                p.arcTo(new RectF(6.5f, 4.5f, 17.5f, 15.5f), 200, 140, false);
                p.arcTo(new RectF(13, 9.5f, 22, 18.5f), 270, 180, false);
                p.close();
                c.drawPath(p, stroke);
                break;
            case "download":
                c.drawLine(12, 3.5f, 12, 15, stroke);
                p.moveTo(7, 10.5f); p.lineTo(12, 15.5f); p.lineTo(17, 10.5f);
                p.moveTo(4.5f, 16.5f); p.lineTo(4.5f, 20); p.lineTo(19.5f, 20); p.lineTo(19.5f, 16.5f);
                c.drawPath(p, stroke);
                break;
            default:
                break;
        }
        c.restore();
    }

    /** Stella a quattro punte (scintilla), centrata in cx,cy con raggio r. */
    private static void star(Path p, float cx, float cy, float r) {
        float q = r * 0.22f;
        p.moveTo(cx, cy - r);
        p.quadTo(cx + q, cy - q, cx + r, cy);
        p.quadTo(cx + q, cy + q, cx, cy + r);
        p.quadTo(cx - q, cy + q, cx - r, cy);
        p.quadTo(cx - q, cy - q, cx, cy - r);
        p.close();
    }
}
