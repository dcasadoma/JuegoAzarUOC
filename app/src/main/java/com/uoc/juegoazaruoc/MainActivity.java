package com.uoc.juegoazaruoc;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.util.Pair;
import android.view.Menu;
import android.view.MenuItem;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import java.util.ArrayList;
import java.util.List;

import io.reactivex.rxjava3.android.schedulers.AndroidSchedulers;
import io.reactivex.rxjava3.core.Completable;
import io.reactivex.rxjava3.core.Single;
import io.reactivex.rxjava3.disposables.CompositeDisposable;
import io.reactivex.rxjava3.schedulers.Schedulers;

public class MainActivity extends AppCompatActivity {

    private static boolean lifecycleRegistered = false;

    private TextView tvWelcomeCoins;
    private ListView lvBestScores;
    private Button btnToggleMusic;
    private DatabaseHelper dbHelper;
    private final CompositeDisposable disposables = new CompositeDisposable();

    private final ActivityResultLauncher<String[]> pickAudioLauncher = registerForActivityResult(
            new ActivityResultContracts.OpenDocument(),
            uri -> {
                if (uri != null) {
                    try {
                        getContentResolver().takePersistableUriPermission(
                                uri, Intent.FLAG_GRANT_READ_URI_PERMISSION
                        );
                    } catch (SecurityException ignored) {
                    }
                    MusicState.setMusicEnabled(true);
                    Intent intent = new Intent(this, MusicService.class);
                    intent.setAction(MusicService.ACTION_SET_URI);
                    intent.putExtra(MusicService.EXTRA_URI, uri.toString());
                    startService(intent);
                    updateMusicButtonText();
                }
            }
    );

    @Override
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(LocaleHelper.wrapContext(newBase));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        if (!lifecycleRegistered) {
            getApplication().registerActivityLifecycleCallbacks(new AppLifecycleObserver());
            lifecycleRegistered = true;
        }

        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle(getString(R.string.title_home));
        }

        tvWelcomeCoins = findViewById(R.id.tvWelcomeCoins);
        lvBestScores = findViewById(R.id.lvBestScores);
        btnToggleMusic = findViewById(R.id.btnToggleMusic);
        Button btnPickMusic = findViewById(R.id.btnPickMusic);
        Button btnStartGame = findViewById(R.id.btnStartGame);

        dbHelper = new DatabaseHelper(this);

        btnToggleMusic.setOnClickListener(v -> {
            boolean nextState = !MusicState.isMusicEnabled();
            MusicState.setMusicEnabled(nextState);
            updateMusicButtonText();
            Intent intent = new Intent(this, MusicService.class);
            intent.setAction(nextState ? MusicService.ACTION_PLAY : MusicService.ACTION_STOP);
            startService(intent);
        });

        btnPickMusic.setOnClickListener(v -> pickAudioLauncher.launch(new String[]{"audio/*"}));

        btnStartGame.setOnClickListener(v ->
                startActivity(new Intent(MainActivity.this, GameActivity.class))
        );
    }

    private void updateMusicButtonText() {
        btnToggleMusic.setText(MusicState.isMusicEnabled()
                ? getString(R.string.btn_music_on)
                : getString(R.string.btn_music_off));
    }

    @Override
    protected void onResume() {
        super.onResume();
        updateMusicButtonText();
        if (MusicState.isMusicEnabled()) {
            Intent intent = new Intent(this, MusicService.class);
            intent.setAction(MusicService.ACTION_PLAY);
            startService(intent);
        }
        cargarDatosBienvenidaRx();
    }

    private String traducirResultadoPartida(String rawResult) {
        if (rawResult == null) return getString(R.string.no_reward_label);
        if (rawResult.contains("+100")) return getString(R.string.reward_label, 100);
        if (rawResult.contains("+50")) return getString(R.string.reward_label, 50);
        if (rawResult.contains("+20")) return getString(R.string.reward_label, 20);
        if (rawResult.startsWith("+")) {
            try {
                int val = Integer.parseInt(rawResult.replace("+", "").trim());
                return getString(R.string.reward_label, val);
            } catch (NumberFormatException ignored) {
            }
        }
        return getString(R.string.no_reward_label);
    }

    private void cargarDatosBienvenidaRx() {
        disposables.add(
                Single.fromCallable(() -> {
                            int coins = dbHelper.getPlayerCoins();
                            List<Partida> mejoresPartidas = dbHelper.getBestPartidas();
                            return new Pair<>(coins, mejoresPartidas);
                        })
                        .subscribeOn(Schedulers.io())
                        .observeOn(AndroidSchedulers.mainThread())
                        .subscribe(pair -> {
                            tvWelcomeCoins.setText(getString(R.string.coins_available, pair.first));

                            List<String> itemsTexto = new ArrayList<>();
                            if (pair.second.isEmpty()) {
                                itemsTexto.add(getString(R.string.history_empty));
                            } else {
                                for (Partida p : pair.second) {
                                    String resultadoLocalizado = traducirResultadoPartida(p.getResultado());
                                    itemsTexto.add(getString(
                                            R.string.history_item,
                                            p.getFecha(),
                                            p.getPuntuacion(),
                                            resultadoLocalizado,
                                            p.getUbicacion()
                                    ));
                                }
                            }

                            ArrayAdapter<String> adapter = new ArrayAdapter<>(
                                    MainActivity.this,
                                    android.R.layout.simple_list_item_1,
                                    itemsTexto
                            );
                            lvBestScores.setAdapter(adapter);
                        }, throwable -> Toast.makeText(this, getString(R.string.db_error), Toast.LENGTH_SHORT).show())
        );
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.main_menu, menu);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        int id = item.getItemId();
        if (id == R.id.menu_game) {
            startActivity(new Intent(this, GameActivity.class));
            return true;
        } else if (id == R.id.menu_help) {
            startActivity(new Intent(this, HelpActivity.class));
            return true;
        } else if (id == R.id.menu_language) {
            mostrarSelectorIdioma();
            return true;
        } else if (id == R.id.menu_reset_coins) {
            reiniciarMonedasRx();
            return true;
        } else if (id == R.id.menu_exit) {
            MusicState.setMusicEnabled(false);
            stopService(new Intent(this, MusicService.class));
            finishAffinity();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private void mostrarSelectorIdioma() {
        String[] opciones = {
                getString(R.string.lang_system),
                getString(R.string.lang_es),
                getString(R.string.lang_en)
        };
        String[] codigos = {
                LocaleHelper.LANG_SYSTEM,
                LocaleHelper.LANG_ES,
                LocaleHelper.LANG_EN
        };

        new AlertDialog.Builder(this)
                .setTitle(getString(R.string.menu_language))
                .setItems(opciones, (dialog, which) -> {
                    LocaleHelper.setLanguage(this, codigos[which]);
                    Toast.makeText(this, getString(R.string.lang_changed), Toast.LENGTH_SHORT).show();
                    recreate();
                })
                .show();
    }

    private void reiniciarMonedasRx() {
        disposables.add(
                Completable.fromAction(() -> dbHelper.updatePlayerCoins(100))
                        .subscribeOn(Schedulers.io())
                        .observeOn(AndroidSchedulers.mainThread())
                        .subscribe(() -> {
                            cargarDatosBienvenidaRx();
                            Toast.makeText(this, getString(R.string.coins_recharged), Toast.LENGTH_SHORT).show();
                        })
        );
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        disposables.clear();
    }
}