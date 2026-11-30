package com.example.jjkseal;

public enum JJKClass {
    INFINITY("Бесконечность (Годжо)", "8 с неуязвимости к атакам и отталкивание врагов", 30),
    SLASHES("Разрезы (Сукуна)", "Разрезает всех перед вами", 8),
    SHADOWS("Десять теней (Мегуми)", "Призывает двух волков на 20 с", 40),
    BOOGIE("Буги-вуги (Тодо)", "Меняет вас местами с целью", 6),
    BLACK_FLASH("Чёрная вспышка (Юдзи)", "Следующий удар за 10 с в 2.5 раза сильнее", 15),
    STRAW_DOLL("Соломенная кукла (Нобара)", "Урон цели на расстоянии", 12),
    SPEECH("Проклятая речь (Инумаки)", "«Замри»: обездвиживает врагов рядом", 20);

    public final String title;
    public final String description;
    public final int cooldownSeconds;

    JJKClass(String title, String description, int cooldownSeconds) {
        this.title = title;
        this.description = description;
        this.cooldownSeconds = cooldownSeconds;
    }
}
