package com.example.parking;

import java.util.ArrayList;
import java.util.List;

/** 안드로이드에 의존하지 않는 계산 코드 */
public final class Logic {
    /** 한 층(약 3m)의 기압 차이 기본값 */
    public static final float DEFAULT_HPA_PER_FLOOR = 0.36f;
    public static final float STEP_METERS = 0.7f;

    /** 0 = 지상 1층(입구 높이), 음수 = 지하. 기압은 내려갈수록 높아진다. */
    public static int floor(float entranceHpa, float parkedHpa, float hpaPerFloor) {
        return -Math.round((parkedHpa - entranceHpa) / hpaPerFloor);
    }

    /** 사용자가 알려준 층으로 한 층당 기압 차이를 보정. 이상한 값은 버린다. */
    public static float calibrate(float entranceHpa, float parkedHpa, int actualFloor, float current) {
        if (actualFloor == 0) return current;
        float v = (parkedHpa - entranceHpa) / -actualFloor;
        return (v >= 0.2f && v <= 0.7f) ? v : current;
    }

    public static String label(int floor) {
        return floor < 0 ? "지하 " + (-floor) + "층" : "지상 " + (floor + 1) + "층";
    }

    /** 방위각(라디안, 북=0, 동=+) 방향으로 한 걸음 이동 */
    public static float[] step(float[] p, float azimuth) {
        return new float[] {
            p[0] + STEP_METERS * (float) Math.sin(azimuth),
            p[1] + STEP_METERS * (float) Math.cos(azimuth) };
    }

    /** 되돌아갈 때 다음 목표 지점 번호. 2m 안에 들어오면 하나 앞으로. */
    public static int nextTarget(List<float[]> path, float[] pos, int index) {
        while (index > 0 && Math.hypot(path.get(index)[0] - pos[0], path.get(index)[1] - pos[1]) < 2.0) index--;
        return index;
    }

    /** 화살표 각도: 휴대폰 정면 기준 시계 방향(도) */
    public static float arrow(float[] pos, float[] target, float azimuth) {
        double bearing = Math.atan2(target[0] - pos[0], target[1] - pos[1]);
        double deg = Math.toDegrees(bearing - azimuth);
        return (float) ((deg % 360 + 360) % 360);
    }

    /** 차까지 남은 거리(m): 다음 목표까지 + 남은 경로 */
    public static double remaining(List<float[]> path, float[] pos, int index) {
        double d = Math.hypot(path.get(index)[0] - pos[0], path.get(index)[1] - pos[1]);
        for (int i = index; i > 0; i--) {
            d += Math.hypot(path.get(i)[0] - path.get(i - 1)[0], path.get(i)[1] - path.get(i - 1)[1]);
        }
        return d;
    }

    public static String encode(List<float[]> path) {
        StringBuilder s = new StringBuilder();
        for (float[] p : path) s.append(p[0]).append(',').append(p[1]).append(';');
        return s.toString();
    }

    public static List<float[]> decode(String s) {
        List<float[]> path = new ArrayList<>();
        for (String part : s.split(";")) {
            if (part.isEmpty()) continue;
            String[] xy = part.split(",");
            path.add(new float[] { Float.parseFloat(xy[0]), Float.parseFloat(xy[1]) });
        }
        return path;
    }
}
