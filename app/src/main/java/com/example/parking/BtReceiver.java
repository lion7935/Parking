package com.example.parking;

import android.bluetooth.BluetoothDevice;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class BtReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent intent) {
        String a = intent.getAction();
        boolean on = BluetoothDevice.ACTION_ACL_CONNECTED.equals(a);
        if (!on && !BluetoothDevice.ACTION_ACL_DISCONNECTED.equals(a)) return;
        BluetoothDevice d = intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE);
        String car = Store.get(c).getString("car", null);
        if (d == null || car == null || !car.equals(d.getAddress())) return;
        try {
            c.startForegroundService(new Intent(c, ParkingService.class)
                    .setAction(on ? ParkingService.DRIVE : ParkingService.PARK));
        } catch (RuntimeException e) {
            Store.get(c).edit().putString("error", "자동 실행이 막혔어요. 위치 권한을 '항상 허용'으로 바꿔 주세요").apply();
        }
    }
}
