package com.example.parking;

import android.app.*;
import android.content.Intent;
import android.content.SharedPreferences;
import android.hardware.*;
import android.location.*;
import android.os.*;

/** 운전 중: 입구의 GPS·기압 기록. 하차 후: 층수 저장, 걸어간 경로 기록. 판단은 Trip이 한다. */
public class ParkingService extends Service implements SensorEventListener, LocationListener {
    /** DRIVE/PARK = 블루투스 연결/끊김, SAVE = 사용자가 직접 저장 */
    static final String DRIVE = "drive", PARK = "park", SAVE = "save";
    /** 블루투스가 이 시간 안에 다시 붙으면 잠깐 끊긴 것으로 본다 */
    static final long HOLD_MS = 20_000, SETTLE_MS = 3_000, WALK_MS = 5 * 60_000L, MAX_MS = 12 * 3600_000L;
    /** '여기가 지상'으로 알려준 기압의 유효 시간. 날씨에 따라 기압이 변하기 때문 */
    static final long GROUND_VALID_MS = 2 * 3600_000L;

    static Trip.Phase phase = Trip.Phase.IDLE;
    static Runnable listener; // 화면 갱신용

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Trip trip = new Trip();
    private SensorManager sensors;
    private LocationManager locations;
    private PowerManager.WakeLock wake;
    private float azimuth;

    private final Runnable settle = trip::settle, save = this::save, finish = this::stopSelf, anchor = this::anchor;

    @Override public IBinder onBind(Intent i) { return null; }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent == null ? null : intent.getAction();
        boolean driving = DRIVE.equals(action);
        try {
            startForeground(1, notice(driving ? "차와 함께 달리는 중이에요" : "주차한 곳을 확인하고 있어요"));
        } catch (RuntimeException e) {
            Store.get(this).edit().putString("error", "위치 권한을 '항상 허용'으로 바꿔 주세요").apply();
            stopSelf();
            return START_NOT_STICKY;
        }
        if (action == null) { stopSelf(); return START_NOT_STICKY; }
        listen();
        if (driving) {
            clearTimers();
            trip.drive();
            handler.postDelayed(anchor, SETTLE_MS);
            handler.postDelayed(finish, MAX_MS);
        } else if (trip.park(SAVE.equals(action))) {
            clearTimers();
            handler.postDelayed(settle, SETTLE_MS);
            handler.postDelayed(save, SAVE.equals(action) ? SETTLE_MS + 500 : HOLD_MS);
        }
        changed();
        return START_NOT_STICKY;
    }

    private void clearTimers() {
        for (Runnable r : new Runnable[] {settle, save, finish, anchor}) handler.removeCallbacks(r);
    }

    private void changed() {
        phase = trip.phase;
        if (listener != null) listener.run();
    }

    private void listen() {
        if (sensors != null) return;
        wake = getSystemService(PowerManager.class).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "parking:sensors");
        wake.acquire(MAX_MS + WALK_MS);
        sensors = getSystemService(SensorManager.class);
        for (int type : new int[] {Sensor.TYPE_PRESSURE, Sensor.TYPE_STEP_DETECTOR, Sensor.TYPE_ROTATION_VECTOR}) {
            Sensor s = sensors.getDefaultSensor(type);
            if (s != null) sensors.registerListener(this, s, SensorManager.SENSOR_DELAY_UI);
        }
        locations = getSystemService(LocationManager.class);
        try {
            locations.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000, 0, this);
        } catch (SecurityException | IllegalArgumentException ignored) { }
    }

    private void anchor() {
        SharedPreferences p = Store.get(this);
        if (p.contains("floor")) trip.anchor(p.getInt("floor", 0), perFloor(p));
    }

    static float perFloor(SharedPreferences p) {
        return p.getFloat("perFloor", Logic.DEFAULT_HPA_PER_FLOOR);
    }

    @Override public void onLocationChanged(Location l) {
        trip.onFix(l.getLatitude(), l.getLongitude(), l.getAccuracy());
    }

    // 안드로이드 10에서는 이 두 메서드가 없으면 GPS를 끄고 켤 때 앱이 멈춘다
    @Override public void onProviderEnabled(String provider) { }
    @Override public void onProviderDisabled(String provider) { }
    @Override public void onStatusChanged(String provider, int status, Bundle extras) { }

    @Override public void onSensorChanged(SensorEvent e) {
        switch (e.sensor.getType()) {
            case Sensor.TYPE_PRESSURE:
                trip.onPressure(e.values[0]);
                break;
            case Sensor.TYPE_ROTATION_VECTOR:
                float[] r = new float[9], o = new float[3];
                SensorManager.getRotationMatrixFromVector(r, e.values);
                azimuth = SensorManager.getOrientation(r, o)[0];
                break;
            case Sensor.TYPE_STEP_DETECTOR:
                // 확인 중(HOLD)인 걸음은 메모리에만 두고, 저장이 확정되면 함께 쓴다
                if (trip.onStep(azimuth) && trip.phase == Trip.Phase.WALK) {
                    Store.get(this).edit().putString("path", Logic.encode(trip.path)).apply();
                    changed();
                }
                break;
        }
    }

    @Override public void onAccuracyChanged(Sensor s, int a) { }

    private void save() {
        trip.commit();
        SharedPreferences p = Store.get(this);
        long now = System.currentTimeMillis();
        float ground = trip.ground;
        if (Float.isNaN(ground) && now - p.getLong("groundAt", 0) < GROUND_VALID_MS) ground = p.getFloat("ground", Float.NaN);
        SharedPreferences.Editor ed = p.edit()
                .putLong("time", now)
                .putString("path", Logic.encode(trip.path))
                .putFloat("basePerFloor", perFloor(p))
                .remove("floor").remove("lat").remove("lon")
                .remove("entrance").remove("parked").remove("error");
        if (!Double.isNaN(trip.lat)) {
            ed.putString("lat", String.valueOf(trip.lat)).putString("lon", String.valueOf(trip.lon));
        }
        if (!Float.isNaN(trip.parked)) ed.putFloat("parked", trip.parked);
        String text = "저장했어요. 몇 층인지 알려 주세요";
        if (!Float.isNaN(ground) && !Float.isNaN(trip.parked)) {
            int floor = Logic.floor(ground, trip.parked, perFloor(p));
            ed.putInt("floor", floor).putFloat("entrance", ground);
            text = Logic.label(floor) + "에 주차한 것 같아요";
        }
        ed.apply();
        getSystemService(NotificationManager.class).notify(1, notice(text));
        handler.postDelayed(finish, WALK_MS);
        changed();
    }

    private Notification notice(String text) {
        NotificationManager nm = getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel("p", "주차 기록", NotificationManager.IMPORTANCE_DEFAULT));
        PendingIntent open = PendingIntent.getActivity(this, 0,
                new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Builder(this, "p")
                .setSmallIcon(R.drawable.ic_car)
                .setColor(0xFFE8604C)
                .setContentTitle("주차 기억").setContentText(text)
                .setContentIntent(open).build();
    }

    @Override public void onDestroy() {
        if (trip.phase == Trip.Phase.HOLD) save(); // 확인 중에 꺼지면 버리지 않고 저장
        boolean saved = trip.phase == Trip.Phase.WALK;
        handler.removeCallbacksAndMessages(null);
        if (sensors != null) sensors.unregisterListener(this);
        if (locations != null) locations.removeUpdates(this);
        if (wake != null && wake.isHeld()) wake.release();
        stopForeground(saved ? STOP_FOREGROUND_DETACH : STOP_FOREGROUND_REMOVE); // 저장 결과 알림은 남겨 둔다
        trip.phase = Trip.Phase.IDLE;
        changed();
    }
}
