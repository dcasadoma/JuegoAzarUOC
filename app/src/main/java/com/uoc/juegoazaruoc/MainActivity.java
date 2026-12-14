package com.uoc.juegoazaruoc;

import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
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

import com.google.android.gms.auth.api.signin.GoogleSignIn;
import com.google.android.gms.auth.api.signin.GoogleSignInOptions;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.util.ArrayList;
import java.util.List;

import io.reactivex.rxjava3.android.schedulers.AndroidSchedulers;
import io.reactivex.rxjava3.core.Completable;
import io.reactivex.rxjava3.core.Single;
import io.reactivex.rxjava3.disposables.CompositeDisposable;
import io.reactivex.rxjava3.schedulers.Schedulers;

public class MainActivity extends AppCompatActivity {

    private static boolean lifecycleRegistered = false;

    private TextView tvWelcomeCoins, tvPlayerInfo, tvCommonPotMain;
    private ListView lvBestScores;
    private Button btnToggleMusic, btnTabTopTen, btnTabLocalHistory;

    private DatabaseHelper dbHelper;
    private MultiplayerRepository multiplayerRepo;
    private DatabaseReference potLiveRef;
    private ValueEventListener potLiveListener;
    private final CompositeDisposable disposables = new CompositeDisposable();

    // true = Top 10 Global | false = Local SQLite
    private boolean showingTopTen = true;

    private static class MainDashboardData {
        final int coins;
        final int commonPot;
        final List<PlayerScore> topTen;
        final List<Partida> localPartidas;

        MainDashboardData(int coins, int commonPot, List<PlayerScore> topTen, List<Partida> localPartidas) {
            this.coins = coins;
            this.commonPot = commonPot;
            this.topTen = topTen;
            this.localPartidas = localPartidas;
        }
    }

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
                    enviarComandoMusica(MusicService.ACTION_SET_URI, uri.toString());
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

        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
        if (currentUser == null) {
            startActivity(new Intent(this, LoginActivity.class));
            finish();
            return;
        }

        setContentView(R.layout.activity_main);

        if (!lifecycleRegistered) {
            getApplication().registerActivityLifecycleCallbacks(new AppLifecycleObserver());
            lifecycleRegistered = true;
        }

        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle(getString(R.string.title_home));
        }

        tvWelcomeCoins = findViewById(R.id.tvWelcomeCoins);
        tvPlayerInfo = findViewById(R.id.tvPlayerInfo);
        tvCommonPotMain = findViewById(R.id.tvCommonPotMain);
        lvBestScores = findViewById(R.id.lvBestScores);
        btnToggleMusic = findViewById(R.id.btnToggleMusic);
        btnTabTopTen = findViewById(R.id.btnTabTopTen);
        btnTabLocalHistory = findViewById(R.id.btnTabLocalHistory);
        Button btnPickMusic = findViewById(R.id.btnPickMusic);
        Button btnStartGame = findViewById(R.id.btnStartGame);

        dbHelper = new DatabaseHelper(this);
        multiplayerRepo = new MultiplayerRepository();
        potLiveRef = FirebaseDatabase.getInstance(RetrofitClient.BASE_URL).getReference("common_pot");

        tvPlayerInfo.setText(getString(R.string.player_logged_as, multiplayerRepo.getCurrentPlayerName()));

        btnToggleMusic.setOnClickListener(v -> {
            boolean nextState = !MusicState.isMusicEnabled();
            MusicState.setMusicEnabled(nextState);
            updateMusicButtonText();
            enviarComandoMusica(nextState ? MusicService.ACTION_PLAY : MusicService.ACTION_STOP, null);
        });

        btnPickMusic.setOnClickListener(v -> pickAudioLauncher.launch(new String[]{"audio/*"}));

        btnStartGame.setOnClickListener(v ->
                startActivity(new Intent(MainActivity.this, GameActivity.class))
        );

        btnTabTopTen.setOnClickListener(v -> {
            showingTopTen = true;
            actualizarEstiloTabs();
            cargarDatosBienvenidaRx();
        });

        btnTabLocalHistory.setOnClickListener(v -> {
            showingTopTen = false;
            actualizarEstiloTabs();
            cargarDatosBienvenidaRx();
        });

        actualizarEstiloTabs();
    }

    private void enviarComandoMusica(String action, String uriString) {
        Intent intent = new Intent(this, MusicService.class);
        intent.setAction(action);
        if (uriString != null) {
            intent.putExtra(MusicService.EXTRA_URI, uriString);
        }
        startService(intent);
    }

    private void actualizarEstiloTabs() {
        if (showingTopTen) {
            btnTabTopTen.setBackgroundColor(Color.parseColor("#6200EE"));
            btnTabTopTen.setTextColor(Color.WHITE);
            btnTabLocalHistory.setBackgroundColor(Color.parseColor("#E0E0E0"));
            btnTabLocalHistory.setTextColor(Color.parseColor("#212121"));
        } else {
            btnTabLocalHistory.setBackgroundColor(Color.parseColor("#6200EE"));
            btnTabLocalHistory.setTextColor(Color.WHITE);
            btnTabTopTen.setBackgroundColor(Color.parseColor("#E0E0E0"));
            btnTabTopTen.setTextColor(Color.parseColor("#212121"));
        }
    }

    private void updateMusicButtonText() {
        btnToggleMusic.setText(MusicState.isMusicEnabled()
                ? getString(R.string.btn_music_on)
                : getString(R.string.btn_music_off));
    }

    @Override
    protected void onStart() {
        super.onStart();
        iniciarEscuchaBoteEnVivo();
    }

    @Override
    protected void onStop() {
        super.onStop();
        detenerEscuchaBoteEnVivo();
    }

    private void iniciarEscuchaBoteEnVivo() {
        if (potLiveRef == null) return;
        potLiveListener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                CommonPot pot = snapshot.getValue(CommonPot.class);
                int amount = (pot != null) ? Math.max(0, pot.getAmount()) : 0;
                tvCommonPotMain.setText(getString(R.string.common_pot_label, amount));
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
            }
        };
        potLiveRef.addValueEventListener(potLiveListener);
    }

    private void detenerEscuchaBoteEnVivo() {
        if (potLiveRef != null && potLiveListener != null) {
            potLiveRef.removeEventListener(potLiveListener);
            potLiveListener = null;
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        updateMusicButtonText();
        if (MusicState.isMusicEnabled()) {
            enviarComandoMusica(MusicService.ACTION_PLAY, null);
        }
        cargarDatosBienvenidaRx();
    }

    private String traducirResultadoPartida(String rawResult) {
        if (rawResult == null) return getString(R.string.no_reward_label);
        if (rawResult.startsWith("+")) {
            try {
                int val = Integer.parseInt(rawResult.replace("+", "").trim());
                return getString(R.string.reward_label, val);
            } catch (NumberFormatException ignored) {
            }
        }
        if (rawResult.contains("+100")) return getString(R.string.reward_label, 100);
        if (rawResult.contains("+50")) return getString(R.string.reward_label, 50);
        if (rawResult.contains("+20")) return getString(R.string.reward_label, 20);
        return getString(R.string.no_reward_label);
    }

    private void cargarDatosBienvenidaRx() {
        disposables.add(
                Single.fromCallable(() -> {
                            int coins = dbHelper.getPlayerCoins();
                            int commonPot = multiplayerRepo.fetchCommonPotAsync();
                            List<PlayerScore> topTen = multiplayerRepo.fetchTopTenScoresAsync();
                            List<Partida> localPartidas = dbHelper.getBestPartidas();
                            return new MainDashboardData(coins, commonPot, topTen, localPartidas);
                        })
                        .subscribeOn(Schedulers.io())
                        .observeOn(AndroidSchedulers.mainThread())
                        .subscribe(data -> {
                            tvWelcomeCoins.setText(getString(R.string.coins_available, data.coins));
                            tvCommonPotMain.setText(getString(R.string.common_pot_label, data.commonPot));

                            List<String> itemsTexto = new ArrayList<>();
                            if (showingTopTen) {
                                if (data.topTen.isEmpty()) {
                                    itemsTexto.add(getString(R.string.top_ten_empty));
                                } else {
                                    int pos = 1;
                                    for (PlayerScore ps : data.topTen) {
                                        String playerName = (ps.getPlayerName() != null && !ps.getPlayerName().trim().isEmpty())
                                                ? ps.getPlayerName().trim()
                                                : "Jugador";
                                        String loc = (ps.getLocation() != null && !ps.getLocation().trim().isEmpty())
                                                ? ps.getLocation().trim()
                                                : getString(R.string.location_unavailable);
                                        itemsTexto.add(getString(
                                                R.string.top_ten_item,
                                                pos++,
                                                playerName,
                                                ps.getScore(),
                                                ps.getReward(),
                                                loc
                                        ));
                                    }
                                }
                            } else {
                                if (data.localPartidas.isEmpty()) {
                                    itemsTexto.add(getString(R.string.history_empty));
                                } else {
                                    for (Partida p : data.localPartidas) {
                                        String resultadoLocalizado = traducirResultadoPartida(p.getResultado());
                                        String loc = (p.getUbicacion() != null && !p.getUbicacion().trim().isEmpty())
                                                ? p.getUbicacion().trim()
                                                : getString(R.string.location_unavailable);
                                        itemsTexto.add(getString(
                                                R.string.history_item,
                                                p.getFecha(),
                                                p.getPuntuacion(),
                                                resultadoLocalizado,
                                                loc
                                        ));
                                    }
                                }
                            }

                            ArrayAdapter<String> adapter = new ArrayAdapter<>(
                                    MainActivity.this,
                                    android.R.layout.simple_list_item_1,
                                    itemsTexto
                            );
                            lvBestScores.setAdapter(adapter);
                        }, throwable -> Toast.makeText(this, getString(R.string.firebase_error), Toast.LENGTH_SHORT).show())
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
        } else if (id == R.id.menu_logout) {
            cerrarSesionGoogle();
            return true;
        } else if (id == R.id.menu_exit) {
            MusicState.setMusicEnabled(false);
            stopService(new Intent(this, MusicService.class));
            finishAffinity();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private void cerrarSesionGoogle() {
        MusicState.setMusicEnabled(false);
        stopService(new Intent(this, MusicService.class));
        FirebaseAuth.getInstance().signOut();
        GoogleSignInOptions gso = new GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                .requestIdToken(getString(R.string.default_web_client_id))
                .requestEmail()
                .build();
        GoogleSignIn.getClient(this, gso).signOut().addOnCompleteListener(task -> {
            Toast.makeText(this, getString(R.string.logout_success), Toast.LENGTH_SHORT).show();
            Intent intent = new Intent(MainActivity.this, LoginActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            finish();
        });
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
        detenerEscuchaBoteEnVivo();
        disposables.clear();
    }
}