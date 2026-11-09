package com.craisinlord.talkbox.core.api.integration;

import com.craisinlord.talkbox.core.api.TbId;
import java.util.UUID;

public interface Currency {
    TbId id();

    String displayName();

    long balance(UUID player);

    boolean withdraw(UUID player, long amount);

    boolean deposit(UUID player, long amount);

    default boolean available() {
        return true;
    }
}
