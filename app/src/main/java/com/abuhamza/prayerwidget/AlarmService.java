package com.abuhamza.prayerwidget;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.util.Log;

import androidx.core.app.NotificationCompat;

public class AlarmService extends Service {
    private int alarmId = 0;
    private static final String TAG = "AlarmService";
    public static final String ACTION_START = "com.abuhamza.prayerwidget.ALARM_START";
    public static final String ACTION_DISMISS = "com.abuhamza.prayerwidget.ALARM_DISMISS";
    public static final String ACTION_SNOOZE = "com.abuhamza.prayerwidget.ALARM_SNOOZE";
    public static final String ACTION_CLOSE_UI = "com.abuhamza.prayerwidget.ALARM_CLOSE_UI";

    private static final String CHANNEL_ID = "alarm_ring";
    private static final int NOTIF_ID = 2001;
    private static final long MAX_RING_MS = 10 * 60 * 1000L; // auto-stop after 10 min

    private MediaPlayer player;
    private PowerManager.WakeLock wakeLock;
    private AudioManager audioManager;
    private AudioFocusRequest focusRequest; // API 26+
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable timeout = this::stopRinging;
    private boolean ringing = false;

    @Override
    public IBinder onBind(Intent intent) { return null; }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent != null ? intent.getAction() : null;

        if (ACTION_DISMISS.equals(action)) {
            stopRinging();
        } else if (ACTION_SNOOZE.equals(action)) {
            AlarmScheduler.scheduleSnooze(this, new AlarmPrefs(this).getSnoozeMinutes(), alarmId);
            stopRinging();
        } else if (!ringing) {
            alarmId = intent != null ? intent.getIntExtra(AlarmScheduler.EXTRA_ALARM_ID, 0) : 0;
            boolean isTest = intent != null
                    && intent.getBooleanExtra(AlarmScheduler.EXTRA_TEST, false);
            startRinging(isTest);
        }
        return START_NOT_STICKY;
    }

    private void startRinging(boolean isTest) {
        ringing = true;

        // Must happen quickly after startForegroundService()
        Notification n = buildNotification(isTest);
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
        } else {
            startForeground(NOTIF_ID, n);
        }

        PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "prayerwidget:alarm");
        wakeLock.acquire(MAX_RING_MS + 5000);

        requestAudioFocus();
        startAudio();
        handler.postDelayed(timeout, MAX_RING_MS);
    }

    private Notification buildNotification(boolean isTest) {
        NotificationManager nm = getSystemService(NotificationManager.class);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel ch = new NotificationChannel(
                    CHANNEL_ID, "Alarm", NotificationManager.IMPORTANCE_HIGH);
            ch.setSound(null, null); // the MediaPlayer makes the sound, not the notification
            ch.enableVibration(false);
            nm.createNotificationChannel(ch);
        }

        PendingIntent open = PendingIntent.getActivity(this, 0,
                new Intent(this, AlarmActivity.class)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Alarm alarm = new AlarmStore(this).get(alarmId);
        String title = isTest ? "Test alarm"
                : (alarm != null && !alarm.label.isEmpty() ? alarm.label : "Alarm");

        return new NotificationCompat.Builder(this, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                .setContentTitle(title)
                .setContentText("Tap to open")
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setPriority(NotificationCompat.PRIORITY_MAX)
                .setOngoing(true)
                .setContentIntent(open)
                .setFullScreenIntent(open, true)
                .addAction(0, "Snooze", servicePi(ACTION_SNOOZE, 2))
                .addAction(0, "Dismiss", servicePi(ACTION_DISMISS, 1))
                .build();
    }

    private PendingIntent servicePi(String action, int code) {
        return PendingIntent.getService(this, code,
                new Intent(this, AlarmService.class).setAction(action),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private void startAudio() {
        Alarm alarm = new AlarmStore(this).get(alarmId);
        String own = alarm != null ? alarm.soundUri : null;
        String global = new AlarmPrefs(this).getSoundUri();

        if (own != null && play(Uri.parse(own))) return;
        if (global != null && play(Uri.parse(global))) return;

        Uri fallback = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);
        if (fallback == null) fallback = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE);
        play(fallback);
    }

    private boolean play(Uri uri) {
        try {
            releasePlayer();
            player = new MediaPlayer();
            player.setAudioAttributes(alarmAttributes());
            player.setDataSource(this, uri);
            player.setLooping(true);
            player.prepare();
            player.start();
            return true;
        } catch (Exception e) {
            Log.e(TAG, "Could not play " + uri, e);
            releasePlayer();
            return false;
        }
    }

    private AudioAttributes alarmAttributes() {
        return new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build();
    }

    @SuppressWarnings("deprecation")
    private void requestAudioFocus() {
        audioManager = (AudioManager) getSystemService(AUDIO_SERVICE);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            focusRequest = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                    .setAudioAttributes(alarmAttributes()).build();
            audioManager.requestAudioFocus(focusRequest);
        } else {
            audioManager.requestAudioFocus(null, AudioManager.STREAM_ALARM,
                    AudioManager.AUDIOFOCUS_GAIN);
        }
    }

    @SuppressWarnings("deprecation")
    private void abandonAudioFocus() {
        if (audioManager == null) return;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            if (focusRequest != null) audioManager.abandonAudioFocusRequest(focusRequest);
        } else {
            audioManager.abandonAudioFocus(null);
        }
    }

    private void releasePlayer() {
        if (player != null) {
            try { player.stop(); } catch (Exception ignored) { }
            player.release();
            player = null;
        }
    }

    private void stopRinging() {
        ringing = false;
        handler.removeCallbacks(timeout);
        releasePlayer();
        abandonAudioFocus();
        if (wakeLock != null && wakeLock.isHeld()) wakeLock.release();
        sendBroadcast(new Intent(ACTION_CLOSE_UI).setPackage(getPackageName())); // closes AlarmActivity
        stopForeground(STOP_FOREGROUND_REMOVE);
        stopSelf();
    }

    @Override
    public void onDestroy() {
        handler.removeCallbacks(timeout);
        releasePlayer();
        super.onDestroy();
    }
}