package com.example.parking;

import android.content.Context;
import android.graphics.*;
import android.view.View;
import java.util.ArrayList;
import java.util.List;

/** 걸어간 발자국, 차(🚗), 나(🐥). 위쪽이 북쪽. */
public class PathView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    List<float[]> path = new ArrayList<>();
    float[] me;

    public PathView(Context c) { super(c); }

    @Override protected void onDraw(Canvas c) {
        float u = getResources().getDisplayMetrics().density, w = getWidth(), h = getHeight();
        if (path.size() < 2) {
            paint.setColor(Ui.SOFT); paint.setTextSize(15 * u); paint.setTextAlign(Paint.Align.CENTER);
            c.drawText("차에서 내려 걸으면 발자국이 여기에 남아요", w / 2, h / 2 + 5 * u, paint);
            return;
        }
        float x0 = 0, x1 = 0, y0 = 0, y1 = 0;
        List<float[]> all = new ArrayList<>(path);
        if (me != null) all.add(me);
        for (float[] p : all) {
            x0 = Math.min(x0, p[0]); x1 = Math.max(x1, p[0]);
            y0 = Math.min(y0, p[1]); y1 = Math.max(y1, p[1]);
        }
        float pad = 30 * u, k = Math.min((w - 2 * pad) / Math.max(8, x1 - x0), (h - 2 * pad) / Math.max(8, y1 - y0));
        float cx = w / 2 - (x0 + x1) / 2 * k, cy = h / 2 + (y0 + y1) / 2 * k;
        paint.setColor(0xFFF2A79B);
        float[] last = null;
        for (float[] p : path) { // 간격이 너무 좁으면 건너뛴다
            if (last != null && Math.hypot(p[0] - last[0], p[1] - last[1]) * k < 11 * u) continue;
            c.drawCircle(cx + p[0] * k, cy - p[1] * k, 3.5f * u, paint);
            last = p;
        }
        float[] end = me != null ? me : path.get(path.size() - 1);
        emoji(c, "🚗", cx, cy, 30 * u);
        emoji(c, "🐥", cx + end[0] * k, cy - end[1] * k, 28 * u);
    }

    private void emoji(Canvas c, String s, float x, float y, float size) {
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTextSize(size);
        paint.setColor(Color.BLACK);
        c.drawText(s, x, y + size * .35f, paint);
    }
}
