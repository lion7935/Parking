package com.example.parking;

import java.util.ArrayList;
import java.util.List;

/** 주행 → 확인 → 걷기 단계 판단. 안드로이드에 의존하지 않아 PC에서 테스트할 수 있다. */
public final class Trip {
    public enum Phase { IDLE, DRIVE, HOLD, WALK }

    public Phase phase = Phase.IDLE;
    public float pressure = Float.NaN;  // 지금 기압
    public float ground = Float.NaN;    // 지상 1층(입구) 기압
    public float parked = Float.NaN;    // 차를 세운 곳의 기압
    public double lat = Double.NaN, lon = Double.NaN;
    public final List<float[]> path = new ArrayList<>();
    private boolean manual;

    /** 차 블루투스 연결. 잠깐 끊겼다 붙은 경우에는 입구 기록을 지우지 않는다. */
    public void drive() {
        phase = Phase.DRIVE;
        manual = false;
        parked = Float.NaN;
        path.clear();
    }

    /** 지하에서 시동을 건 경우: 저장된 층과 지금 기압으로 지상 기압을 거꾸로 구한다. */
    public void anchor(int savedFloor, float hpaPerFloor) {
        if (phase == Phase.DRIVE && Float.isNaN(ground) && !Float.isNaN(pressure)) {
            ground = pressure + savedFloor * hpaPerFloor;
        }
    }

    /** @return 새로 저장 절차를 시작했으면 true */
    public boolean park(boolean byUser) {
        if (!byUser && (phase == Phase.HOLD || phase == Phase.WALK)) return false; // 끊김 신호 중복
        phase = Phase.HOLD;
        manual = byUser;
        parked = Float.NaN;
        path.clear();
        path.add(new float[] {0, 0});
        return true;
    }

    /** 차에서 내린 직후의 기압을 고정한다. 이후 계단을 올라가도 층이 바뀌지 않는다. */
    public void settle() {
        if (phase == Phase.HOLD && Float.isNaN(parked)) parked = pressure;
    }

    public void commit() {
        settle();
        phase = Phase.WALK;
    }

    public void onPressure(float v) {
        pressure = Float.isNaN(pressure) ? v : pressure * 0.8f + v * 0.2f;
    }

    /** 정확한 GPS가 마지막으로 잡힌 곳 = 주차장 입구 */
    public void onFix(double la, double lo, float accuracy) {
        if (accuracy > 20) return;
        if (phase == Phase.DRIVE) {
            lat = la; lon = lo;
            if (!Float.isNaN(pressure)) ground = pressure;
        } else if (phase == Phase.HOLD && manual) { // 직접 저장: 위치만 쓴다
            lat = la; lon = lo;
        }
    }

    public boolean onStep(float azimuth) {
        if (phase != Phase.HOLD && phase != Phase.WALK) return false;
        path.add(Logic.step(path.get(path.size() - 1), azimuth));
        return true;
    }
}
