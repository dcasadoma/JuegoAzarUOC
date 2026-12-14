package com.uoc.juegoazaruoc;

public class PlayerScore {
    private String uid;
    private String playerName;
    private String playerEmail;
    private int score;
    private int reward;
    private String date;
    private String location;
    private long timestamp;

    public PlayerScore() {
    }

    public PlayerScore(String uid, String playerName, String playerEmail, int score, int reward, String date, String location, long timestamp) {
        this.uid = uid;
        this.playerName = playerName;
        this.playerEmail = playerEmail;
        this.score = score;
        this.reward = reward;
        this.date = date;
        this.location = location;
        this.timestamp = timestamp;
    }

    public String getUid() {
        return uid;
    }

    public void setUid(String uid) {
        this.uid = uid;
    }

    public String getPlayerName() {
        return playerName;
    }

    public void setPlayerName(String playerName) {
        this.playerName = playerName;
    }

    public String getPlayerEmail() {
        return playerEmail;
    }

    public void setPlayerEmail(String playerEmail) {
        this.playerEmail = playerEmail;
    }

    public int getScore() {
        return score;
    }

    public void setScore(int score) {
        this.score = score;
    }

    public int getReward() {
        return reward;
    }

    public void setReward(int reward) {
        this.reward = reward;
    }

    public String getDate() {
        return date;
    }

    public void setDate(String date) {
        this.date = date;
    }

    public String getLocation() {
        return location;
    }

    public void setLocation(String location) {
        this.location = location;
    }

    public long getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(long timestamp) {
        this.timestamp = timestamp;
    }
}