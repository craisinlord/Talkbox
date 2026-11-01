package com.craisinlord.talkbox.compat.antos;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.logic.ActionContext;
import com.craisinlord.talkbox.core.logic.EvalContext;
import com.craisinlord.talkbox.core.platform.TbLog;
import com.craisinlord.talkbox.core.trade.currency.CurrencyIds;
import com.craisinlord.talkbox.core.trade.currency.CurrencyProvider;
import com.craisinlord.talkbox.mc.server.McServerPlatform;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import net.minecraft.server.MinecraftServer;

final class AntosCurrency implements CurrencyProvider {
    private final AntosBridge bridge;
    private final TbLog log;
    private final AtomicBoolean warned = new AtomicBoolean();

    AntosCurrency(AntosBridge bridge, TbLog log) {
        this.bridge = Objects.requireNonNull(bridge, "bridge");
        this.log = Objects.requireNonNull(log, "log");
    }

    @Override
    public TbId id() {
        return CurrencyIds.ANTCOINS;
    }

    @Override
    public boolean available() {
        return AntosBridge.platform().isPresent();
    }

    @Override
    public long balance(EvalContext ctx) {
        try {
            Optional<Wallet> wallet = wallet(ctx.playerId());
            return wallet.map(found -> bridge.wallet(found.server(), found.owner())).orElse(0L);
        } catch (RuntimeException e) {
            fail(e);
            return 0L;
        }
    }

    @Override
    public boolean withdraw(ActionContext ctx, long amount) {
        if (amount < 0L) {
            return false;
        }
        try {
            Optional<Wallet> wallet = wallet(ctx.playerId());
            if (wallet.isEmpty()) {
                return false;
            }
            if (amount == 0L) {
                return true;
            }
            Wallet found = wallet.get();
            if (bridge.wallet(found.server(), found.owner()) < amount) {
                return false;
            }
            return bridge.debit(found.server(), found.owner(), amount);
        } catch (RuntimeException e) {
            fail(e);
            return false;
        }
    }

    @Override
    public boolean deposit(ActionContext ctx, long amount) {
        if (amount < 0L) {
            return false;
        }
        try {
            Optional<Wallet> wallet = wallet(ctx.playerId());
            if (wallet.isEmpty()) {
                return false;
            }
            if (amount > 0L) {
                Wallet found = wallet.get();
                bridge.credit(found.server(), found.owner(), amount);
            }
            return true;
        } catch (RuntimeException e) {
            fail(e);
            return false;
        }
    }

    private Optional<Wallet> wallet(UUID player) {
        if (player == null) {
            return Optional.empty();
        }
        Optional<McServerPlatform> platform = AntosBridge.platform();
        if (platform.isEmpty()) {
            return Optional.empty();
        }
        MinecraftServer server = platform.get().server();
        UUID owner = bridge.walletOwner(server, player, platform.get().player(player));
        return Optional.of(new Wallet(server, owner));
    }

    private void fail(RuntimeException error) {
        if (warned.compareAndSet(false, true)) {
            log.error("Talkbox could not reach the AntOS antcoin wallet", error);
        }
    }

    private record Wallet(MinecraftServer server, UUID owner) {}
}
