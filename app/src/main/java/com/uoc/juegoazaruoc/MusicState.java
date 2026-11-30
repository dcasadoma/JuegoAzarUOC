package com.uoc.juegoazaruoc;

public class MusicState {
    private static boolean musicEnabled = true;

    public static boolean isMusicEnabled() {
        return musicEnabled;
    }

    public static void setMusicEnabled(boolean enabled) {
        musicEnabled = enabled;
    }
}