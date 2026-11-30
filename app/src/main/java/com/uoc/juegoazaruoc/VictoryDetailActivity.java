package com.uoc.juegoazaruoc;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

public class VictoryDetailActivity extends AppCompatActivity {

    public static final String EXTRA_REWARD = "extra_reward";
    public static final String EXTRA_TIME = "extra_time";
    public static final String EXTRA_COINS = "extra_coins";

    private Button btnDetailToggleMusic;

    @Override
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(LocaleHelper.wrapContext(newBase));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_victory_detail);

        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle(getString(R.string.notif_detail_title));
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }

        btnDetailToggleMusic = findViewById(R.id.btnDetailToggleMusic);
        actualizarBotonMusica();
        btnDetailToggleMusic.setOnClickListener(v -> {
            boolean nextState = !MusicState.isMusicEnabled();
            MusicState.setMusicEnabled(nextState);
            actualizarBotonMusica();
            Intent intent = new Intent(this, MusicService.class);
            intent.setAction(nextState ? MusicService.ACTION_PLAY : MusicService.ACTION_STOP);
            startService(intent);
        });

        int reward = getIntent().getIntExtra(EXTRA_REWARD, 0);
        String elapsed = getIntent().getStringExtra(EXTRA_TIME);
        if (elapsed == null) elapsed = "0.0s";
        int coins = getIntent().getIntExtra(EXTRA_COINS, 0);

        TextView tvInfo = findViewById(R.id.tvVictoryInfo);
        tvInfo.setText(getString(R.string.notif_detail_body, reward, elapsed, coins));

        Button btnClose = findViewById(R.id.btnCloseDetail);
        btnClose.setOnClickListener(v -> finish());
    }

    @Override
    protected void onResume() {
        super.onResume();
        actualizarBotonMusica();
    }

    private void actualizarBotonMusica() {
        btnDetailToggleMusic.setText(MusicState.isMusicEnabled()
                ? getString(R.string.btn_music_on)
                : getString(R.string.btn_music_off));
    }
}