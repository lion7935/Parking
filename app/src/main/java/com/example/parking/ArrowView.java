package com.example.parking;

import android.content.Context;
import android.graphics.*;
import android.view.View;

/** 차 방향 화살표. 각도는 휴대폰 정면 기준 시계 방향. */
public class ArrowView extends View {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    float angle;

    public ArrowView(Context c) { super(c); }

    @Override protected void onDraw(Canvas c) {
        float s = Math.min(getWidth(), getHeight()) / 2f;
        c.translate(getWidth() / 2f, getHeight() / 2f);
        p.setColor(Ui.YELLOW);
        c.drawCircle(0, 0, s, p);
        c.rotate(angle);
        Path t = new Path();
        t.moveTo(0, -.72f * s); t.lineTo(.5f * s, .5f * s); t.lineTo(0, .24f * s); t.lineTo(-.5f * s, .5f * s); t.close();
        p.setColor(Ui.CORAL);
        p.setPathEffect(new CornerPathEffect(.12f * s));
        c.drawPath(t, p);
        p.setPathEffect(null);
    }
}
