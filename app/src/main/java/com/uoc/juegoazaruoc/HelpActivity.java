package com.uoc.juegoazaruoc;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;

import androidx.appcompat.app.AppCompatActivity;

import java.util.Locale;

public class HelpActivity extends AppCompatActivity {

    private Button btnHelpToggleMusic;

    @Override
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(LocaleHelper.wrapContext(newBase));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_help);

        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle(getString(R.string.title_help));
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }

        btnHelpToggleMusic = findViewById(R.id.btnHelpToggleMusic);
        actualizarBotonMusica();
        btnHelpToggleMusic.setOnClickListener(v -> {
            boolean nextState = !MusicState.isMusicEnabled();
            MusicState.setMusicEnabled(nextState);
            actualizarBotonMusica();
            Intent intent = new Intent(this, MusicService.class);
            intent.setAction(nextState ? MusicService.ACTION_PLAY : MusicService.ACTION_STOP);
            startService(intent);
        });

        WebView webView = findViewById(R.id.webViewHelp);
        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(false);
        settings.setDomStorageEnabled(true);
        webView.setWebViewClient(new WebViewClient());

        String lang = LocaleHelper.getLanguage(this);
        boolean isEnglish;
        if (LocaleHelper.LANG_EN.equals(lang)) {
            isEnglish = true;
        } else if (LocaleHelper.LANG_ES.equals(lang)) {
            isEnglish = false;
        } else {
            Locale currentLocale = getResources().getConfiguration().getLocales().get(0);
            isEnglish = currentLocale != null && "en".equalsIgnoreCase(currentLocale.getLanguage());
        }

        String htmlFile = isEnglish ? "file:///android_asset/help_en.html" : "file:///android_asset/help.html";
        webView.loadUrl(htmlFile);
    }

    @Override
    protected void onResume() {
        super.onResume();
        actualizarBotonMusica();
        if (MusicState.isMusicEnabled()) {
            Intent intent = new Intent(this, MusicService.class);
            intent.setAction(MusicService.ACTION_PLAY);
            startService(intent);
        }
    }

    private void actualizarBotonMusica() {
        btnHelpToggleMusic.setText(MusicState.isMusicEnabled()
                ? getString(R.string.btn_music_on)
                : getString(R.string.btn_music_off));
    }
}