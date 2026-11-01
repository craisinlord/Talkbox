package com.craisinlord.talkbox.compat.antos;

import com.craisinlord.talkbox.Talkbox;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.mc.McIds;
import com.craisinlord.talkbox.mc.server.McServerPlatform;
import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import java.lang.ref.WeakReference;

final class AntosBridge {
    static final String GRANT_TASK = "grant_task";
    static final String UNLOCK_ARCHIVE = "unlock_archive";

    private static final String ROOT = "com.craisinlord.antos.";

    private final Method antazonAccess;
    private final Method wallet;
    private final Method credit;
    private final Method debit;
    private final Method session;
    private final Method workspaceDataAccess;
    private final Method faceIdAccount;
    private final Method accountId;
    private final Constructor<?> accountWorkspace;
    private final Method taskProgress;
    private final Method saveWorkspaceProgress;
    private final Method isGranted;
    private final Method taskExists;
    private final Method isTaskComplete;
    private final Method recordCustomEvent;
    private final Method registerObjective;
    private final Method applyOrQueueGrant;
    private WeakReference<Object> sharedWorkspace = new WeakReference<>(null);
    private WeakReference<ServerPlayer> sharedPlayer = new WeakReference<>(null);
    private Object sharedAccount;
    private int sharedTick = -1;

    AntosBridge() throws ReflectiveOperationException {
        Class<?> antazon = type("content.antazon.AntazonServerData");
        Class<?> workspaceData = type("content.computer.ComputerWorkspaceData");
        Class<?> accountInfo = type("content.computer.ComputerWorkspaceData$AccountInfo");
        Class<?> workspace = type("content.computer.AccountWorkspace");
        Class<?> progress = type("content.computer.ComputerTaskProgress");
        Class<?> tasks = type("content.computer.ComputerTasks");
        antazonAccess = method(antazon, "access", 1, true);
        wallet = method(antazon, "wallet", 1, false);
        credit = method(antazon, "credit", 2, false);
        debit = method(antazon, "debit", 2, false);
        session = method(type("content.network.AnternetAccountHandler"), "session", 1, true);
        workspaceDataAccess = method(workspaceData, "access", 1, true);
        faceIdAccount = method(workspaceData, "faceIdAccount", 1, false);
        accountId = method(accountInfo, "accountId", 0, false);
        accountWorkspace = constructor(workspace, 2);
        taskProgress = method(workspace, "taskProgress", 0, false);
        saveWorkspaceProgress = method(workspace, "saveWorkspaceProgress", 0, false);
        isGranted = method(progress, "isGranted", 1, false);
        taskExists = method(tasks, "taskExists", 1, true);
        isTaskComplete = method(tasks, "isTaskComplete", 3, true);
        recordCustomEvent = method(tasks, "recordCustomEvent", 5, true);
        registerObjective = method(type("api.task.TaskObjectiveRegistry"), "register", 1, true);
        applyOrQueueGrant = method(type("compat.ftbquests.AntOSFTBBridge"), "applyOrQueueGrant", 3, true);
    }

    static Optional<McServerPlatform> platform() {
        if (!Talkbox.isInitialized()) {
            return Optional.empty();
        }
        return Talkbox.runtime().platform();
    }

    static Optional<ServerPlayer> player(UUID id) {
        if (id == null) {
            return Optional.empty();
        }
        return platform().map(platform -> platform.player(id));
    }

    static Object location(TbId id) {
        return McIds.toLocation(id);
    }

    void registerObjective(TbId type) {
        call(registerObjective, null, location(type));
    }

    long wallet(MinecraftServer server, UUID owner) {
        Object value = call(wallet, antazon(server), owner);
        return value instanceof Long amount ? amount : 0L;
    }

    void credit(MinecraftServer server, UUID owner, long amount) {
        call(credit, antazon(server), owner, amount);
    }

    boolean debit(MinecraftServer server, UUID owner, long amount) {
        return Boolean.TRUE.equals(call(debit, antazon(server), owner, amount));
    }

    UUID walletOwner(MinecraftServer server, UUID playerId, ServerPlayer online) {
        Object account = account(server, playerId, online);
        if (account != null) {
            Object id = call(accountId, account);
            if (id instanceof UUID uuid) {
                return uuid;
            }
        }
        return playerId;
    }

    Object account(MinecraftServer server, UUID playerId, ServerPlayer online) {
        if (online != null) {
            Object active = call(session, null, online);
            if (active != null) {
                return active;
            }
        }
        return call(faceIdAccount, call(workspaceDataAccess, null, server), playerId);
    }

    Object sharedWorkspace(ServerPlayer player, Object account, int tick) {
        Object shared = sharedWorkspace.get();
        if (shared != null && sharedTick == tick && sharedPlayer.get() == player && account.equals(sharedAccount)) {
            return shared;
        }
        Object created = workspace(player, account);
        sharedWorkspace = new WeakReference<>(created);
        sharedPlayer = new WeakReference<>(player);
        sharedAccount = account;
        sharedTick = tick;
        return created;
    }

    private void forgetShared() {
        sharedWorkspace = new WeakReference<>(null);
        sharedAccount = null;
    }

    Object workspace(ServerPlayer player, Object account) {
        try {
            return accountWorkspace.newInstance(player, account);
        } catch (InvocationTargetException e) {
            throw unwrap(e);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("AntOS AccountWorkspace could not be created", e);
        }
    }

    boolean taskExists(TbId task) {
        return Boolean.TRUE.equals(call(taskExists, null, location(task)));
    }

    boolean isTaskComplete(ServerPlayer player, Object workspace, TbId task) {
        return Boolean.TRUE.equals(call(isTaskComplete, null, player, workspace, location(task)));
    }

    boolean isGranted(Object workspace, TbId task) {
        return Boolean.TRUE.equals(call(isGranted, call(taskProgress, workspace), location(task)));
    }

    void recordCustomEvent(ServerPlayer player, Object workspace, TbId type, TbId target, int amount) {
        call(recordCustomEvent, null, player, workspace, location(type), location(target), amount);
        call(saveWorkspaceProgress, workspace);
        forgetShared();
    }

    boolean applyOrQueueGrant(ServerPlayer player, String action, TbId target) {
        forgetShared();
        return Boolean.TRUE.equals(call(applyOrQueueGrant, null, player, action, location(target)));
    }

    private Object antazon(MinecraftServer server) {
        return call(antazonAccess, null, server);
    }

    private static Object call(Method method, Object target, Object... args) {
        try {
            return method.invoke(target, args);
        } catch (InvocationTargetException e) {
            throw unwrap(e);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException("AntOS method " + method.getName() + " is not accessible", e);
        }
    }

    private static RuntimeException unwrap(InvocationTargetException e) {
        Throwable cause = e.getCause();
        if (cause instanceof RuntimeException runtime) {
            return runtime;
        }
        if (cause instanceof Error error) {
            throw error;
        }
        return new IllegalStateException("AntOS call failed", cause);
    }

    private static Class<?> type(String name) throws ClassNotFoundException {
        return Class.forName(ROOT + name, false, AntosBridge.class.getClassLoader());
    }

    private static Method method(Class<?> owner, String name, int params, boolean isStatic) throws NoSuchMethodException {
        Method found = null;
        for (Method candidate : owner.getMethods()) {
            if (candidate.getName().equals(name) && candidate.getParameterCount() == params
                    && Modifier.isStatic(candidate.getModifiers()) == isStatic) {
                if (found != null) {
                    throw new NoSuchMethodException("Ambiguous AntOS method " + owner.getName() + "." + name + "/" + params);
                }
                found = candidate;
            }
        }
        if (found == null) {
            throw new NoSuchMethodException("Missing AntOS method " + owner.getName() + "." + name + "/" + params);
        }
        return found;
    }

    private static Constructor<?> constructor(Class<?> owner, int params) throws NoSuchMethodException {
        for (Constructor<?> candidate : owner.getConstructors()) {
            if (candidate.getParameterCount() == params) {
                return candidate;
            }
        }
        throw new NoSuchMethodException("Missing AntOS constructor " + owner.getName() + "/" + params);
    }
}
