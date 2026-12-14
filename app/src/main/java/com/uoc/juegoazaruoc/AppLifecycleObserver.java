package com.uoc.juegoazaruoc;

import android.app.Activity;
import android.app.Application;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.HashSet;
import java.util.Set;

public class AppLifecycleObserver implements Application.ActivityLifecycleCallbacks {

    private final Set<Integer> startedActivityIds = new HashSet<>();
    private final Handler bgHandler = new Handler(Looper.getMainLooper());
    private Runnable pendingPauseRunnable;

    @Override
    public void onActivityCreated(@NonNull Activity activity, @Nullable Bundle savedInstanceState) { }

    @Override
    public void onActivityStarted(@NonNull Activity activity) {
        if (pendingPauseRunnable != null) {
            bgHandler.removeCallbacks(pendingPauseRunnable);
            pendingPauseRunnable = null;
        }

        boolean wasEmpty = startedActivityIds.isEmpty();
        startedActivityIds.add(System.identityHashCode(activity));

        if (wasEmpty && MusicState.isMusicEnabled() && !(activity instanceof LoginActivity)) {
            Intent intent = new Intent(activity, MusicService.class);
            intent.setAction(MusicService.ACTION_RESUME_BG);
            activity.startService(intent);
        }
    }

    @Override
    public void onActivityResumed(@NonNull Activity activity) {
        if (MusicState.isMusicEnabled() && !(activity instanceof LoginActivity)) {
            Intent intent = new Intent(activity, MusicService.class);
            intent.setAction(MusicService.ACTION_PLAY);
            activity.startService(intent);
        }
    }

    @Override
    public void onActivityPaused(@NonNull Activity activity) { }

    @Override
    public void onActivityStopped(@NonNull Activity activity) {
        boolean removed = startedActivityIds.remove(System.identityHashCode(activity));

        if (removed && startedActivityIds.isEmpty() && !activity.isChangingConfigurations()) {
            final Context appContext = activity.getApplicationContext();
            pendingPauseRunnable = () -> {
                if (startedActivityIds.isEmpty() && MusicState.isMusicEnabled()) {
                    Intent intent = new Intent(appContext, MusicService.class);
                    intent.setAction(MusicService.ACTION_PAUSE_BG);
                    appContext.startService(intent);
                }
            };
            bgHandler.postDelayed(pendingPauseRunnable, 350L);
        }
    }

    @Override
    public void onActivitySaveInstanceState(@NonNull Activity activity, @NonNull Bundle outState) { }

    @Override
    public void onActivityDestroyed(@NonNull Activity activity) { }
}