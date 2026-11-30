package com.uoc.juegoazaruoc;

public class Partida {
    private int id;
    private final String fecha;
    private final int puntuacion;
    private final String resultado;
    private final String ubicacion;

    public Partida(String fecha, int puntuacion, String resultado, String ubicacion) {
        this.fecha = fecha;
        this.puntuacion = puntuacion;
        this.resultado = resultado;
        this.ubicacion = ubicacion;
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public String getFecha() {
        return fecha;
    }

    public int getPuntuacion() {
        return puntuacion;
    }

    public String getResultado() {
        return resultado;
    }

    public String getUbicacion() {
        return ubicacion;
    }
}