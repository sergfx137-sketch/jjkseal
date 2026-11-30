package com.example.jjkseal;

import java.util.Arrays;
import java.util.List;

/** Все способности: по три на класс, открываются на 1, 5 и 15 уровне. */
public enum Ability {
    BARRIER(JJKClass.INFINITY, "Бесконечность", "Вы неуязвимы к атакам 8 с", 1, 30),
    BLUE(JJKClass.INFINITY, "Синий", "Стягивает врагов в точку и ранит", 5, 12),
    RED(JJKClass.INFINITY, "Красный", "Мощно отбрасывает и ранит всех рядом", 15, 20),

    SLASH(JJKClass.SLASHES, "Разрез", "Режет всех перед вами", 1, 6),
    CLEAVE(JJKClass.SLASHES, "Расщепление", "Тяжёлый удар по цели, сильнее по крепким", 5, 10),
    SHRINE(JJKClass.SLASHES, "Святилище", "5 с режет всех вокруг", 15, 45),

    DOGS(JJKClass.SHADOWS, "Божественные псы", "Два волка на 20 с", 1, 40),
    NUE(JJKClass.SHADOWS, "Нуэ", "Молния по цели", 5, 14),
    ELEPHANT(JJKClass.SHADOWS, "Слон", "Волна сбивает и замедляет врагов", 15, 25),

    SWAP(JJKClass.BOOGIE, "Хлопок", "Меняет вас местами с целью", 1, 6),
    DAZE(JJKClass.BOOGIE, "Обман", "Ослепляет и замедляет врагов рядом", 5, 15),
    BROTHER(JJKClass.BOOGIE, "Лучший друг", "Сила и скорость на 15 с", 15, 40),

    FLASH(JJKClass.BLACK_FLASH, "Чёрная вспышка", "Следующий удар за 10 с в 2.5 раза сильнее", 1, 15),
    DIVERGENT(JJKClass.BLACK_FLASH, "Рывок кулака", "Рывок вперёд с ударом по всем рядом", 5, 10),
    ZONE(JJKClass.BLACK_FLASH, "Зона", "Сила, скорость и защита на 15 с", 15, 45),

    DOLL(JJKClass.STRAW_DOLL, "Резонанс", "Урон цели на расстоянии", 1, 12),
    NAILS(JJKClass.STRAW_DOLL, "Гвозди", "Поражает всех в узком конусе", 5, 8),
    HAIRPIN(JJKClass.STRAW_DOLL, "Шпилька", "Взрыв вокруг цели без разрушения блоков", 15, 25),

    FREEZE(JJKClass.SPEECH, "Замри", "Обездвиживает врагов рядом", 1, 20),
    BEGONE(JJKClass.SPEECH, "Прочь", "Отбрасывает врагов", 5, 12),
    BURST(JJKClass.SPEECH, "Взорвись", "Сильный урон всем рядом", 15, 35);

    public static final int MAX_RANK = 5;

    public final JJKClass owner;
    public final String title;
    public final String description;
    public final int requiredLevel;
    public final int cooldownSeconds;

    Ability(JJKClass owner, String title, String description, int requiredLevel, int cooldownSeconds) {
        this.owner = owner;
        this.title = title;
        this.description = description;
        this.requiredLevel = requiredLevel;
        this.cooldownSeconds = cooldownSeconds;
    }

    public static List<Ability> of(JJKClass type) {
        return Arrays.stream(values()).filter(a -> a.owner == type).toList();
    }
}
