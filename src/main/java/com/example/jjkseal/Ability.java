package com.example.jjkseal;

import java.util.Arrays;
import java.util.List;

/** Все способности. Базовые открываются на 1, 5 и 15 уровне, сильные и территории на 20, 25 и 30. */
public enum Ability {
    BARRIER(JJKClass.INFINITY, "Бесконечность", "Вы неуязвимы к атакам 8 с", 1, 30),
    BLUE(JJKClass.INFINITY, "Синий", "Стягивает врагов в точку и ранит", 5, 12),
    RED(JJKClass.INFINITY, "Красный", "Мощно отбрасывает и ранит всех рядом", 15, 20),

    PURPLE(JJKClass.INFINITY, "Фиолетовый", "Пробивающий всё шар вперёд", 20, 30),
    VOID_QUICK(JJKClass.INFINITY, "Территория: 0.2 с", "Бездна на 0.2 с: парализует всех вокруг", 25, 45),
    VOID(JJKClass.INFINITY, "Необъятная бездна", "Полная территория: запирает и парализует", 30, 120),

    SLASH(JJKClass.SLASHES, "Разрез", "Режет всех перед вами", 1, 6),
    CLEAVE(JJKClass.SLASHES, "Расщепление", "Тяжёлый удар по цели, сильнее по крепким", 5, 10),
    SHRINE(JJKClass.SLASHES, "Паутина разрезов", "5 с режет всех вокруг", 15, 45),
    FUGA(JJKClass.SLASHES, "Фуга", "Огненная стрела со взрывом. В Гробнице зла вдвое сильнее", 20, 30),
    SHRINE_QUICK(JJKClass.SLASHES, "Гробница зла: миг", "Территория на 1 с: шквал разрезов", 25, 45),
    SHRINE_DOMAIN(JJKClass.SLASHES, "Гробница зла", "Полная открытая территория: непрерывные разрезы", 30, 120),

    DOGS(JJKClass.SHADOWS, "Божественные псы", "Два волка на 20 с", 1, 40),
    NUE(JJKClass.SHADOWS, "Нуэ", "Молния по цели", 5, 14),
    ELEPHANT(JJKClass.SHADOWS, "Слон", "Волна сбивает и замедляет врагов", 15, 25),
    MAHORAGA(JJKClass.SHADOWS, "Махорага", "Призывает Божественного генерала: адаптируется к урону. 40 с", 20, 180),
    SHADOW_QUICK(JJKClass.SHADOWS, "Неполный сад теней", "Малая территория: тени вяжут врагов, вам усиление", 25, 45),
    SHADOW_DOMAIN(JJKClass.SHADOWS, "Сад химерических теней", "Полная территория: тьма и всё новые волки", 30, 120),

    SWAP(JJKClass.BOOGIE, "Хлопок", "Меняет вас местами с целью", 1, 6),
    DAZE(JJKClass.BOOGIE, "Обман", "Ослепляет и замедляет врагов рядом", 5, 15),
    BROTHER(JJKClass.BOOGIE, "Лучший друг", "Сила и скорость на 15 с", 15, 40),

    FLASH(JJKClass.BLACK_FLASH, "Чёрная вспышка", "Следующий удар за 10 с в 2.5 раза сильнее", 1, 15),
    DIVERGENT(JJKClass.BLACK_FLASH, "Рывок кулака", "Рывок вперёд с ударом по всем рядом", 5, 10),
    ZONE(JJKClass.BLACK_FLASH, "Зона", "Сила, скорость и защита на 15 с", 15, 45),
    YUJI_QUICK(JJKClass.BLACK_FLASH, "Территория Юдзи: миг", "Мгновенный удар по душам всех вокруг", 25, 45),
    YUJI_DOMAIN(JJKClass.BLACK_FLASH, "Территория Юдзи", "Полная территория: бьёт по душам, вам усиление", 30, 120),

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

    /** Стоимость в проклятой энергии. */
    public int cost() { return Math.min(90, 8 + cooldownSeconds / 2); }

    /** Перезарядка уменьшается на 7% за каждый ранг. */
    public int cooldownTicks(int rank) {
        return Math.round(cooldownSeconds * 20 * (1 - 0.07F * (rank - 1)));
    }

    /** Новые эффекты, которые открываются на рангах 3 и 5. */
    public String rankPerks() {
        if (selfOnly()) return "Ранг 3: регенерация при применении\nРанг 5: ещё и поглощение";
        return switch (owner) {
            case INFINITY -> "Ранг 3: замедляет\nРанг 5: подбрасывает";
            case SLASHES -> "Ранг 3: иссушение\nРанг 5: лечит вас";
            case SHADOWS -> "Ранг 3: слепит\nРанг 5: иссушение";
            case BOOGIE -> "Ранг 3: вам скорость\nРанг 5: вам защита";
            case BLACK_FLASH -> "Ранг 3: замедляет\nРанг 5: вам сила";
            case STRAW_DOLL -> "Ранг 3: яд\nРанг 5: слабость и свечение";
            case SPEECH -> "Ранг 3: слабость\nРанг 5: утомление";
        };
    }

    /** Способности без прямого урона. */
    public boolean selfOnly() {
        return switch (this) {
            case BARRIER, DOGS, SWAP, BROTHER, FLASH, ZONE, FREEZE -> true;
            default -> false;
        };
    }

    public static List<Ability> of(JJKClass type) {
        return Arrays.stream(values()).filter(a -> a.owner == type).toList();
    }
}
