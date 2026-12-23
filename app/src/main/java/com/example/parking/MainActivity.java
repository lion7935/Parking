package com.example.parking;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothManager;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.hardware.*;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.text.format.DateUtils;
import android.view.*;
import android.widget.*;
import java.util.ArrayList;
import java.util.List;

public class MainActivity extends Activity implements SensorEventListener {
    private TextView status, floorText, timeText, distance, find, setupTitle;
    private LinearLayout finder, setup;
    private FloorView floors;
    private PathView map;
    private ArrowView arrow;
    private SensorManager sensors;
    private float azimuth, pressure = Float.NaN;
    private boolean finding;
    private int target;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        sensors = getSystemService(SensorManager.class);
        buildUi();
        List<String> ask = new ArrayList<>();
        for (String p : wanted()) if (!granted(p)) ask.add(p);
        if (!ask.isEmpty()) requestPermissions(ask.toArray(new String[0]), 1);
    }

    private List<String> wanted() {
        List<String> l = new ArrayList<>();
        l.add(Manifest.permission.ACCESS_FINE_LOCATION);
        l.add(Manifest.permission.ACCESS_COARSE_LOCATION);
        l.add(Manifest.permission.ACTIVITY_RECOGNITION);
        if (Build.VERSION.SDK_INT >= 31) l.add(Manifest.permission.BLUETOOTH_CONNECT);
        if (Build.VERSION.SDK_INT >= 33) l.add(Manifest.permission.POST_NOTIFICATIONS);
        return l;
    }

    // ---------- 화면 ----------
    private int dp(float v) { return Ui.dp(this, v); }

    private void buildUi() {
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Ui.BG);
        scroll.setForceDarkAllowed(false);
        scroll.setClipToPadding(false);
        LinearLayout root = Ui.box(this, LinearLayout.VERTICAL);
        scroll.addView(root);
        // 안드로이드 14 이하는 시스템이 여백을 처리해 아래 함수가 불리지 않으므로 기본값을 먼저 준다
        scroll.setPadding(dp(16), dp(12), dp(16), dp(20));
        scroll.setOnApplyWindowInsetsListener((v, in) -> {
            android.graphics.Insets s = Build.VERSION.SDK_INT >= 30
                    ? in.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout()) : in.getSystemWindowInsets();
            v.setPadding(s.left + dp(16), s.top + dp(12), s.right + dp(16), s.bottom + dp(20));
            return in;
        });
        getWindow().setStatusBarColor(Ui.BG);
        getWindow().setNavigationBarColor(Ui.BG);
        scroll.setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);

        status = Ui.text(this, "", 15, Ui.SOFT, true);
        root.addView(status);

        // 저장된 층
        LinearLayout hero = Ui.card(this);
        hero.setPadding(0, 0, 0, dp(18));
        floors = new FloorView(this);
        hero.addView(floors, Ui.lp(this, -1, dp(210), 0, 0));
        LinearLayout row = Ui.box(this, LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(18), 0, dp(18), 0);
        LinearLayout words = Ui.box(this, LinearLayout.VERTICAL);
        floorText = Ui.text(this, "", 30, Ui.INK, true);
        timeText = Ui.text(this, "", 15, Ui.SOFT, false);
        words.addView(floorText);
        words.addView(timeText);
        row.addView(words, new LinearLayout.LayoutParams(0, -2, 1));
        TextView down = Ui.button(this, "▼", Ui.LILAC, Ui.INK, () -> changeFloor(-1));
        down.setContentDescription("한 층 아래로 고치기");
        TextView up = Ui.button(this, "▲", Ui.LILAC, Ui.INK, () -> changeFloor(1));
        up.setContentDescription("한 층 위로 고치기");
        row.addView(down, new LinearLayout.LayoutParams(dp(56), dp(56)));
        LinearLayout.LayoutParams gap = new LinearLayout.LayoutParams(dp(56), dp(56));
        gap.leftMargin = dp(8);
        row.addView(up, gap);
        hero.addView(row, Ui.lp(this, -1, -2, 0, 14));
        root.addView(hero, Ui.lp(this, -1, -2, 0, 10));

        find = Ui.button(this, "", Ui.CORAL, 0xFFFFFFFF, this::toggleFinding);
        find.setTextSize(20);
        find.setMinHeight(dp(66));
        root.addView(find, Ui.lp(this, -1, -2, 0, 12));

        // 안내 화살표
        finder = Ui.card(this);
        finder.setGravity(Gravity.CENTER_HORIZONTAL);
        arrow = new ArrowView(this);
        finder.addView(arrow, new LinearLayout.LayoutParams(dp(170), dp(170)));
        distance = Ui.text(this, "", 22, Ui.INK, true);
        distance.setGravity(Gravity.CENTER);
        finder.addView(distance, Ui.lp(this, -1, -2, 0, 12));
        root.addView(finder, Ui.lp(this, -1, -2, 0, 12));

        // 발자국 지도
        LinearLayout walk = Ui.card(this);
        walk.addView(Ui.text(this, "걸어온 발자국", 17, Ui.INK, true));
        map = new PathView(this);
        walk.addView(map, Ui.lp(this, -1, dp(190), 0, 6));
        root.addView(walk, Ui.lp(this, -1, -2, 0, 12));

        LinearLayout a = Ui.box(this, LinearLayout.HORIZONTAL), c = Ui.box(this, LinearLayout.HORIZONTAL);
        pair(a, Ui.button(this, "🅿️ 지금 여기 저장", Ui.YELLOW, Ui.INK, this::saveHere),
                Ui.button(this, "🌱 여기가 지상", Ui.MINT, Ui.INK, this::markGround));
        pair(c, Ui.button(this, "🗺️ 입구까지 지도", Ui.PINK, Ui.INK, this::openMap),
                Ui.button(this, "✋ 기록 멈추기", Ui.LILAC, Ui.INK, this::stopRecording));
        root.addView(a, Ui.lp(this, -1, -2, 0, 12));
        root.addView(c, Ui.lp(this, -1, -2, 0, 10));

        setup = Ui.card(this);
        setupTitle = Ui.text(this, "", 17, Ui.INK, true);
        root.addView(setup, Ui.lp(this, -1, -2, 0, 12));
        setContentView(scroll);
    }

    private void pair(LinearLayout row, View l, View r) {
        row.addView(l, new LinearLayout.LayoutParams(0, -1, 1));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -1, 1);
        p.leftMargin = dp(10);
        row.addView(r, p);
    }

    private void refresh() {
        SharedPreferences p = Store.get(this);
        switch (ParkingService.phase) {
            case DRIVE: status.setText("🚗 차와 함께 달리는 중"); break;
            case HOLD: status.setText("🐥 주차한 곳을 확인하고 있어요"); break;
            case WALK: status.setText("🐾 발자국을 기록하고 있어요"); break;
            default: status.setText(p.contains("error") ? "⚠️ " + p.getString("error", "") : "😴 쉬는 중");
        }
        boolean has = p.contains("time"), known = p.contains("floor");
        floors.set(has && known ? p.getInt("floor", 0) : null);
        floorText.setText(!has ? "아직 비어 있어요" : known ? Logic.label(p.getInt("floor", 0)) : "몇 층인가요?");
        long now = System.currentTimeMillis(), at = p.getLong("time", 0);
        String when = now - at < DateUtils.MINUTE_IN_MILLIS ? "방금"
                : DateUtils.getRelativeTimeSpanString(at, now, DateUtils.MINUTE_IN_MILLIS) + "에";
        timeText.setText(!has ? "차에서 내리면 저장할게요" : when + (known ? " 주차했어요" : " 저장. ▼▲로 알려 주세요"));
        if (!finding) map.path = Logic.decode(p.getString("path", ""));
        map.invalidate();
        find.setText(finding ? "그만 찾기" : "내 차 찾으러 가기");
        finder.setVisibility(finding ? View.VISIBLE : View.GONE);
        refreshSetup();
    }

    private void refreshSetup() {
        setup.removeAllViews();
        setup.addView(setupTitle);
        int left = 0;
        left += check(granted(Manifest.permission.ACCESS_FINE_LOCATION)
                && granted(Manifest.permission.ACCESS_BACKGROUND_LOCATION), "위치 '항상 허용'", this::appSettings);
        left += check(granted(Manifest.permission.ACTIVITY_RECOGNITION), "신체 활동 (걸음 세기)", this::appSettings);
        if (Build.VERSION.SDK_INT >= 31) left += check(granted(Manifest.permission.BLUETOOTH_CONNECT), "근처 기기 (차 블루투스)", this::appSettings);
        if (Build.VERSION.SDK_INT >= 33) left += check(granted(Manifest.permission.POST_NOTIFICATIONS), "알림", this::appSettings);
        String car = Store.get(this).getString("carName", null);
        boolean chosen = Store.get(this).contains("car");
        left += check(chosen, chosen ? "내 차: " + (car == null ? "선택됨" : car) + " (바꾸기)" : "내 차 블루투스 고르기", this::chooseCar);
        left += check(getSystemService(PowerManager.class).isIgnoringBatteryOptimizations(getPackageName()),
                "배터리 '제한 없음'", () -> open(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)));
        if (sensors.getDefaultSensor(Sensor.TYPE_PRESSURE) == null)
            check(false, "이 휴대폰은 기압 센서가 없어 층수를 직접 골라야 해요", () -> { });
        if (sensors.getDefaultSensor(Sensor.TYPE_STEP_DETECTOR) == null)
            check(false, "이 휴대폰은 걸음 센서가 없어 발자국을 남길 수 없어요", () -> { });
        setupTitle.setText(left == 0 ? "준비 완료" : "준비할 것 " + left + "개");
    }

    private int check(boolean ok, String label, Runnable r) {
        TextView t = Ui.text(this, (ok ? "✅  " : "👉  ") + label, 16, ok ? Ui.SOFT : Ui.INK, !ok);
        t.setMinHeight(dp(48));
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setOnClickListener(v -> r.run());
        setup.addView(t);
        return ok ? 0 : 1;
    }

    // ---------- 동작 ----------
    private boolean granted(String p) { return checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED; }

    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }

    private void open(Intent i) {
        try { startActivity(i); } catch (android.content.ActivityNotFoundException e) { toast("열 수 있는 화면이 없어요"); }
    }

    private void appSettings() {
        open(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName())));
    }

    private void saveHere() {
        if (!granted(Manifest.permission.ACCESS_FINE_LOCATION)) { toast("위치 권한을 허용해 주세요"); return; }
        Runnable go = () -> {
            stopFinding();
            startForegroundService(new Intent(this, ParkingService.class).setAction(ParkingService.SAVE));
        };
        if (!Store.get(this).contains("time")) { go.run(); return; }
        new AlertDialog.Builder(this).setTitle("여기로 새로 저장할까요?").setMessage("지금 저장된 주차 위치는 지워져요.")
                .setPositiveButton("저장", (d, i) -> go.run()).setNegativeButton("취소", null).show();
    }

    private void stopRecording() {
        if (ParkingService.phase == Trip.Phase.IDLE) { toast("지금은 기록하고 있지 않아요"); return; }
        stopService(new Intent(this, ParkingService.class));
    }

    /** 지상 1층의 기압을 알려준다. 방금 저장한 기록에 층이 없으면 바로 계산한다. */
    private void markGround() {
        if (Float.isNaN(pressure)) { toast("기압을 읽을 수 없어요"); return; }
        SharedPreferences p = Store.get(this);
        long now = System.currentTimeMillis();
        SharedPreferences.Editor ed = p.edit().putFloat("ground", pressure).putLong("groundAt", now);
        if (p.contains("parked") && !p.contains("entrance") && now - p.getLong("time", 0) < ParkingService.GROUND_VALID_MS) {
            int floor = Logic.floor(pressure, p.getFloat("parked", 0), ParkingService.perFloor(p));
            ed.putFloat("entrance", pressure).putInt("floor", floor);
            toast("주차한 곳은 " + Logic.label(floor) + " 같아요");
        } else toast("지상 1층으로 기억했어요. 2시간 동안 층수 계산에 써요");
        ed.apply();
        refresh();
    }

    private void chooseCar() {
        if (Build.VERSION.SDK_INT >= 31 && !granted(Manifest.permission.BLUETOOTH_CONNECT)) {
            toast("'근처 기기' 권한을 허용해 주세요"); return;
        }
        BluetoothAdapter a = getSystemService(BluetoothManager.class).getAdapter();
        if (a == null) { toast("블루투스를 지원하지 않는 기기예요"); return; }
        List<BluetoothDevice> list = new ArrayList<>(a.getBondedDevices());
        if (list.isEmpty()) { toast("블루투스를 켜고 차량을 먼저 페어링해 주세요"); return; }
        String[] names = new String[list.size()];
        for (int i = 0; i < names.length; i++) names[i] = String.valueOf(list.get(i).getName());
        new AlertDialog.Builder(this).setTitle("어떤 게 내 차인가요?").setItems(names, (d, i) -> {
            Store.get(this).edit().putString("car", list.get(i).getAddress()).putString("carName", names[i]).apply();
            refresh();
        }).show();
    }

    private void changeFloor(int delta) {
        SharedPreferences p = Store.get(this);
        if (!p.contains("time")) { toast("저장된 주차 기록이 없어요"); return; }
        int floor = p.getInt("floor", 0) + delta;
        SharedPreferences.Editor ed = p.edit().putInt("floor", floor);
        if (p.contains("entrance") && p.contains("parked")) {
            // 여러 번 눌러 지나가는 층이 보정에 남지 않도록, 항상 저장 당시 값에서 다시 계산
            ed.putFloat("perFloor", Logic.calibrate(p.getFloat("entrance", 0), p.getFloat("parked", 0), floor,
                    p.getFloat("basePerFloor", Logic.DEFAULT_HPA_PER_FLOOR)));
        }
        ed.apply();
        refresh();
    }

    private void toggleFinding() {
        if (finding) { stopFinding(); return; }
        if (Logic.decode(Store.get(this).getString("path", "")).size() < 2) { toast("아직 발자국 기록이 없어요"); return; }
        new AlertDialog.Builder(this).setTitle("발자국이 끝난 곳에 서 있나요?")
                .setMessage("차에서 내려 나왔던 출입문 앞에서 시작하면 정확해요. 휴대폰은 정면으로 들어 주세요.")
                .setPositiveButton("출발", (d, i) -> startFinding()).setNegativeButton("취소", null).show();
    }

    private void startFinding() {
        stopService(new Intent(this, ParkingService.class));
        map.path = Logic.decode(Store.get(this).getString("path", ""));
        finding = true;
        target = map.path.size() - 1;
        map.me = map.path.get(target).clone();
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        refresh();
        guide();
    }

    private void stopFinding() {
        finding = false;
        map.me = null;
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        refresh();
    }

    private void guide() {
        target = Logic.nextTarget(map.path, map.me, target);
        if (target == 0 && Math.hypot(map.me[0], map.me[1]) < 2) {
            stopFinding();
            new AlertDialog.Builder(this).setTitle("🎉 도착!").setMessage("차가 이 근처에 있어요.").setPositiveButton("고마워", null).show();
            return;
        }
        arrow.angle = Logic.arrow(map.me, map.path.get(target), azimuth);
        distance.setText("차까지 약 " + Math.round(Logic.remaining(map.path, map.me, target)) + "m");
        arrow.invalidate();
        map.invalidate();
    }

    private void openMap() {
        SharedPreferences p = Store.get(this);
        String lat = p.getString("lat", null), lon = p.getString("lon", null);
        if (lat == null) { toast("저장된 GPS 위치가 없어요"); return; }
        open(new Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=" + lat + "," + lon + "(" + Uri.encode("주차장") + ")")));
    }

    // ---------- 생명주기와 센서 ----------
    @Override protected void onResume() {
        super.onResume();
        ParkingService.listener = this::refresh;
        for (int type : new int[] {Sensor.TYPE_STEP_DETECTOR, Sensor.TYPE_ROTATION_VECTOR, Sensor.TYPE_PRESSURE}) {
            Sensor s = sensors.getDefaultSensor(type);
            if (s != null) sensors.registerListener(this, s, SensorManager.SENSOR_DELAY_UI);
        }
        refresh();
    }

    @Override protected void onPause() {
        super.onPause();
        ParkingService.listener = null;
        sensors.unregisterListener(this);
    }

    @Override public void onRequestPermissionsResult(int code, String[] p, int[] r) { refresh(); }

    @Override public void onSensorChanged(SensorEvent e) {
        switch (e.sensor.getType()) {
            case Sensor.TYPE_PRESSURE:
                pressure = Float.isNaN(pressure) ? e.values[0] : pressure * .8f + e.values[0] * .2f;
                return;
            case Sensor.TYPE_ROTATION_VECTOR:
                float[] r = new float[9], o = new float[3];
                SensorManager.getRotationMatrixFromVector(r, e.values);
                azimuth = SensorManager.getOrientation(r, o)[0];
                break;
            case Sensor.TYPE_STEP_DETECTOR:
                if (finding) map.me = Logic.step(map.me, azimuth);
                break;
        }
        if (finding) guide();
    }

    @Override public void onAccuracyChanged(Sensor s, int a) { }
}
