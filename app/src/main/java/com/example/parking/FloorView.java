package com.example.parking;

import android.content.Context;
import android.graphics.*;
import android.view.View;

/** 주차장 단면. 저장된 층에 차가 서 있다. */
public class FloorView extends View {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private Integer floor;
    private static final int[] LEVEL = {0xFFFFF1C9, 0xFFFFE0D2, 0xFFFFD3D9, 0xFFEBD6FA, 0xFFD9D6FF};

    public FloorView(Context c) { super(c); }

    void set(Integer f) { floor = f; invalidate(); }

    @Override protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight(), u = getResources().getDisplayMetrics().density;
        Path clip = new Path();
        clip.addRoundRect(0, 0, w, h, 28 * u, 28 * u, Path.Direction.CW);
        c.save();
        c.clipPath(clip);
        c.drawColor(0xFFAEDCFA);
        // 화면에 보일 층: 지상 1층을 포함해 최대 5개. 더 깊으면 저장된 층 근처를 보여 준다.
        int f = floor == null ? 0 : floor;
        int top = Math.max(0, f), bottom = Math.min(-2, f);
        while (top - bottom > 4) { if (f < 0) top--; else bottom++; }
        int n = top - bottom + 1;
        float sky = 34 * u, row = (h - sky) / n;
        if (top < 0) { // 위층이 더 있다는 표시
            c.drawColor(0xFFFFE0D2);
            p.setColor(Ui.SOFT);
            for (int k = -1; k <= 1; k++) c.drawCircle(w / 2 + k * 12 * u, sky / 2, 3 * u, p);
        } else {
            p.setColor(0xFFFFE08A);
            c.drawCircle(w - 40 * u, 24 * u, 14 * u, p);
            p.setColor(Color.WHITE);
            c.drawCircle(46 * u, 22 * u, 10 * u, p);
            c.drawCircle(60 * u, 18 * u, 13 * u, p);
            c.drawCircle(75 * u, 23 * u, 9 * u, p);
        }
        for (int i = 0; i < n; i++) {
            int level = top - i;
            float y = sky + i * row;
            p.setColor(level >= 0 ? 0xFFF4FFFA : LEVEL[Math.min(LEVEL.length - 1, -level - 1)]);
            c.drawRect(0, y, w, y + row + 1, p);
            p.setColor(level == 0 ? 0xFF6CC3A5 : 0xFFFFFFFF);
            c.drawRect(0, y + row - 5 * u, w, y + row, p); // 바닥판
            p.setColor(0x14000000);
            for (int k = 1; k < 4; k++) c.drawRect(w * k / 4 - 4 * u, y, w * k / 4 + 4 * u, y + row - 5 * u, p); // 기둥
            p.setColor(level == f && floor != null ? Ui.INK : Ui.SOFT);
            p.setTypeface(Typeface.DEFAULT_BOLD);
            p.setTextSize(Math.min(17 * u, row * .5f));
            c.drawText(level < 0 ? "B" + -level : (level + 1) + "F", 16 * u, y + row / 2 + 4 * u, p);
        }
        if (floor != null) car(c, w * .5f, sky + (top - f + 1) * row - 5 * u, Math.min(row * 1.5f, 92 * u));
        c.restore();
    }

    /** 바닥 y 위에 폭 s의 웃는 차를 그린다 */
    private void car(Canvas c, float x, float y, float s) {
        float k = s / 100;
        p.setColor(0x22000000);
        r.set(x - 48 * k, y - 4 * k, x + 48 * k, y + 3 * k); c.drawOval(r, p);
        p.setColor(Ui.CORAL);
        r.set(x - 30 * k, y - 58 * k, x + 26 * k, y - 20 * k); c.drawRoundRect(r, 16 * k, 16 * k, p);
        r.set(x - 46 * k, y - 38 * k, x + 46 * k, y - 9 * k); c.drawRoundRect(r, 13 * k, 13 * k, p);
        p.setColor(0xFFDDF4FF);
        r.set(x - 23 * k, y - 52 * k, x - 4 * k, y - 36 * k); c.drawRoundRect(r, 6 * k, 6 * k, p);
        r.set(x, y - 52 * k, x + 19 * k, y - 36 * k); c.drawRoundRect(r, 6 * k, 6 * k, p);
        p.setColor(Ui.INK);
        c.drawCircle(x - 27 * k, y - 9 * k, 9 * k, p); c.drawCircle(x + 27 * k, y - 9 * k, 9 * k, p);
        c.drawCircle(x + 20 * k, y - 27 * k, 2.6f * k, p); c.drawCircle(x + 36 * k, y - 27 * k, 2.6f * k, p);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2 * k); p.setStrokeCap(Paint.Cap.ROUND);
        r.set(x + 24 * k, y - 27 * k, x + 32 * k, y - 20 * k); c.drawArc(r, 20, 140, false, p);
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFFFFFFFF);
        c.drawCircle(x - 27 * k, y - 9 * k, 3.6f * k, p); c.drawCircle(x + 27 * k, y - 9 * k, 3.6f * k, p);
        p.setColor(0xFFFFB3A7);
        c.drawCircle(x + 16 * k, y - 21 * k, 3 * k, p); c.drawCircle(x + 40 * k, y - 21 * k, 3 * k, p);
    }
}
