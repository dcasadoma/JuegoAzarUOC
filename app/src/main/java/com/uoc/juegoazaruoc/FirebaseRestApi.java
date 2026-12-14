package com.uoc.juegoazaruoc;

import retrofit2.Call;
import retrofit2.http.GET;

public interface FirebaseRestApi {

    @GET("common_pot.json")
    Call<CommonPot> getCommonPotRest();

    @GET("top_scores.json")
    Call< java.util.Map<String, PlayerScore> > getTopScoresRest();
}