package com.example.smartmotoristandcyclistsafetyapplication;

public class UserProfile {
    public String name;
    public String email;
    public String imageUri;

    public UserProfile() {
    }

    public UserProfile(String name, String email, String imageUri) {
        this.name = name;
        this.email = email;
        this.imageUri = imageUri;
    }
}