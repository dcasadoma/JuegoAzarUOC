package com.uoc.juegoazaruoc;

import android.app.Activity;
import android.app.Application;
import android.content.Intent;
import android.os.Bundle;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

public class AppLifecycleObserver implements Application.ActivityLifecycleCallbacks {

    private int startedActivities = 0;

    @Override
    public void onActivityCreated(@NonNull Activity activity, @Nullable Bundle savedInstanceState) { }

    @Override
    public void onActivityStarted(@NonNull Activity activity) {
        if (startedActivities == 0 && MusicState.isMusicEnabled()) {
            Intent intent = new Intent(activity, MusicService.class);
            intent.setAction(MusicService.ACTION_RESUME_BG);
            activity.startService(intent);
        }
        startedActivities++;
    }

    @Override
    public void onActivityResumed(@NonNull Activity activity) { }

    @Override
    public void onActivityPaused(@NonNull Activity activity) { }

    @Override
    public void onActivityStopped(@NonNull Activity activity) {
        startedActivities = Math.max(0, startedActivities - 1);
        if (startedActivities == 0 && !activity.isChangingConfigurations()) {
            Intent intent = new Intent(activity, MusicService.class);
            intent.setAction(MusicService.ACTION_PAUSE_BG);
            activity.startService(intent);
        }
    }

    @Override
    public void onActivitySaveInstanceState(@NonNull Activity activity, @NonNull Bundle outState) { }

    @Override
    public void onActivityDestroyed(@NonNull Activity activity) { }
}