package com.rhodesterminal.account;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/** 存在主世界存档里的账户表：data/rhodesterminal_accounts.dat */
public class AccountData extends SavedData {
    private static final String FILE = "rhodesterminal_accounts";
    private static final Factory<AccountData> FACTORY = new Factory<>(AccountData::new, AccountData::load, null);

    private final Map<UUID, TerminalAccount> accounts = new HashMap<>();

    public static AccountData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, FILE);
    }

    public TerminalAccount get(UUID player) {
        return accounts.get(player);
    }

    public boolean isNameTaken(String name) {
        String key = name.strip().toLowerCase(Locale.ROOT);
        return accounts.values().stream().anyMatch(a -> a.name().toLowerCase(Locale.ROOT).equals(key));
    }

    public void put(UUID player, TerminalAccount account) {
        accounts.put(player, account);
        setDirty();
    }

    private static AccountData load(CompoundTag tag, HolderLookup.Provider registries) {
        AccountData data = new AccountData();
        ListTag list = tag.getList("accounts", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag entry = list.getCompound(i);
            if (entry.hasUUID("uuid")) {
                data.accounts.put(entry.getUUID("uuid"), TerminalAccount.load(entry));
            }
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        accounts.forEach((uuid, account) -> {
            CompoundTag entry = account.save();
            entry.putUUID("uuid", uuid);
            list.add(entry);
        });
        tag.put("accounts", list);
        return tag;
    }
}
