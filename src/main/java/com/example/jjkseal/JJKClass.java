package com.example.jjkseal;

public enum JJKClass {
    INFINITY("Бесконечность (Годжо)"),
    SLASHES("Разрезы (Сукуна)"),
    SHADOWS("Десять теней (Мегуми)"),
    BOOGIE("Буги-вуги (Тодо)"),
    BLACK_FLASH("Чёрная вспышка (Юдзи)"),
    STRAW_DOLL("Соломенная кукла (Нобара)"),
    SPEECH("Проклятая речь (Инумаки)");

    public final String title;

    JJKClass(String title) {
        this.title = title;
    }
}
