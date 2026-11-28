package com.sbjeiindex.util;

import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.wrapper.IBackpackWrapper;
import net.p3pp3rf1y.sophisticatedbackpacks.network.RequestBackpackInventoryContentsPayload;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import javax.annotation.Nullable;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Keeps the client-side UUID-backed backpack storage fresh while JEI is inspecting it. */
public final class BackpackClientContentsSync {
    private static final Logger LOGGER = LogManager.getLogger();
    @Nullable
    private static final BackpackContentsRequest REQUEST = findRequest();
    private static final long REQUEST_INTERVAL_NANOS = 2_000_000_000L;
    private static final Map<UUID, Long> LAST_REQUESTS = new HashMap<>();
    private static final Map<UUID, List<WeakReference<IBackpackWrapper>>> WRAPPERS = new HashMap<>();

    private BackpackClientContentsSync() {
    }

    public static void registerAndRequest(IBackpackWrapper wrapper, String handlerName, String identifier, int slot) {
        wrapper.getContentsUuid().ifPresent(uuid -> {
            register(uuid, wrapper);
            long now = System.nanoTime();
            Long lastRequest = LAST_REQUESTS.get(uuid);
            if (REQUEST != null && (lastRequest == null || now - lastRequest >= REQUEST_INTERVAL_NANOS)) {
                LAST_REQUESTS.put(uuid, now);
                try {
                    ClientPacketDistributor.sendToServer(REQUEST.create(handlerName, identifier, slot, uuid));
                } catch (ReflectiveOperationException e) {
                    LOGGER.error("Unable to construct Sophisticated Backpack contents request", e);
                }
            }
        });
    }

    @Nullable
    private static BackpackContentsRequest findRequest() {
        try {
            return BackpackContentsRequest.find(RequestBackpackInventoryContentsPayload.class, UUID.class);
        } catch (ReflectiveOperationException e) {
            LOGGER.error("Sophisticated Backpacks does not expose a compatible backpack contents request", e);
            return null;
        }
    }

    private static void register(UUID uuid, IBackpackWrapper wrapper) {
        List<WeakReference<IBackpackWrapper>> references = WRAPPERS.computeIfAbsent(uuid, ignored -> new ArrayList<>());
        boolean registered = false;
        for (int i = references.size() - 1; i >= 0; i--) {
            IBackpackWrapper existing = references.get(i).get();
            if (existing == null) {
                references.remove(i);
            } else if (existing == wrapper) {
                registered = true;
            }
        }
        if (!registered) {
            references.add(new WeakReference<>(wrapper));
        }
    }

    public static void contentsUpdated(UUID uuid) {
        List<WeakReference<IBackpackWrapper>> references = WRAPPERS.get(uuid);
        if (references == null) {
            return;
        }
        for (int i = references.size() - 1; i >= 0; i--) {
            IBackpackWrapper wrapper = references.get(i).get();
            if (wrapper == null) {
                references.remove(i);
            } else {
                wrapper.onContentsUpdated();
            }
        }
        if (references.isEmpty()) {
            WRAPPERS.remove(uuid);
            LAST_REQUESTS.remove(uuid);
        }
    }
}
