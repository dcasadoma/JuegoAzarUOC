package com.uoc.juegoazaruoc;

public class CommonPot {
    private int amount;
    private String lastUpdatedBy;
    private long lastUpdatedAt;

    public CommonPot() {
        this.amount = 0;
        this.lastUpdatedBy = "";
        this.lastUpdatedAt = 0L;
    }

    public CommonPot(int amount, String lastUpdatedBy, long lastUpdatedAt) {
        this.amount = amount;
        this.lastUpdatedBy = lastUpdatedBy;
        this.lastUpdatedAt = lastUpdatedAt;
    }

    public int getAmount() {
        return amount;
    }

    public void setAmount(int amount) {
        this.amount = amount;
    }

    public String getLastUpdatedBy() {
        return lastUpdatedBy;
    }

    public void setLastUpdatedBy(String lastUpdatedBy) {
        this.lastUpdatedBy = lastUpdatedBy;
    }

    public long getLastUpdatedAt() {
        return lastUpdatedAt;
    }

    public void setLastUpdatedAt(long lastUpdatedAt) {
        this.lastUpdatedAt = lastUpdatedAt;
    }
}