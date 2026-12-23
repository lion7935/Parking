import com.example.parking.Logic;
import com.example.parking.Trip;
import java.util.*;

public class LogicTest {
    static void check(boolean ok, String name) {
        if (!ok) throw new AssertionError(name);
        System.out.println("통과: " + name);
    }
    public static void main(String[] args) {
        check(Logic.floor(1013f, 1014.08f, 0.36f) == -3, "지하 3층");
        check(Logic.floor(1013f, 1012.28f, 0.36f) == 2, "지상 3층");
        check(Logic.floor(1013f, 1013.1f, 0.36f) == 0, "입구와 같은 층");
        check(Logic.label(-3).equals("지하 3층") && Logic.label(0).equals("지상 1층"), "층 표시");
        check(Math.abs(Logic.calibrate(1013f, 1014f, -2, 0.36f) - 0.5f) < 0.001, "층 보정");
        check(Logic.calibrate(1013f, 1020f, -1, 0.36f) == 0.36f, "이상값 무시");

        // 동쪽 20걸음, 북쪽 10걸음 걸은 뒤 화살표만 따라 돌아오기
        List<float[]> path = new ArrayList<>();
        float[] p = {0, 0};
        path.add(p);
        for (int i = 0; i < 30; i++) {
            p = Logic.step(p, i < 20 ? (float) Math.PI / 2 : 0);
            path.add(p);
        }
        float[] me = p.clone();
        int target = path.size() - 1, steps = 0;
        while (Math.hypot(me[0], me[1]) >= 2 && steps < 100) {
            target = Logic.nextTarget(path, me, target);
            me = Logic.step(me, (float) Math.toRadians(Logic.arrow(me, path.get(target), 0)));
            steps++;
        }
        check(steps <= 35, "경로 되짚기 (" + steps + "걸음)");
        check(Logic.decode(Logic.encode(path)).size() == path.size(), "경로 저장/복원");
        check(Math.abs(Logic.remaining(path, p, path.size() - 1) - 21) < 0.01, "남은 거리 21m");
        trips();
    }

    static void air(Trip t, float hpa) { for (int i = 0; i < 60; i++) t.onPressure(hpa); }

    static int floorOf(Trip t) { return Logic.floor(t.ground, t.parked, 0.36f); }

    static void trips() {
        // 입구 통과 → 지하 3층, 그 사이 블루투스가 잠깐 끊김
        Trip t = new Trip();
        t.drive(); air(t, 1013f); t.onFix(37.5, 127, 8);
        air(t, 1014.08f);
        t.park(false); t.onStep(0); t.drive();
        check(t.phase == Trip.Phase.DRIVE && t.path.isEmpty(), "잠깐 끊김은 저장하지 않음");
        t.park(false); t.commit();
        check(floorOf(t) == -3 && t.lat == 37.5, "끊긴 뒤에도 지하 3층 유지");

        // 저장까지 된 뒤 다시 연결되어도 입구 기록 유지
        t.drive(); air(t, 1013.72f); t.park(false); t.commit();
        check(floorOf(t) == -2, "저장 후 재연결, 지하 2층으로 이동");

        // 내린 뒤 계단으로 지상에 올라가도 층이 그대로
        t = new Trip();
        t.drive(); air(t, 1013f); t.onFix(37.5, 127, 8); air(t, 1014.08f);
        t.park(false); t.settle(); air(t, 1013f); t.onFix(1, 1, 5); t.commit();
        check(floorOf(t) == -3 && t.lat == 37.5, "내린 뒤 이동은 층과 위치에 영향 없음");
        t.onStep(0);
        check(!t.park(false) && t.path.size() == 2, "끊김 신호 중복 무시");

        // 다음 날 기압이 달라진 상태로 지하 3층에서 출발해 지하 1층으로
        t = new Trip();
        t.drive(); air(t, 1005f); t.anchor(-3, 0.36f); air(t, 1005f - 0.72f);
        t.park(false); t.commit();
        check(floorOf(t) == -1, "GPS 없이 지하 3층에서 지하 1층으로");

        // 입구 기록이 전혀 없으면 층을 지어내지 않음
        t = new Trip();
        air(t, 1014f); t.park(true); t.onFix(37.1, 127.1, 9); t.commit();
        check(Float.isNaN(t.ground) && t.lat == 37.1, "직접 저장: 위치만 기록, 층은 모름");
    }
}
