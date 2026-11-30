package com.example.jjkseal;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import javax.annotation.Nullable;
import java.util.UUID;

/** Общие данные сервера: единственный куб и тот, кто внутри. */
public class SealData extends SavedData {
    public UUID cubeId = UUID.randomUUID();
    public boolean issued;
    @Nullable public UUID sealed;      // максимум одно существо
    public String sealedName = "";
    public boolean sealedIsPlayer;
    public boolean selfSealed;
    public int sealedTicks;
    public CompoundTag returnPos = new CompoundTag();
    // игроки, освобождённые пока были не в сети
    public CompoundTag pending = new CompoundTag();

    public static SealData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(SealData::load, SealData::new, "jjkseal");
    }

    private static SealData load(CompoundTag tag) {
        SealData d = new SealData();
        if (tag.hasUUID("cubeId")) d.cubeId = tag.getUUID("cubeId");
        d.issued = tag.getBoolean("issued");
        if (tag.hasUUID("sealed")) d.sealed = tag.getUUID("sealed");
        d.sealedName = tag.getString("name");
        d.sealedIsPlayer = tag.getBoolean("isPlayer");
        d.selfSealed = tag.getBoolean("self");
        d.sealedTicks = tag.getInt("ticks");
        d.returnPos = tag.getCompound("return");
        d.pending = tag.getCompound("pending");
        return d;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        tag.putUUID("cubeId", cubeId);
        tag.putBoolean("issued", issued);
        if (sealed != null) tag.putUUID("sealed", sealed);
        tag.putString("name", sealedName);
        tag.putBoolean("isPlayer", sealedIsPlayer);
        tag.putBoolean("self", selfSealed);
        tag.putInt("ticks", sealedTicks);
        tag.put("return", returnPos);
        tag.put("pending", pending);
        return tag;
    }

    public void clearSeal() {
        sealed = null;
        sealedName = "";
        sealedIsPlayer = false;
        selfSealed = false;
        sealedTicks = 0;
        setDirty();
    }
}
