package com.uoc.juegoazaruoc;

import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Build;
import android.os.IBinder;

import androidx.annotation.Nullable;

import java.io.IOException;

public class MusicService extends Service {

    public static final String ACTION_PLAY = "com.uoc.juegoazaruoc.action.PLAY";
    public static final String ACTION_STOP = "com.uoc.juegoazaruoc.action.STOP";
    public static final String ACTION_PAUSE_BG = "com.uoc.juegoazaruoc.action.PAUSE_BG";
    public static final String ACTION_RESUME_BG = "com.uoc.juegoazaruoc.action.RESUME_BG";
    public static final String ACTION_SET_URI = "com.uoc.juegoazaruoc.action.SET_URI";
    public static final String EXTRA_URI = "extra_uri";

    private MediaPlayer mediaPlayer;
    private AudioManager audioManager;
    private AudioFocusRequest audioFocusRequest;
    private Uri customTrackUri;
    private boolean userEnabledMusic = true;
    private boolean pausedByFocusLoss = false;
    private boolean pausedByBackground = false;

    private final AudioManager.OnAudioFocusChangeListener focusChangeListener = focusChange -> {
        switch (focusChange) {
            case AudioManager.AUDIOFOCUS_LOSS:
            case AudioManager.AUDIOFOCUS_LOSS_TRANSIENT:
                pausedByFocusLoss = true;
                pausePlayback();
                break;
            case AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK:
                if (mediaPlayer != null && mediaPlayer.isPlaying()) {
                    mediaPlayer.setVolume(0.15f, 0.15f);
                }
                break;
            case AudioManager.AUDIOFOCUS_GAIN:
                if (mediaPlayer != null) {
                    mediaPlayer.setVolume(0.7f, 0.7f);
                    if (MusicState.isMusicEnabled() && userEnabledMusic && !pausedByBackground && pausedByFocusLoss) {
                        pausedByFocusLoss = false;
                        requestFocus();
                        if (!mediaPlayer.isPlaying()) {
                            mediaPlayer.start();
                        }
                    }
                }
                break;
        }
    };

    @Override
    public void onCreate() {
        super.onCreate();
        audioManager = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
        initAudioFocus();
        prepareDefaultPlayer();
    }

    private void initAudioFocus() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && audioManager != null) {
            AudioAttributes attrs = new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build();
            audioFocusRequest = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                    .setAudioAttributes(attrs)
                    .setWillPauseWhenDucked(false)
                    .setOnAudioFocusChangeListener(focusChangeListener)
                    .build();
        }
    }

    private boolean requestFocus() {
        if (audioManager == null) return true;
        int result;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && audioFocusRequest != null) {
            result = audioManager.requestAudioFocus(audioFocusRequest);
        } else {
            result = audioManager.requestAudioFocus(
                    focusChangeListener,
                    AudioManager.STREAM_MUSIC,
                    AudioManager.AUDIOFOCUS_GAIN
            );
        }
        return result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED;
    }

    private void abandonFocus() {
        if (audioManager == null) return;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && audioFocusRequest != null) {
            audioManager.abandonAudioFocusRequest(audioFocusRequest);
        } else {
            audioManager.abandonAudioFocus(focusChangeListener);
        }
    }

    private void prepareDefaultPlayer() {
        releasePlayer();
        if (customTrackUri != null) {
            try {
                mediaPlayer = new MediaPlayer();
                mediaPlayer.setAudioAttributes(new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build());
                mediaPlayer.setDataSource(this, customTrackUri);
                mediaPlayer.setLooping(true);
                mediaPlayer.setVolume(0.7f, 0.7f);
                mediaPlayer.prepare();
            } catch (IOException | SecurityException e) {
                customTrackUri = null;
                prepareOfficialTrack();
            }
        } else {
            prepareOfficialTrack();
        }
    }

    private void prepareOfficialTrack() {
        releasePlayer();
        mediaPlayer = MediaPlayer.create(this, R.raw.bg_music);
        if (mediaPlayer != null) {
            mediaPlayer.setLooping(true);
            mediaPlayer.setVolume(0.7f, 0.7f);
        }
    }

    private void startPlayback() {
        userEnabledMusic = true;
        MusicState.setMusicEnabled(true);
        pausedByFocusLoss = false;
        pausedByBackground = false;
        if (mediaPlayer == null) {
            prepareDefaultPlayer();
        }
        requestFocus();
        if (mediaPlayer != null) {
            mediaPlayer.setLooping(true);
            mediaPlayer.setVolume(0.7f, 0.7f);
            if (!mediaPlayer.isPlaying()) {
                try {
                    mediaPlayer.start();
                } catch (IllegalStateException e) {
                    prepareDefaultPlayer();
                    if (mediaPlayer != null && !mediaPlayer.isPlaying()) {
                        mediaPlayer.start();
                    }
                }
            }
        }
    }

    private void pauseForBackground() {
        if (mediaPlayer != null && mediaPlayer.isPlaying()) {
            pausedByBackground = true;
            mediaPlayer.pause();
            abandonFocus();
        }
    }

    private void resumeFromBackground() {
        if (!MusicState.isMusicEnabled() || !userEnabledMusic) {
            return;
        }
        pausedByBackground = false;
        pausedByFocusLoss = false;
        if (mediaPlayer == null) {
            prepareDefaultPlayer();
        }
        requestFocus();
        if (mediaPlayer != null) {
            mediaPlayer.setLooping(true);
            mediaPlayer.setVolume(0.7f, 0.7f);
            if (!mediaPlayer.isPlaying()) {
                try {
                    mediaPlayer.start();
                } catch (IllegalStateException e) {
                    prepareDefaultPlayer();
                    if (mediaPlayer != null && !mediaPlayer.isPlaying()) {
                        mediaPlayer.start();
                    }
                }
            }
        }
    }

    private void pausePlayback() {
        if (mediaPlayer != null && mediaPlayer.isPlaying()) {
            mediaPlayer.pause();
        }
    }

    private void stopPlayback() {
        userEnabledMusic = false;
        MusicState.setMusicEnabled(false);
        pausedByFocusLoss = false;
        pausedByBackground = false;
        pausePlayback();
        abandonFocus();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && intent.getAction() != null) {
            String action = intent.getAction();
            if (ACTION_PLAY.equals(action)) {
                startPlayback();
            } else if (ACTION_STOP.equals(action)) {
                stopPlayback();
            } else if (ACTION_PAUSE_BG.equals(action)) {
                pauseForBackground();
            } else if (ACTION_RESUME_BG.equals(action)) {
                resumeFromBackground();
            } else if (ACTION_SET_URI.equals(action)) {
                String uriStr = intent.getStringExtra(EXTRA_URI);
                if (uriStr != null) {
                    customTrackUri = Uri.parse(uriStr);
                    prepareDefaultPlayer();
                    if (MusicState.isMusicEnabled()) {
                        startPlayback();
                    }
                }
            }
        }
        return START_NOT_STICKY;
    }

    private void releasePlayer() {
        if (mediaPlayer != null) {
            try {
                if (mediaPlayer.isPlaying()) {
                    mediaPlayer.stop();
                }
            } catch (IllegalStateException ignored) {
            }
            mediaPlayer.release();
            mediaPlayer = null;
        }
    }

    @Override
    public void onDestroy() {
        releasePlayer();
        abandonFocus();
        super.onDestroy();
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}