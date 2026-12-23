package com.example.parking;

import android.content.Context;
import android.content.SharedPreferences;

final class Store {
    static SharedPreferences get(Context c) {
        return c.getSharedPreferences("parking", Context.MODE_PRIVATE);
    }
}
