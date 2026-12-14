package com.uoc.juegoazaruoc;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

import java.util.ArrayList;
import java.util.List;

public class DatabaseHelper extends SQLiteOpenHelper {

    private static final String DATABASE_NAME = "juego_azar_uoc.db";
    private static final int DATABASE_VERSION = 3;

    private static final String TABLE_PLAYER = "jugador";
    private static final String COL_USER_UID = "user_uid";
    private static final String COL_COINS = "monedas";

    private static final String TABLE_PARTIDAS = "partidas";
    private static final String COL_PARTIDA_ID = "id";
    private static final String COL_FECHA = "fecha";
    private static final String COL_PUNTUACION = "puntuacion";
    private static final String COL_RESULTADO = "resultado";
    private static final String COL_UBICACION = "ubicacion";

    public DatabaseHelper(Context context) {
        super(context, DATABASE_NAME, null, DATABASE_VERSION);
    }

    private String getCurrentUserUid() {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user != null && user.getUid() != null && !user.getUid().trim().isEmpty()) {
            return user.getUid().trim();
        }
        return "local_default";
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        String createPlayerTable = "CREATE TABLE " + TABLE_PLAYER + " (" +
                COL_USER_UID + " TEXT PRIMARY KEY, " +
                COL_COINS + " INTEGER)";
        db.execSQL(createPlayerTable);

        String createPartidasTable = "CREATE TABLE " + TABLE_PARTIDAS + " (" +
                COL_PARTIDA_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, " +
                COL_USER_UID + " TEXT, " +
                COL_FECHA + " TEXT, " +
                COL_PUNTUACION + " INTEGER, " +
                COL_RESULTADO + " TEXT, " +
                COL_UBICACION + " TEXT)";
        db.execSQL(createPartidasTable);
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        db.execSQL("DROP TABLE IF EXISTS " + TABLE_PLAYER);
        db.execSQL("DROP TABLE IF EXISTS " + TABLE_PARTIDAS);
        onCreate(db);
    }

    public int getPlayerCoins() {
        String uid = getCurrentUserUid();
        SQLiteDatabase db = this.getWritableDatabase();
        Cursor cursor = db.rawQuery(
                "SELECT " + COL_COINS + " FROM " + TABLE_PLAYER + " WHERE " + COL_USER_UID + " = ?",
                new String[]{uid}
        );
        int coins = 100;
        if (cursor.moveToFirst()) {
            coins = cursor.getInt(0);
        } else {
            ContentValues values = new ContentValues();
            values.put(COL_USER_UID, uid);
            values.put(COL_COINS, 100);
            db.insertWithOnConflict(TABLE_PLAYER, null, values, SQLiteDatabase.CONFLICT_IGNORE);
        }
        cursor.close();
        return coins;
    }

    public void updatePlayerCoins(int newCoins) {
        String uid = getCurrentUserUid();
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put(COL_USER_UID, uid);
        values.put(COL_COINS, newCoins);
        db.insertWithOnConflict(TABLE_PLAYER, null, values, SQLiteDatabase.CONFLICT_REPLACE);
    }

    public void insertPartida(Partida partida) {
        String uid = getCurrentUserUid();
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put(COL_USER_UID, uid);
        values.put(COL_FECHA, partida.getFecha());
        values.put(COL_PUNTUACION, partida.getPuntuacion());
        values.put(COL_RESULTADO, partida.getResultado());
        values.put(COL_UBICACION, partida.getUbicacion());
        db.insert(TABLE_PARTIDAS, null, values);
    }

    public List<Partida> getBestPartidas() {
        String uid = getCurrentUserUid();
        List<Partida> lista = new ArrayList<>();
        SQLiteDatabase db = this.getReadableDatabase();
        Cursor cursor = db.rawQuery(
                "SELECT * FROM " + TABLE_PARTIDAS +
                        " WHERE " + COL_USER_UID + " = ?" +
                        " ORDER BY " + COL_PUNTUACION + " DESC LIMIT 20",
                new String[]{uid}
        );

        if (cursor.moveToFirst()) {
            do {
                String fecha = cursor.getString(cursor.getColumnIndexOrThrow(COL_FECHA));
                int puntuacion = cursor.getInt(cursor.getColumnIndexOrThrow(COL_PUNTUACION));
                String resultado = cursor.getString(cursor.getColumnIndexOrThrow(COL_RESULTADO));
                int locIndex = cursor.getColumnIndex(COL_UBICACION);
                String ubicacion = (locIndex >= 0 && !cursor.isNull(locIndex))
                        ? cursor.getString(locIndex) : "-";
                lista.add(new Partida(fecha, puntuacion, resultado, ubicacion));
            } while (cursor.moveToNext());
        }
        cursor.close();
        return lista;
    }
}