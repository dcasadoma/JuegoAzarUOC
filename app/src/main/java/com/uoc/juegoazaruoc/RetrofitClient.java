package com.uoc.juegoazaruoc;

import com.squareup.moshi.Moshi;

import retrofit2.Retrofit;
import retrofit2.converter.moshi.MoshiConverterFactory;

public class RetrofitClient {

    public static final String BASE_URL = "https://luckyuocmultiplayer-default-rtdb.europe-west1.firebasedatabase.app/";
    private static Retrofit retrofit;

    public static FirebaseRestApi getApi() {
        if (retrofit == null) {
            Moshi moshi = new Moshi.Builder().build();
            retrofit = new Retrofit.Builder()
                    .baseUrl(BASE_URL)
                    .addConverterFactory(MoshiConverterFactory.create(moshi))
                    .build();
        }
        return retrofit.create(FirebaseRestApi.class);
    }
}