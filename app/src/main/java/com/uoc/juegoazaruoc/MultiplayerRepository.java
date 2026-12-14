package com.uoc.juegoazaruoc;

import androidx.annotation.NonNull;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.MutableData;
import com.google.firebase.database.Transaction;
import com.google.firebase.database.ValueEventListener;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import retrofit2.Response;

public class MultiplayerRepository {

    private static final String DB_URL = "https://luckyuocmultiplayer-default-rtdb.europe-west1.firebasedatabase.app/";

    private final FirebaseAuth auth;
    private final DatabaseReference rootRef;
    private final DatabaseReference potRef;
    private final DatabaseReference scoresRef;
    private final FirebaseRestApi restApi;

    public MultiplayerRepository() {
        this.auth = FirebaseAuth.getInstance();
        FirebaseDatabase database = FirebaseDatabase.getInstance(DB_URL);
        this.rootRef = database.getReference();
        this.potRef = this.rootRef.child("common_pot");
        this.scoresRef = this.rootRef.child("top_scores");
        this.restApi = RetrofitClient.getApi();
    }

    public FirebaseUser getCurrentUser() {
        return auth.getCurrentUser();
    }

    public String getCurrentPlayerName() {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) return "Jugador";
        if (user.getDisplayName() != null && !user.getDisplayName().trim().isEmpty()) {
            return user.getDisplayName().trim();
        }
        if (user.getEmail() != null && !user.getEmail().trim().isEmpty()) {
            return user.getEmail().trim();
        }
        return "Jugador Google";
    }

    public int fetchCommonPotAsync() {
        try {
            Response<CommonPot> response = restApi.getCommonPotRest().execute();
            if (response.isSuccessful() && response.body() != null) {
                return Math.max(0, response.body().getAmount());
            }
        } catch (IOException | RuntimeException ignored) {
        }

        CountDownLatch latch = new CountDownLatch(1);
        AtomicInteger result = new AtomicInteger(0);
        potRef.addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                CommonPot pot = snapshot.getValue(CommonPot.class);
                if (pot != null) {
                    result.set(Math.max(0, pot.getAmount()));
                }
                latch.countDown();
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                latch.countDown();
            }
        });
        try {
            latch.await(5, TimeUnit.SECONDS);
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        }
        return result.get();
    }

    public int addLossToCommonPotAsync(int incrementAmount) {
        final int safeIncrement = Math.max(1, incrementAmount);
        final String playerName = getCurrentPlayerName();
        final CountDownLatch latch = new CountDownLatch(1);
        final AtomicInteger finalPot = new AtomicInteger(0);

        potRef.runTransaction(new Transaction.Handler() {
            @NonNull
            @Override
            public Transaction.Result doTransaction(@NonNull MutableData currentData) {
                CommonPot currentPot = currentData.getValue(CommonPot.class);
                int currentAmount = (currentPot != null) ? Math.max(0, currentPot.getAmount()) : 0;
                int updatedAmount = currentAmount + safeIncrement;
                currentData.setValue(new CommonPot(updatedAmount, playerName, System.currentTimeMillis()));
                return Transaction.success(currentData);
            }

            @Override
            public void onComplete(DatabaseError error, boolean committed, DataSnapshot currentData) {
                if (error == null && committed && currentData != null) {
                    CommonPot pot = currentData.getValue(CommonPot.class);
                    if (pot != null) {
                        finalPot.set(Math.max(0, pot.getAmount()));
                    }
                }
                latch.countDown();
            }
        });

        try {
            latch.await(6, TimeUnit.SECONDS);
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        }
        return finalPot.get();
    }

    public int claimAndResetCommonPotAsync() {
        final String playerName = getCurrentPlayerName();
        final CountDownLatch latch = new CountDownLatch(1);
        final AtomicInteger claimedAmount = new AtomicInteger(0);

        potRef.runTransaction(new Transaction.Handler() {
            @NonNull
            @Override
            public Transaction.Result doTransaction(@NonNull MutableData currentData) {
                CommonPot currentPot = currentData.getValue(CommonPot.class);
                int currentAmount = (currentPot != null) ? Math.max(0, currentPot.getAmount()) : 0;
                claimedAmount.set(currentAmount);
                currentData.setValue(new CommonPot(0, "Ganado por " + playerName, System.currentTimeMillis()));
                return Transaction.success(currentData);
            }

            @Override
            public void onComplete(DatabaseError error, boolean committed, DataSnapshot currentData) {
                if (!committed || error != null) {
                    claimedAmount.set(0);
                }
                latch.countDown();
            }
        });

        try {
            latch.await(6, TimeUnit.SECONDS);
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        }
        return claimedAmount.get();
    }

    public void saveVictoryScoreAsync(int score, int reward, String date, String location) {
        FirebaseUser user = auth.getCurrentUser();
        String uid = (user != null) ? user.getUid() : "anonymous";
        String name = getCurrentPlayerName();
        String email = (user != null && user.getEmail() != null) ? user.getEmail() : "";

        PlayerScore entry = new PlayerScore(
                uid,
                name,
                email,
                score,
                reward,
                date,
                location,
                System.currentTimeMillis()
        );

        final CountDownLatch latch = new CountDownLatch(1);
        scoresRef.push().setValue(entry, (error, ref) -> latch.countDown());
        try {
            latch.await(5, TimeUnit.SECONDS);
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        }
    }

    public List<PlayerScore> fetchTopTenScoresAsync() {
        List<PlayerScore> parsedFromRest = tryFetchTopTenViaRetrofit();
        if (!parsedFromRest.isEmpty()) {
            return limitTopTen(parsedFromRest);
        }

        CountDownLatch latch = new CountDownLatch(1);
        List<PlayerScore> list = new ArrayList<>();
        scoresRef.orderByChild("score").limitToLast(50)
                .addListenerForSingleValueEvent(new ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull DataSnapshot snapshot) {
                        for (DataSnapshot child : snapshot.getChildren()) {
                            PlayerScore item = child.getValue(PlayerScore.class);
                            if (item != null) {
                                list.add(item);
                            }
                        }
                        latch.countDown();
                    }

                    @Override
                    public void onCancelled(@NonNull DatabaseError error) {
                        latch.countDown();
                    }
                });

        try {
            latch.await(5, TimeUnit.SECONDS);
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        }
        return limitTopTen(list);
    }

    private List<PlayerScore> tryFetchTopTenViaRetrofit() {
        List<PlayerScore> result = new ArrayList<>();
        try {
            Response< java.util.Map<String, PlayerScore> > response = restApi.getTopScoresRest().execute();
            if (response.isSuccessful() && response.body() != null) {
                for (PlayerScore entry : response.body().values()) {
                    if (entry != null) {
                        result.add(entry);
                    }
                }
            }
        } catch (IOException | RuntimeException ignored) {
        }
        return result;
    }

    private List<PlayerScore> limitTopTen(List<PlayerScore> items) {
        Collections.sort(items, new Comparator<PlayerScore>() {
            @Override
            public int compare(PlayerScore a, PlayerScore b) {
                int byScore = Integer.compare(b.getScore(), a.getScore());
                if (byScore != 0) return byScore;
                return Long.compare(b.getTimestamp(), a.getTimestamp());
            }
        });
        if (items.size() > 10) {
            return new ArrayList<>(items.subList(0, 10));
        }
        return items;
    }
}