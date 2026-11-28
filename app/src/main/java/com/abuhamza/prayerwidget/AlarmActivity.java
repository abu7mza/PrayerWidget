package com.abuhamza.prayerwidget;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Build;
import android.os.Bundle;
import android.view.WindowManager;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

public class AlarmActivity extends AppCompatActivity {

    private final BroadcastReceiver closeReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) { finish(); }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true);
            setTurnScreenOn(true);
        }
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        setContentView(R.layout.activity_alarm);

        findViewById(R.id.btn_dismiss).setOnClickListener(v -> sendToService(AlarmService.ACTION_DISMISS));
        findViewById(R.id.btn_snooze).setOnClickListener(v -> sendToService(AlarmService.ACTION_SNOOZE));

        ContextCompat.registerReceiver(this, closeReceiver,
                new IntentFilter(AlarmService.ACTION_CLOSE_UI),
                ContextCompat.RECEIVER_NOT_EXPORTED);
    }

    private void sendToService(String action) {
        startService(new Intent(this, AlarmService.class).setAction(action));
    }

    @Override
    protected void onDestroy() {
        unregisterReceiver(closeReceiver);
        super.onDestroy();
    }
}