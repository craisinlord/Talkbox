package com.craisinlord.talkbox.mc.entity;

import com.craisinlord.talkbox.mc.server.EntityActions;
import com.craisinlord.talkbox.mc.ability.NpcPet;
import com.craisinlord.talkbox.mc.ability.NpcRiding;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.facing.FacingMode;
import com.craisinlord.talkbox.core.npc.NpcLook;
import com.craisinlord.talkbox.mc.text.McText;
import com.craisinlord.talkbox.mc.combat.CombatTags;
import com.craisinlord.talkbox.mc.combat.NpcCombat;
import java.util.Collections;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

public class TalkboxNpcEntity extends PathfinderMob {
    public static final String POSE_STAND = "stand";

    private static final String TAG_ROOT = "Talkbox";
    private static final String TAG_NPC = "Npc";
    private static final String TAG_SKIN = "Skin";
    private static final String TAG_SLIM = "Slim";
    private static final String TAG_SHOW_ARMOR = "ShowArmor";
    private static final String TAG_POSE = "Pose";
    private static final String TAG_DISGUISE = "Disguise";
    private static final String TAG_MODEL = "Model";
    private static final String TAG_NAME = "Name";
    private static final String TAG_TITLE = "Title";
    private static final String TAG_COMBAT_STATS = "CombatStats";
    private static final String TAG_COMBAT_WEAPON = "CombatWeapon";
    private static final Set<EquipmentSlot> ARMOR = EnumSet.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET);
    private static final float LOOK_AT_PLAYER_RANGE = 8.0F;
    private static final float LOOK_TURN_SPEED = 30.0F;
    private static final int GOAL_FLOAT = 0;
    private static final int GOAL_LOOK_AT_PLAYER = 1;
    private static final int GOAL_LOOK_AROUND = 2;
    private static final int GOAL_WANDER = 3;
    public static final String POSE_SLEEP = "sleep";
    public static final String POSE_KNEEL = "kneel";
    private static final float SLEEP_PICK_RADIUS = 0.6f;
    private static final int ANIMATION_TICKS = 40;
    private static final int SCRIPTED_LOOK_TICKS = 600;

    private static final EntityDataAccessor<String> DATA_NPC_ID = define();
    private static final EntityDataAccessor<String> DATA_SKIN = define();
    private static final EntityDataAccessor<Boolean> DATA_SLIM = SynchedEntityData.defineId(TalkboxNpcEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_SHOW_ARMOR = SynchedEntityData.defineId(TalkboxNpcEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<String> DATA_POSE = define();
    private static final EntityDataAccessor<String> DATA_DISGUISE = define();
    private static final EntityDataAccessor<String> DATA_MODEL = define();
    private static final EntityDataAccessor<String> DATA_DISPLAY_NAME = define();
    private static final EntityDataAccessor<String> DATA_TITLE = define();
    private static final EntityDataAccessor<Boolean> DATA_TALKING = SynchedEntityData.defineId(TalkboxNpcEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<String> DATA_BEHAVIOR_POSE = define();
    private static final EntityDataAccessor<String> DATA_ANIMATION = define();

    private final Set<UUID> talkingWith = new LinkedHashSet<>();
    private final NpcCombat combat = new NpcCombat(this);
    private final NpcRiding riding = new NpcRiding(this);
    private final NpcPet companion = new NpcPet(this);
    private NpcLook clientLook;
    private String clientDisguise;
    private boolean scriptedMove;
    private Vec3 scriptedLook;
    private int scriptedLookUntil;
    private int animationSerial;
    private int animationUntil;
    private int wanderRadius;
    private double wanderSpeed = 0.6;
    private boolean persistent = true;

    private String parsedModelRaw = "";
    private TbId parsedModel;
    private String parsedDisguiseRaw = "";
    private Optional<Identifier> parsedDisguise = Optional.empty();

    public TalkboxNpcEntity(EntityType<? extends TalkboxNpcEntity> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        EntityActions.setInvulnerable(this, true);
    }

    private static EntityDataAccessor<String> define() {
        return SynchedEntityData.defineId(TalkboxNpcEntity.class, EntityDataSerializers.STRING);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_NPC_ID, "");
        builder.define(DATA_SKIN, "");
        builder.define(DATA_SLIM, false);
        builder.define(DATA_SHOW_ARMOR, true);
        builder.define(DATA_POSE, POSE_STAND);
        builder.define(DATA_DISGUISE, "");
        builder.define(DATA_MODEL, "");
        builder.define(DATA_DISPLAY_NAME, "");
        builder.define(DATA_TITLE, "");
        builder.define(DATA_TALKING, false);
        builder.define(DATA_BEHAVIOR_POSE, "");
        builder.define(DATA_ANIMATION, "");
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(GOAL_FLOAT, new FloatGoal(this));
        goalSelector.addGoal(GOAL_LOOK_AT_PLAYER, new LookAtPlayerGoal(this, Player.class, LOOK_AT_PLAYER_RANGE) {
            @Override
            public boolean canUse() {
                return !isBehaviorSleeping() && super.canUse();
            }

            @Override
            public boolean canContinueToUse() {
                return !isBehaviorSleeping() && super.canContinueToUse();
            }
        });
        goalSelector.addGoal(GOAL_LOOK_AROUND, new RandomLookAroundGoal(this) {
            @Override
            public boolean canUse() {
                return !isBehaviorSleeping() && super.canUse();
            }

            @Override
            public boolean canContinueToUse() {
                return !isBehaviorSleeping() && super.canContinueToUse();
            }
        });
        goalSelector.addGoal(GOAL_WANDER, new TalkboxWanderGoal(this));
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        riding.tick();
        companion.tick();
        combat.tick();
        if (tickCount > animationUntil && !animation().isEmpty()) {
            entityData.set(DATA_ANIMATION, "");
        }
        if (scriptedLook != null && tickCount > scriptedLookUntil) {
            scriptedLook = null;
        }
        if (scriptedLook != null) {
            getLookControl().setLookAt(scriptedLook.x, scriptedLook.y, scriptedLook.z, LOOK_TURN_SPEED, LOOK_TURN_SPEED);
        }
        if (talkingWith.isEmpty()) {
            return;
        }
        if (!scriptedMove) {
            getNavigation().stop();
        }
        Player partner = level().getPlayerByUUID(talkingWith.iterator().next());
        if (partner != null && scriptedLook == null) {
            getLookControl().setLookAt(partner, LOOK_TURN_SPEED, LOOK_TURN_SPEED);
        }
    }

    public boolean canWander() {
        return wanderRadius > 0 && talkingWith.isEmpty() && !scriptedMove && behaviorPose().isEmpty();
    }

    public void setWander(int radius, double speed) {
        wanderRadius = Math.max(0, radius);
        wanderSpeed = speed > 0 ? speed : wanderSpeed;
        if (wanderRadius == 0) {
            getNavigation().stop();
        }
    }

    public int wanderRadius() {
        return wanderRadius;
    }

    public double wanderSpeed() {
        return wanderSpeed;
    }

    public String behaviorPose() {
        return entityData.get(DATA_BEHAVIOR_POSE);
    }

    public void setBehaviorPose(String pose) {
        entityData.set(DATA_BEHAVIOR_POSE, pose == null ? "" : pose);
    }

    public boolean isBehaviorSleeping() {
        return POSE_SLEEP.equals(behaviorPose());
    }

    @Override
    public float getPickRadius() {
        return POSE_SLEEP.equals(effectivePose()) && disguiseType().isEmpty() ? SLEEP_PICK_RADIUS : super.getPickRadius();
    }

    public String effectivePose() {
        String behavior = behaviorPose();
        return behavior.isEmpty() ? npcPose() : behavior;
    }

    public FacingMode facingMode(String lookPose) {
        if (scriptedLook != null) {
            return FacingMode.NONE;
        }
        String pose = lookPose == null || !behaviorPose().isEmpty() ? effectivePose() : lookPose;
        FacingMode mode = FacingMode.forPose(pose);
        return mode == FacingMode.FULL && scriptedMove ? FacingMode.HEAD : mode;
    }

    public NpcCombat combat() {
        return combat;
    }

    public void playAnimation(String animation) {
        if (animation == null || animation.isBlank() || level().isClientSide()) {
            return;
        }
        animationSerial = (animationSerial + 1) & 0xFFFF;
        animationUntil = tickCount + ANIMATION_TICKS;
        entityData.set(DATA_ANIMATION, animationSerial + "|" + animation.strip());
    }

    public String animation() {
        return entityData.get(DATA_ANIMATION);
    }

    public NpcRiding riding() {
        return riding;
    }

    public NpcPet companion() {
        return companion;
    }

    @Override
    public void rideTick() {
        super.rideTick();
        riding.afterRide();
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (combat.blocksDamage(source)) {
            return false;
        }
        return super.hurtServer(level, source, amount);
    }

    @Override
    protected void actuallyHurt(ServerLevel level, DamageSource source, float amount) {
        super.actuallyHurt(level, source, amount);
        combat.afterHurt(source);
    }

    @Override
    public boolean shouldBeSaved() {
        return !passing() && super.shouldBeSaved();
    }

    @Override
    public boolean saveAsPassenger(ValueOutput output) {
        return !passing() && super.saveAsPassenger(output);
    }

    private boolean passing() {
        return entityTags().contains(CombatTags.STAND_IN) || entityTags().contains(CombatTags.ACTOR);
    }

    @Override
    protected void removeAfterChangingDimensions() {
        leaveDimension();
        super.removeAfterChangingDimensions();
    }

    private void leaveDimension() {
        combat.discardShots();
        riding.abandon();
        companion.remove();
    }

    @Override
    public void remove(RemovalReason reason) {
        if (reason.shouldDestroy()) {
            combat.disengage();
        }
        if (!level().isClientSide() && (reason.shouldDestroy() || !shouldBeSaved())) {
            riding.remove();
            companion.remove();
        }
        super.remove(reason);
    }

    public void setScriptedMove(boolean scripted) {
        scriptedMove = scripted;
    }

    public void setScriptedLook(double x, double y, double z) {
        scriptedLook = new Vec3(x, y, z);
        scriptedLookUntil = tickCount + SCRIPTED_LOOK_TICKS;
    }

    public void clearScript() {
        scriptedMove = false;
        scriptedLook = null;
    }

    public void setNpcTalking(UUID player, boolean talking) {
        if (talking) {
            talkingWith.add(player);
            if (!scriptedMove) {
                getNavigation().stop();
            }
        } else {
            talkingWith.remove(player);
            if (talkingWith.isEmpty()) {
                clearScript();
            }
        }
        entityData.set(DATA_TALKING, !talkingWith.isEmpty());
    }

    public Set<UUID> talkingWith() {
        return Collections.unmodifiableSet(talkingWith);
    }

    public boolean isTalking() {
        return entityData.get(DATA_TALKING);
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (level().isClientSide() && hand == InteractionHand.MAIN_HAND && !npcId().isEmpty()) {
            return InteractionResult.SUCCESS;
        }
        return super.mobInteract(player, hand);
    }

    public String npcId() {
        return entityData.get(DATA_NPC_ID);
    }

    public void setNpcId(String npcId) {
        entityData.set(DATA_NPC_ID, npcId == null ? "" : npcId);
    }

    public void setClientLook(NpcLook look) {
        NpcLook next = level().isClientSide() ? look : null;
        if (next == clientLook) {
            return;
        }
        clientLook = next;
        clientDisguise = clientLook == null ? null : NpcPresentationApplier.disguise(clientLook.disguise());
    }

    public String skin() {
        return clientLook == null ? entityData.get(DATA_SKIN) : clientLook.skin();
    }

    public void setSkin(String skin) {
        entityData.set(DATA_SKIN, skin == null ? "" : skin);
    }

    public boolean slimArms() {
        return clientLook == null ? entityData.get(DATA_SLIM) : clientLook.slimArms();
    }

    public void setSlimArms(boolean slim) {
        entityData.set(DATA_SLIM, slim);
    }

    public boolean showArmor() {
        return clientLook == null ? entityData.get(DATA_SHOW_ARMOR) : clientLook.showArmor();
    }

    public void setShowArmor(boolean show) {
        entityData.set(DATA_SHOW_ARMOR, show);
    }

    @Override
    public ItemStack getItemBySlot(EquipmentSlot slot) {
        return level().isClientSide() && ARMOR.contains(slot) && !showArmor() ? ItemStack.EMPTY : super.getItemBySlot(slot);
    }

    public String npcPose() {
        if (clientLook == null) {
            return entityData.get(DATA_POSE);
        }
        return clientLook.pose().isEmpty() ? POSE_STAND : clientLook.pose();
    }

    public void setNpcPose(String pose) {
        entityData.set(DATA_POSE, pose == null || pose.isEmpty() ? POSE_STAND : pose);
    }

    public float npcScale() {
        return getScale();
    }

    public String disguiseRaw() {
        return clientLook == null ? entityData.get(DATA_DISGUISE) : clientDisguise;
    }

    public Optional<Identifier> disguiseType() {
        String raw = disguiseRaw();
        if (!raw.equals(parsedDisguiseRaw)) {
            parsedDisguise = raw.isEmpty() ? Optional.empty() : Optional.ofNullable(Identifier.tryParse(raw));
            parsedDisguiseRaw = raw;
        }
        return parsedDisguise;
    }

    public String modelRaw() {
        if (clientLook == null) {
            return entityData.get(DATA_MODEL);
        }
        return clientLook.model() == null ? "" : clientLook.model().toString();
    }

    public TbId modelId() {
        if (clientLook != null) {
            return clientLook.model();
        }
        String raw = entityData.get(DATA_MODEL);
        if (!raw.equals(parsedModelRaw)) {
            parsedModel = raw.isEmpty() ? null : TbId.tryParse(raw, TbId.DEFAULT_NAMESPACE);
            parsedModelRaw = raw;
        }
        return parsedModel;
    }

    public void setModel(TbId model) {
        entityData.set(DATA_MODEL, model == null ? "" : model.toString());
    }

    public void setDisguise(String entityTypeId) {
        entityData.set(DATA_DISGUISE, entityTypeId == null ? "" : entityTypeId);
    }

    public String displayNameRaw() {
        return clientLook == null ? entityData.get(DATA_DISPLAY_NAME) : clientLook.plateName();
    }

    public Component displayNameComponent() {
        return McText.parse(displayNameRaw(), level().registryAccess());
    }

    public void setDisplayNameRaw(String nameJsonOrPlain) {
        entityData.set(DATA_DISPLAY_NAME, nameJsonOrPlain == null ? "" : nameJsonOrPlain);
    }

    public String titleRaw() {
        return clientLook == null ? entityData.get(DATA_TITLE) : clientLook.plateTitle();
    }

    public Component titleComponent() {
        return McText.parse(titleRaw(), level().registryAccess());
    }

    public void setTitleRaw(String titleJsonOrPlain) {
        entityData.set(DATA_TITLE, titleJsonOrPlain == null ? "" : titleJsonOrPlain);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        ValueOutput data = output.child(TAG_ROOT);
        data.putString(TAG_NPC, npcId());
        data.putString(TAG_SKIN, skin());
        data.putBoolean(TAG_SLIM, slimArms());
        data.putBoolean(TAG_SHOW_ARMOR, showArmor());
        data.putString(TAG_POSE, npcPose());
        data.putString(TAG_DISGUISE, disguiseRaw());
        data.putString(TAG_MODEL, modelRaw());
        data.putString(TAG_NAME, displayNameRaw());
        data.putString(TAG_TITLE, titleRaw());
        if (combat.statsApplied()) {
            data.putBoolean(TAG_COMBAT_STATS, true);
        }
        if (combat.weaponGiven()) {
            data.putBoolean(TAG_COMBAT_WEAPON, true);
        }
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        input.child(TAG_ROOT).ifPresent(data -> {
            setNpcId(data.getStringOr(TAG_NPC, ""));
            setSkin(data.getStringOr(TAG_SKIN, ""));
            setSlimArms(data.getBooleanOr(TAG_SLIM, false));
            setShowArmor(data.getBooleanOr(TAG_SHOW_ARMOR, true));
            setNpcPose(data.getStringOr(TAG_POSE, POSE_STAND));
            setDisguise(data.getStringOr(TAG_DISGUISE, ""));
            setModel(TbId.tryParse(data.getStringOr(TAG_MODEL, ""), TbId.DEFAULT_NAMESPACE));
            setDisplayNameRaw(data.getStringOr(TAG_NAME, ""));
            setTitleRaw(data.getStringOr(TAG_TITLE, ""));
            combat.loaded(data.getBooleanOr(TAG_COMBAT_STATS, false), data.getBooleanOr(TAG_COMBAT_WEAPON, false));
        });
    }

    @Override
    public boolean removeWhenFarAway(double distanceSquared) {
        return !persistent;
    }

    @Override
    public boolean requiresCustomPersistence() {
        return persistent;
    }

    @Override
    public boolean isPersistenceRequired() {
        return persistent;
    }

    public void setPersistent(boolean value) {
        persistent = value;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void doPush(Entity entity) {
    }

    @Override
    protected void pushEntities() {
    }

    @Override
    public boolean canBeLeashed() {
        return false;
    }

    @Override
    public boolean isPushedByFluid() {
        return false;
    }
}
