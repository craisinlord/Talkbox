package com.craisinlord.talkbox.core.net.message;

import com.craisinlord.talkbox.core.net.Direction;
import com.craisinlord.talkbox.core.net.wire.WireDecoder;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeMap;

public final class MessageRegistry {
    private final Map<Direction, Map<Integer, MessageType<?>>> byId;
    private final Map<Direction, Map<Class<?>, MessageType<?>>> byClass;

    private MessageRegistry(Builder builder) {
        Map<Direction, Map<Integer, MessageType<?>>> ids = new EnumMap<>(Direction.class);
        Map<Direction, Map<Class<?>, MessageType<?>>> classes = new EnumMap<>(Direction.class);
        for (Direction direction : Direction.values()) {
            ids.put(direction, Collections.unmodifiableMap(new TreeMap<>(builder.byId.get(direction))));
            classes.put(direction, Map.copyOf(builder.byClass.get(direction)));
        }
        this.byId = Collections.unmodifiableMap(ids);
        this.byClass = Collections.unmodifiableMap(classes);
    }

    public static Builder builder() {
        return new Builder();
    }

    public Optional<MessageType<?>> byId(Direction direction, int id) {
        return Optional.ofNullable(byId.get(direction).get(id));
    }

    public Optional<MessageType<?>> byClass(Direction direction, Class<?> type) {
        return Optional.ofNullable(byClass.get(direction).get(type));
    }

    public int idOf(Direction direction, Message message) {
        Objects.requireNonNull(message, "message");
        return byClass(direction, message.getClass())
                .orElseThrow(() -> new IllegalArgumentException(
                        message.getClass().getSimpleName() + " is not registered " + direction))
                .id();
    }

    public List<MessageType<?>> types(Direction direction) {
        return List.copyOf(byId.get(direction).values());
    }

    public static final class Builder {
        private final Map<Direction, Map<Integer, MessageType<?>>> byId = new EnumMap<>(Direction.class);
        private final Map<Direction, Map<Class<?>, MessageType<?>>> byClass = new EnumMap<>(Direction.class);

        private Builder() {
            for (Direction direction : Direction.values()) {
                byId.put(direction, new HashMap<>());
                byClass.put(direction, new HashMap<>());
            }
        }

        public <T extends ClientboundMessage> Builder clientbound(int id, Class<T> type, WireDecoder<T> decoder) {
            return register(new MessageType<>(id, Direction.CLIENTBOUND, type, decoder));
        }

        public <T extends ServerboundMessage> Builder serverbound(int id, Class<T> type, WireDecoder<T> decoder) {
            return register(new MessageType<>(id, Direction.SERVERBOUND, type, decoder));
        }

        public Builder register(MessageType<?> type) {
            Objects.requireNonNull(type, "type");
            Map<Integer, MessageType<?>> ids = byId.get(type.direction());
            Map<Class<?>, MessageType<?>> classes = byClass.get(type.direction());
            MessageType<?> existingId = ids.get(type.id());
            if (existingId != null) {
                throw new IllegalArgumentException("Duplicate " + type.direction() + " message id " + type.id()
                        + ": " + existingId.type().getSimpleName() + " and " + type.type().getSimpleName());
            }
            if (classes.containsKey(type.type())) {
                throw new IllegalArgumentException("Duplicate " + type.direction() + " registration of "
                        + type.type().getSimpleName());
            }
            ids.put(type.id(), type);
            classes.put(type.type(), type);
            return this;
        }

        public MessageRegistry build() {
            return new MessageRegistry(this);
        }
    }
}
