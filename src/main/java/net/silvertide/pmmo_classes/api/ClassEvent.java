package net.silvertide.pmmo_classes.api;

import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.ICancellableEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.silvertide.pmmo_classes.data.AscendedClassSkill;
import net.silvertide.pmmo_classes.data.IClassSkill;
import net.silvertide.pmmo_classes.data.PrimaryClassSkill;
import net.silvertide.pmmo_classes.data.SubClassSkill;

/**
 * Fired on {@code NeoForge.EVENT_BUS}, on the server only, whenever a player's classes change.
 *
 * <p>Each change has a {@code Pre} event, fired before it happens, and a {@code Post} event, fired
 * after. Cancelling a {@code Pre} event stops the change: an item that would have granted the class
 * is kept, and nothing is removed. Use {@code Post} to react to changes that really happened.
 *
 * <p>The class is a {@link PrimaryClassSkill}, {@link SubClassSkill} or {@link AscendedClassSkill};
 * check with {@code instanceof}. {@link IClassSkill#getSkillName()} is its PMMO skill.
 */
public abstract class ClassEvent extends PlayerEvent {
    private final ServerPlayer serverPlayer;
    private final IClassSkill classSkill;

    protected ClassEvent(ServerPlayer serverPlayer, IClassSkill classSkill) {
        super(serverPlayer);
        this.serverPlayer = serverPlayer;
        this.classSkill = classSkill;
    }

    public ServerPlayer getServerPlayer() {
        return serverPlayer;
    }

    public IClassSkill getClassSkill() {
        return classSkill;
    }

    /** A player gains a class they did not hold, at {@link #getLevel()}. */
    public abstract static class Gained extends ClassEvent {
        private final long level;

        protected Gained(ServerPlayer serverPlayer, IClassSkill classSkill, long level) {
            super(serverPlayer, classSkill);
            this.level = level;
        }

        public long getLevel() {
            return level;
        }

        public static class Pre extends Gained implements ICancellableEvent {
            public Pre(ServerPlayer serverPlayer, IClassSkill classSkill, long level) {
                super(serverPlayer, classSkill, level);
            }
        }

        public static class Post extends Gained {
            public Post(ServerPlayer serverPlayer, IClassSkill classSkill, long level) {
                super(serverPlayer, classSkill, level);
            }
        }
    }

    /** A primary class the player holds goes from {@link #getOldLevel()} to {@link #getNewLevel()}. */
    public abstract static class Leveled extends ClassEvent {
        private final long oldLevel;
        private final long newLevel;

        protected Leveled(ServerPlayer serverPlayer, IClassSkill classSkill, long oldLevel, long newLevel) {
            super(serverPlayer, classSkill);
            this.oldLevel = oldLevel;
            this.newLevel = newLevel;
        }

        public long getOldLevel() {
            return oldLevel;
        }

        public long getNewLevel() {
            return newLevel;
        }

        public static class Pre extends Leveled implements ICancellableEvent {
            public Pre(ServerPlayer serverPlayer, IClassSkill classSkill, long oldLevel, long newLevel) {
                super(serverPlayer, classSkill, oldLevel, newLevel);
            }
        }

        public static class Post extends Leveled {
            public Post(ServerPlayer serverPlayer, IClassSkill classSkill, long oldLevel, long newLevel) {
                super(serverPlayer, classSkill, oldLevel, newLevel);
            }
        }
    }

    /**
     * A player loses a class they held at {@link #getLevel()}. Classes that go together, such as a
     * primary class and its subclass, are removed together: cancelling any of their {@code Pre}
     * events keeps all of them.
     */
    public abstract static class Removed extends ClassEvent {
        private final long level;
        private final Reason reason;

        protected Removed(ServerPlayer serverPlayer, IClassSkill classSkill, long level, Reason reason) {
            super(serverPlayer, classSkill);
            this.level = level;
            this.reason = reason;
        }

        public long getLevel() {
            return level;
        }

        public Reason getReason() {
            return reason;
        }

        public static class Pre extends Removed implements ICancellableEvent {
            public Pre(ServerPlayer serverPlayer, IClassSkill classSkill, long level, Reason reason) {
                super(serverPlayer, classSkill, level, reason);
            }
        }

        public static class Post extends Removed {
            public Post(ServerPlayer serverPlayer, IClassSkill classSkill, long level, Reason reason) {
                super(serverPlayer, classSkill, level, reason);
            }
        }

        public enum Reason {
            /** The player gave up a class on the manage classes screen. */
            PLAYER_REMOVED,
            /** A new subclass or ascended class took this one's place. */
            REPLACED,
            /**
             * The player no longer meets the rules for it, for example after a config or datapack
             * change, or an ascended class whose two classes are no longer both high enough.
             * Cancelling leaves the player outside the rules until the next check, at their next login.
             */
            RULES
        }
    }
}
