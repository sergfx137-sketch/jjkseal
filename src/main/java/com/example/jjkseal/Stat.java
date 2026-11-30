package com.example.jjkseal;

public enum Stat {
    STRENGTH("Сила", "+1 к урону в ближнем бою"),
    HEALTH("Здоровье", "+1 сердце"),
    SPEED("Скорость", "+2% к скорости"),
    DEFENSE("Защита", "-2% получаемого урона"),
    TECHNIQUE("Техника", "+5% к урону способностей");

    public static final int MAX = 20;

    public final String title;
    public final String description;

    Stat(String title, String description) {
        this.title = title;
        this.description = description;
    }
}
