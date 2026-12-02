package com.example.jjkseal;

import net.minecraft.world.item.Tier;
import net.minecraft.world.item.crafting.Ingredient;

public class JJKTier implements Tier {
    public static final JJKTier CURSED = new JJKTier(2200, 6.0F, 2.0F);
    private final int uses;
    private final float speed;
    private final float damage;

    private JJKTier(int uses, float speed, float damage) {
        this.uses = uses;
        this.speed = speed;
        this.damage = damage;
    }

    @Override public int getUses() { return uses; }
    @Override public float getSpeed() { return speed; }
    @Override public float getAttackDamageBonus() { return damage; }
    @Override public int getLevel() { return 3; }
    @Override public int getEnchantmentValue() { return 18; }
    @Override public Ingredient getRepairIngredient() { return Ingredient.EMPTY; }
}
