package com.uoc.juegoazaruoc;

import android.Manifest;
import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ObjectAnimator;
import android.annotation.SuppressLint;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.location.Address;
import android.location.Geocoder;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.Ringtone;
import android.media.RingtoneManager;
import android.media.ToneGenerator;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.os.VibratorManager;
import android.provider.CalendarContract;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.google.android.gms.auth.api.signin.GoogleSignIn;
import com.google.android.gms.auth.api.signin.GoogleSignInOptions;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.io.IOException;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

import io.reactivex.rxjava3.android.schedulers.AndroidSchedulers;
import io.reactivex.rxjava3.core.Completable;
import io.reactivex.rxjava3.core.Single;
import io.reactivex.rxjava3.disposables.CompositeDisposable;
import io.reactivex.rxjava3.schedulers.Schedulers;

public class GameActivity extends AppCompatActivity {

    private static final int LOSS_POT_INCREMENT = 10;

    private TextView tvGameCoins, tvGameCommonPot, tvResultMessage;
    private ImageView ivReel1, ivReel2, ivReel3;
    private Button btnSpin, btnSaveScreenshot, btnSaveCalendar, btnGameToggleMusic;

    private SlotMachineGame gameLogic;
    private DatabaseHelper dbHelper;
    private MultiplayerRepository multiplayerRepo;
    private DatabaseReference potLiveRef;
    private ValueEventListener potLiveListener;
    private ToneGenerator toneGenerator;
    private Ringtone victoryRingtone;
    private final Handler reelSoundHandler = new Handler(Looper.getMainLooper());
    private final CompositeDisposable disposables = new CompositeDisposable();

    private long spinStartTimeMs = 0;
    private int lastWinReward = 0;
    private String lastElapsedTime = "0.0s";
    private Bitmap pendingVictoryBitmap;
    private Location latestLocation = null;

    private static class SpinSyncResult {
        final boolean isWin;
        final int potWon;
        final int totalWin;
        final int finalBalance;
        final int currentPotAfterSpin;

        SpinSyncResult(boolean isWin, int potWon, int totalWin, int finalBalance, int currentPotAfterSpin) {
            this.isWin = isWin;
            this.potWon = potWon;
            this.totalWin = totalWin;
            this.finalBalance = finalBalance;
            this.currentPotAfterSpin = currentPotAfterSpin;
        }
    }

    private final int[] symbolDrawables = {
            R.drawable.symbol_cherry,
            R.drawable.symbol_bell,
            R.drawable.symbol_diamond,
            R.drawable.symbol_seven
    };

    private final ActivityResultLauncher<String> createScreenshotLauncher = registerForActivityResult(
            new ActivityResultContracts.CreateDocument("image/png"),
            uri -> {
                if (uri != null && pendingVictoryBitmap != null) {
                    guardarBitmapEnUriRx(uri, pendingVictoryBitmap);
                }
            }
    );

    private final ActivityResultLauncher<String[]> requestPermissionsLauncher = registerForActivityResult(
            new ActivityResultContracts.RequestMultiplePermissions(),
            result -> {
                Boolean locGranted = result.get(Manifest.permission.ACCESS_FINE_LOCATION);
                Boolean coarseGranted = result.get(Manifest.permission.ACCESS_COARSE_LOCATION);
                if (Boolean.TRUE.equals(locGranted) || Boolean.TRUE.equals(coarseGranted)) {
                    solicitarUbicacionActual();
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
        setContentView(R.layout.activity_game);

        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle(getString(R.string.title_game));
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }

        tvGameCoins = findViewById(R.id.tvGameCoins);
        tvGameCommonPot = findViewById(R.id.tvGameCommonPot);
        tvResultMessage = findViewById(R.id.tvResultMessage);
        ivReel1 = findViewById(R.id.ivReel1);
        ivReel2 = findViewById(R.id.ivReel2);
        ivReel3 = findViewById(R.id.ivReel3);
        btnSpin = findViewById(R.id.btnSpin);
        btnSaveScreenshot = findViewById(R.id.btnSaveScreenshot);
        btnSaveCalendar = findViewById(R.id.btnSaveCalendar);
        btnGameToggleMusic = findViewById(R.id.btnGameToggleMusic);

        dbHelper = new DatabaseHelper(this);
        multiplayerRepo = new MultiplayerRepository();
        potLiveRef = FirebaseDatabase.getInstance(RetrofitClient.BASE_URL).getReference("common_pot");

        try {
            toneGenerator = new ToneGenerator(AudioManager.STREAM_MUSIC, 65);
        } catch (RuntimeException ignored) {
            toneGenerator = null;
        }

        prepararTonoVictoria();

        btnGameToggleMusic.setOnClickListener(v -> {
            boolean nextState = !MusicState.isMusicEnabled();
            MusicState.setMusicEnabled(nextState);
            actualizarBotonMusica();
            Intent intent = new Intent(this, MusicService.class);
            intent.setAction(nextState ? MusicService.ACTION_PLAY : MusicService.ACTION_STOP);
            startService(intent);
        });

        solicitarPermisosIniciales();
        solicitarUbicacionActual();
        cargarDatosInicialesJuegoRx();

        btnSpin.setOnClickListener(v -> ejecutarTirada());

        btnSaveScreenshot.setOnClickListener(v -> {
            pendingVictoryBitmap = capturarPantallaActual();
            String fileName = "victoria_" + System.currentTimeMillis() + ".png";
            createScreenshotLauncher.launch(fileName);
        });

        btnSaveCalendar.setOnClickListener(v ->
                guardarVictoriaEnCalendarioRx(lastWinReward, gameLogic != null ? gameLogic.getCurrentCoins() : 0)
        );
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
                actualizarBoteComunUI(amount);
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

    private void prepararTonoVictoria() {
        try {
            Uri uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION);
            if (uri == null) {
                uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);
            }
            if (uri != null) {
                victoryRingtone = RingtoneManager.getRingtone(getApplicationContext(), uri);
                if (victoryRingtone != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    victoryRingtone.setAudioAttributes(new AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build());
                }
            }
        } catch (RuntimeException ignored) {
            victoryRingtone = null;
        }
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
        actualizarBoteDesdeRestRx();
    }

    private void actualizarBoteDesdeRestRx() {
        disposables.add(
                Single.fromCallable(() -> multiplayerRepo.fetchCommonPotAsync())
                        .subscribeOn(Schedulers.io())
                        .observeOn(AndroidSchedulers.mainThread())
                        .subscribe(
                                this::actualizarBoteComunUI,
                                ignored -> { }
                        )
        );
    }

    private void actualizarBoteComunUI(int amount) {
        tvGameCommonPot.setText(getString(R.string.common_pot_label, Math.max(0, amount)));
    }

    private void actualizarBotonMusica() {
        btnGameToggleMusic.setText(MusicState.isMusicEnabled()
                ? getString(R.string.btn_music_on)
                : getString(R.string.btn_music_off));
    }

    private void solicitarPermisosIniciales() {
        List<String> needed = new ArrayList<>();
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            needed.add(Manifest.permission.ACCESS_FINE_LOCATION);
        }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_CALENDAR) != PackageManager.PERMISSION_GRANTED) {
            needed.add(Manifest.permission.WRITE_CALENDAR);
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                needed.add(Manifest.permission.POST_NOTIFICATIONS);
            }
        }
        if (!needed.isEmpty()) {
            requestPermissionsLauncher.launch(needed.toArray(new String[0]));
        }
    }

    @SuppressLint("MissingPermission")
    private void solicitarUbicacionActual() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED &&
                ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            return;
        }

        LocationManager lm = (LocationManager) getSystemService(Context.LOCATION_SERVICE);
        if (lm == null) return;

        Location bestLast = null;
        for (String provider : lm.getProviders(true)) {
            Location l = lm.getLastKnownLocation(provider);
            if (l != null && (bestLast == null || l.getAccuracy() < bestLast.getAccuracy())) {
                bestLast = l;
            }
        }
        if (bestLast != null) {
            latestLocation = bestLast;
        }

        LocationListener singleShotListener = new LocationListener() {
            @Override
            public void onLocationChanged(@NonNull Location location) {
                latestLocation = location;
                lm.removeUpdates(this);
            }

            @Override
            public void onProviderEnabled(@NonNull String provider) { }

            @Override
            public void onProviderDisabled(@NonNull String provider) { }
        };

        try {
            if (lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 0L, 0f, singleShotListener, Looper.getMainLooper());
            } else if (lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                lm.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 0L, 0f, singleShotListener, Looper.getMainLooper());
            }
        } catch (RuntimeException ignored) {
        }
    }

    private String resolverUbicacionLegible(Location loc) {
        if (loc == null) {
            loc = obtenerMejorUltimaUbicacion();
        }
        if (loc == null) {
            return getString(R.string.location_unavailable);
        }

        String coords = String.format(Locale.US, "%.4f, %.4f", loc.getLatitude(), loc.getLongitude());
        try {
            Geocoder geocoder = new Geocoder(this, Locale.getDefault());
            List<Address> addresses = geocoder.getFromLocation(loc.getLatitude(), loc.getLongitude(), 1);
            if (addresses != null && !addresses.isEmpty()) {
                Address addr = addresses.get(0);
                String poblacion = addr.getLocality();
                if (poblacion == null || poblacion.trim().isEmpty()) {
                    poblacion = addr.getSubAdminArea();
                }
                String provinciaOciudad = addr.getAdminArea();
                if (provinciaOciudad == null || provinciaOciudad.trim().isEmpty()) {
                    provinciaOciudad = addr.getCountryName();
                }

                if (poblacion != null && !poblacion.trim().isEmpty() &&
                        provinciaOciudad != null && !provinciaOciudad.trim().isEmpty() &&
                        !poblacion.equalsIgnoreCase(provinciaOciudad)) {
                    return poblacion.trim() + ", " + provinciaOciudad.trim();
                } else if (poblacion != null && !poblacion.trim().isEmpty()) {
                    return poblacion.trim();
                } else if (provinciaOciudad != null && !provinciaOciudad.trim().isEmpty()) {
                    return provinciaOciudad.trim();
                }
            }
        } catch (IOException | IllegalArgumentException ignored) {
        }
        return coords;
    }

    @SuppressLint("MissingPermission")
    private Location obtenerMejorUltimaUbicacion() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED &&
                ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            return null;
        }
        LocationManager lm = (LocationManager) getSystemService(Context.LOCATION_SERVICE);
        if (lm == null) return null;

        Location bestLocation = null;
        for (String provider : lm.getProviders(true)) {
            Location l = lm.getLastKnownLocation(provider);
            if (l != null && (bestLocation == null || l.getAccuracy() < bestLocation.getAccuracy())) {
                bestLocation = l;
            }
        }
        return bestLocation;
    }

    private void cargarDatosInicialesJuegoRx() {
        disposables.add(
                Single.fromCallable(() -> {
                            int coins = dbHelper.getPlayerCoins();
                            int pot = multiplayerRepo.fetchCommonPotAsync();
                            return new int[]{coins, pot};
                        })
                        .subscribeOn(Schedulers.io())
                        .observeOn(AndroidSchedulers.mainThread())
                        .subscribe(
                                values -> {
                                    gameLogic = new SlotMachineGame(values[0]);
                                    actualizarMarcadorUI();
                                    actualizarBoteComunUI(values[1]);
                                },
                                throwable -> Toast.makeText(this, getString(R.string.db_error), Toast.LENGTH_SHORT).show()
                        )
        );
    }

    private void ejecutarTirada() {
        if (gameLogic == null) return;

        if (!gameLogic.canPlay()) {
            Toast.makeText(this, getString(R.string.game_no_coins), Toast.LENGTH_LONG).show();
            tvResultMessage.setText(getString(R.string.game_no_coins));
            return;
        }

        btnSpin.setEnabled(false);
        btnSaveScreenshot.setEnabled(false);
        btnSaveCalendar.setEnabled(false);
        tvResultMessage.setText(getString(R.string.game_spinning));
        spinStartTimeMs = System.currentTimeMillis();

        int[] resultadoRodillos = gameLogic.spinReels();
        int premioBase = gameLogic.calculateReward(resultadoRodillos);
        int saldoTrasTirada = gameLogic.getCurrentCoins();

        animarRodillos(resultadoRodillos, premioBase, saldoTrasTirada);
    }

    private void iniciarSonidoRodillosRalentizado(long totalDurationMs) {
        reelSoundHandler.removeCallbacksAndMessages(null);
        long elapsed = 0L;
        int step = 0;

        while (elapsed < totalDurationMs) {
            long interval = 55L + (step * 18L);
            if (interval > 190L) interval = 190L;

            final int toneType = (step % 2 == 0) ? ToneGenerator.TONE_PROP_BEEP : ToneGenerator.TONE_PROP_BEEP2;
            reelSoundHandler.postDelayed(() -> {
                if (toneGenerator != null) {
                    try {
                        toneGenerator.startTone(toneType, 40);
                    } catch (RuntimeException ignored) {
                    }
                }
            }, elapsed);

            elapsed += interval;
            step++;
        }
    }

    private void dispararAlertaVictoriaDispositivo() {
        long[] pattern = new long[]{0L, 250L, 120L, 250L};
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                VibratorManager vm = (VibratorManager) getSystemService(Context.VIBRATOR_MANAGER_SERVICE);
                if (vm != null) {
                    Vibrator v = vm.getDefaultVibrator();
                    if (v.hasVibrator()) {
                        v.vibrate(VibrationEffect.createWaveform(pattern, -1));
                    }
                }
            } else {
                Vibrator v = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
                if (v != null && v.hasVibrator()) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        v.vibrate(VibrationEffect.createWaveform(pattern, -1));
                    } else {
                        v.vibrate(pattern, -1);
                    }
                }
            }
        } catch (RuntimeException ignored) {
        }

        try {
            AudioManager am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
            if (am != null && am.getRingerMode() != AudioManager.RINGER_MODE_SILENT) {
                if (victoryRingtone == null) {
                    prepararTonoVictoria();
                }
                if (victoryRingtone != null) {
                    if (victoryRingtone.isPlaying()) {
                        victoryRingtone.stop();
                    }
                    victoryRingtone.play();
                }
            }
        } catch (RuntimeException ignored) {
        }
    }

    private void animarRodillos(int[] resultado, int premioBase, int saldoTrasTirada) {
        ObjectAnimator anim1 = ObjectAnimator.ofFloat(ivReel1, "rotationY", 0f, 720f);
        ObjectAnimator anim2 = ObjectAnimator.ofFloat(ivReel2, "rotationY", 0f, 720f);
        ObjectAnimator anim3 = ObjectAnimator.ofFloat(ivReel3, "rotationY", 0f, 720f);

        anim1.setDuration(600);
        anim2.setDuration(750);
        anim3.setDuration(900);

        iniciarSonidoRodillosRalentizado(900L);

        anim3.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                reelSoundHandler.removeCallbacksAndMessages(null);

                ivReel1.setImageResource(symbolDrawables[resultado[0]]);
                ivReel2.setImageResource(symbolDrawables[resultado[1]]);
                ivReel3.setImageResource(symbolDrawables[resultado[2]]);

                long durationMs = Math.max(100L, System.currentTimeMillis() - spinStartTimeMs);
                lastElapsedTime = String.format(Locale.US, "%.2fs", durationMs / 1000.0);

                tvResultMessage.setText(getString(R.string.syncing_result));

                String fechaActual = new SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale.getDefault()).format(new Date());
                Location locSnapshot = latestLocation;

                disposables.add(
                        Single.fromCallable(() -> {
                                    String ubicacionLegible = resolverUbicacionLegible(locSnapshot);
                                    if (premioBase > 0) {
                                        int potWon = multiplayerRepo.claimAndResetCommonPotAsync();
                                        int totalWin = premioBase + potWon;
                                        int finalBalance = saldoTrasTirada + potWon;

                                        dbHelper.updatePlayerCoins(finalBalance);
                                        dbHelper.insertPartida(new Partida(fechaActual, finalBalance, "+" + totalWin, ubicacionLegible));
                                        multiplayerRepo.saveVictoryScoreAsync(finalBalance, totalWin, fechaActual, ubicacionLegible);

                                        return new SpinSyncResult(true, potWon, totalWin, finalBalance, 0);
                                    } else {
                                        int updatedPot = multiplayerRepo.addLossToCommonPotAsync(LOSS_POT_INCREMENT);

                                        dbHelper.updatePlayerCoins(saldoTrasTirada);
                                        dbHelper.insertPartida(new Partida(fechaActual, saldoTrasTirada, "0", ubicacionLegible));

                                        return new SpinSyncResult(false, 0, 0, saldoTrasTirada, updatedPot);
                                    }
                                })
                                .subscribeOn(Schedulers.io())
                                .observeOn(AndroidSchedulers.mainThread())
                                .subscribe(
                                        syncRes -> {
                                            gameLogic.setCurrentCoins(syncRes.finalBalance);
                                            actualizarMarcadorUI();
                                            actualizarBoteComunUI(syncRes.currentPotAfterSpin);

                                            if (syncRes.isWin) {
                                                lastWinReward = syncRes.totalWin;
                                                if (syncRes.potWon > 0) {
                                                    tvResultMessage.setText(getString(
                                                            R.string.game_win_with_pot,
                                                            syncRes.totalWin,
                                                            syncRes.potWon,
                                                            lastElapsedTime
                                                    ));
                                                } else {
                                                    tvResultMessage.setText(getString(
                                                            R.string.game_win,
                                                            syncRes.totalWin,
                                                            lastElapsedTime
                                                    ));
                                                }
                                                btnSaveScreenshot.setEnabled(true);
                                                btnSaveCalendar.setEnabled(true);
                                                dispararAlertaVictoriaDispositivo();
                                                NotificationHelper.showVictoryNotification(
                                                        GameActivity.this,
                                                        syncRes.totalWin,
                                                        lastElapsedTime,
                                                        syncRes.finalBalance
                                                );
                                            } else {
                                                if (toneGenerator != null) {
                                                    toneGenerator.startTone(ToneGenerator.TONE_PROP_NACK, 180);
                                                }
                                                tvResultMessage.setText(getString(
                                                        R.string.game_lose_with_pot,
                                                        syncRes.currentPotAfterSpin
                                                ));
                                            }
                                            btnSpin.setEnabled(true);
                                        },
                                        err -> {
                                            actualizarMarcadorUI();
                                            tvResultMessage.setText(getString(R.string.firebase_error));
                                            btnSpin.setEnabled(true);
                                        }
                                )
                );
            }
        });

        anim1.start();
        anim2.start();
        anim3.start();
    }

    private Bitmap capturarPantallaActual() {
        View rootView = getWindow().getDecorView().getRootView();
        Bitmap bitmap = Bitmap.createBitmap(
                Math.max(1, rootView.getWidth()),
                Math.max(1, rootView.getHeight()),
                Bitmap.Config.ARGB_8888
        );
        Canvas canvas = new Canvas(bitmap);
        rootView.draw(canvas);
        return bitmap;
    }

    private void guardarBitmapEnUriRx(Uri uri, Bitmap bitmap) {
        disposables.add(
                Completable.fromAction(() -> {
                            try (OutputStream os = getContentResolver().openOutputStream(uri)) {
                                if (os == null || !bitmap.compress(Bitmap.CompressFormat.PNG, 90, os)) {
                                    throw new IllegalStateException("Error escribiendo PNG");
                                }
                            }
                        })
                        .subscribeOn(Schedulers.io())
                        .observeOn(AndroidSchedulers.mainThread())
                        .subscribe(
                                () -> Toast.makeText(this, getString(R.string.screenshot_saved), Toast.LENGTH_SHORT).show(),
                                err -> Toast.makeText(this, getString(R.string.screenshot_error), Toast.LENGTH_SHORT).show()
                        )
        );
    }

    private void guardarVictoriaEnCalendarioRx(int reward, int currentBalance) {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_CALENDAR) != PackageManager.PERMISSION_GRANTED) {
            requestPermissionsLauncher.launch(new String[]{Manifest.permission.WRITE_CALENDAR, Manifest.permission.READ_CALENDAR});
            Toast.makeText(this, getString(R.string.calendar_no_permission), Toast.LENGTH_SHORT).show();
            return;
        }

        disposables.add(
                Completable.fromAction(() -> {
                            long startMillis = System.currentTimeMillis();
                            long endMillis = startMillis + (15 * 60 * 1000L);

                            ContentValues values = new ContentValues();
                            values.put(CalendarContract.Events.DTSTART, startMillis);
                            values.put(CalendarContract.Events.DTEND, endMillis);
                            values.put(CalendarContract.Events.TITLE, getString(R.string.calendar_event_title));
                            values.put(CalendarContract.Events.DESCRIPTION, getString(R.string.calendar_event_desc, reward, currentBalance));
                            values.put(CalendarContract.Events.CALENDAR_ID, 1);
                            values.put(CalendarContract.Events.EVENT_TIMEZONE, TimeZone.getDefault().getID());

                            Uri inserted = getContentResolver().insert(CalendarContract.Events.CONTENT_URI, values);
                            if (inserted == null) {
                                throw new IllegalStateException("Calendar insert returned null");
                            }
                        })
                        .subscribeOn(Schedulers.io())
                        .observeOn(AndroidSchedulers.mainThread())
                        .subscribe(
                                () -> Toast.makeText(this, getString(R.string.calendar_saved), Toast.LENGTH_SHORT).show(),
                                err -> Toast.makeText(this, getString(R.string.calendar_error), Toast.LENGTH_SHORT).show()
                        )
        );
    }

    private void actualizarMarcadorUI() {
        tvGameCoins.setText(getString(R.string.game_balance, gameLogic.getCurrentCoins()));
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.main_menu, menu);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        int id = item.getItemId();
        if (id == android.R.id.home || id == R.id.menu_home) {
            finish();
            return true;
        } else if (id == R.id.menu_help) {
            startActivity(new Intent(this, HelpActivity.class));
            return true;
        } else if (id == R.id.menu_language) {
            Toast.makeText(this, getString(R.string.title_home), Toast.LENGTH_SHORT).show();
            finish();
            return true;
        } else if (id == R.id.menu_reset_coins) {
            recargarMonedasRx();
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
            Intent intent = new Intent(GameActivity.this, LoginActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            finish();
        });
    }

    private void recargarMonedasRx() {
        disposables.add(
                Completable.fromAction(() -> dbHelper.updatePlayerCoins(100))
                        .subscribeOn(Schedulers.io())
                        .observeOn(AndroidSchedulers.mainThread())
                        .subscribe(() -> {
                            if (gameLogic != null) {
                                gameLogic.setCurrentCoins(100);
                                actualizarMarcadorUI();
                            }
                            Toast.makeText(this, getString(R.string.coins_recharged), Toast.LENGTH_SHORT).show();
                        })
        );
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        detenerEscuchaBoteEnVivo();
        reelSoundHandler.removeCallbacksAndMessages(null);
        disposables.clear();
        if (victoryRingtone != null) {
            try {
                if (victoryRingtone.isPlaying()) {
                    victoryRingtone.stop();
                }
            } catch (RuntimeException ignored) {
            }
            victoryRingtone = null;
        }
        if (toneGenerator != null) {
            toneGenerator.release();
            toneGenerator = null;
        }
    }
}