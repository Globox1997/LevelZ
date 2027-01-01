package net.levelz.entity;

import com.mojang.serialization.Codec;
import net.levelz.access.ServerPlayerSyncAccess;
import net.levelz.init.EntityInit;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoveSimulationType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.Stream;

// Improvements inspiried by Clumps made by jaredlll08 which is licensed under MIT and can be found here:
// https://github.com/jaredlll08/Clumps/blob/1.19/Common/src/main/java/com/blamejared/clumps/mixin/MixinExperienceOrb.java

public class LevelExperienceOrbEntity extends Entity {

    private static final Codec<Map<String, Integer>> CLUMPED_MAP_CODEC = Codec.unboundedMap(Codec.STRING, Codec.INT);

    private int orbAge;
    private int health = 5;
    private int amount;
    private int pickingCount = 1;
    private Player target;
    private Map<Integer, Integer> clumpedMap;

    public LevelExperienceOrbEntity(Level world, double x, double y, double z, int amount) {
        this(EntityInit.LEVEL_EXPERIENCE_ORB, world);
        this.setPos(x, y, z);
        this.setYRot((float) (this.random.nextDouble() * 360.0));
        this.setDeltaMovement((this.random.nextDouble() * (double) 0.2f - (double) 0.1f) * 2.0, this.random.nextDouble() * 0.2 * 2.0, (this.random.nextDouble() * (double) 0.2f - (double) 0.1f) * 2.0);
        this.amount = amount;
    }

    public LevelExperienceOrbEntity(EntityType<? extends LevelExperienceOrbEntity> entityType, Level world) {
        super(entityType, world);
    }

    @Override
    public MoveSimulationType getMoveSimulationType() {
        return MoveSimulationType.SERVER_AND_CLIENT;
    }

    @Override
    protected Entity.MovementEmission getMovementEmission() {
        return Entity.MovementEmission.NONE;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
    }

    @Override
    public void tick() {
        Vec3 vec3d;
        double d;
        super.tick();
        this.xo = this.getX();
        this.yo = this.getY();
        this.zo = this.getZ();
        if (this.isEyeInFluid(FluidTags.WATER)) {
            this.applyWaterMovement();
        } else if (!this.isNoGravity()) {
            this.setDeltaMovement(this.getDeltaMovement().add(0.0, -0.03, 0.0));
        }
        if (this.level().getFluidState(this.blockPosition()).is(FluidTags.LAVA)) {
            this.setDeltaMovement((this.random.nextFloat() - this.random.nextFloat()) * 0.2f, 0.2f, (this.random.nextFloat() - this.random.nextFloat()) * 0.2f);
        }
        if (!this.level().noCollision(this.getBoundingBox())) {
            this.moveTowardsClosestSpace(this.getX(), (this.getBoundingBox().minY + this.getBoundingBox().maxY) / 2.0, this.getZ());
        }
        if (this.tickCount % 20 == 1) {
            this.expensiveUpdate();
        }
        if (this.target != null && (this.target.isSpectator() || this.target.isDeadOrDying())) {
            this.target = null;
        }
        if (this.target != null
                && (d = (vec3d = new Vec3(this.target.getX() - this.getX(), this.target.getY() + (double) this.target.getEyeHeight() / 2.0 - this.getY(), this.target.getZ() - this.getZ()))
                .lengthSqr()) < 64.0) {
            double e = 1.0 - Math.sqrt(d) / 8.0;
            this.setDeltaMovement(this.getDeltaMovement().add(vec3d.normalize().scale(e * e * 0.1)));
        }
        this.move(MoverType.SELF, this.getDeltaMovement());
        float vec3d2 = 0.98f;
        if (this.onGround()) {
            vec3d2 = this.level().getBlockState(this.blockPosition().below()).getBlock().getFriction() * 0.98f;
        }
        this.setDeltaMovement(this.getDeltaMovement().multiply(vec3d2, 0.98, vec3d2));
        if (this.onGround()) {
            this.setDeltaMovement(this.getDeltaMovement().multiply(1.0, -0.9, 1.0));
        }
        ++this.orbAge;
        if (this.orbAge >= 6000) {
            this.discard();
        }
    }

    private void expensiveUpdate() {
        if (this.target == null || this.target.distanceToSqr(this) > 64.0) {
            this.target = this.level().getNearestPlayer(this, 8.0);
        }
        if (this.level() instanceof ServerLevel) {
            List<LevelExperienceOrbEntity> list = this.level().getEntities(EntityTypeTest.forClass(LevelExperienceOrbEntity.class), this.getBoundingBox().inflate(0.5), this::isMergeable);
            for (LevelExperienceOrbEntity experienceOrbEntity : list) {
                this.merge(experienceOrbEntity);
            }
        }
    }

    public static void spawn(ServerLevel world, Vec3 pos, int amount) {
        while (amount > 0) {
            int i = LevelExperienceOrbEntity.roundToOrbSize(amount);
            amount -= i;
            if (LevelExperienceOrbEntity.wasMergedIntoExistingOrb(world, pos, i)) {
                continue;
            }
            world.addFreshEntity(new LevelExperienceOrbEntity(world, pos.x(), pos.y(), pos.z(), i));
        }
    }

    private static boolean wasMergedIntoExistingOrb(ServerLevel world, Vec3 pos, int amount) {
        AABB box = AABB.ofSize(pos, 1.0, 1.0, 1.0);
        int i = world.getRandom().nextInt(40);
        List<LevelExperienceOrbEntity> list = world.getEntities(EntityTypeTest.forClass(LevelExperienceOrbEntity.class), box, orb -> LevelExperienceOrbEntity.isMergeable(orb, i, amount));
        if (!list.isEmpty()) {
            LevelExperienceOrbEntity experienceOrbEntity = list.get(0);
            Map<Integer, Integer> clumpedMap = experienceOrbEntity.getClumpedMap();
            experienceOrbEntity.setClumpedMap(Stream.of(clumpedMap, Collections.singletonMap(amount, 1)).flatMap(map -> map.entrySet().stream())
                    .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue, Integer::sum)));
            experienceOrbEntity.pickingCount = clumpedMap.values().stream().reduce(Integer::sum).orElse(1);
            experienceOrbEntity.orbAge = 0;
            return true;
        }
        return false;
    }

    private boolean isMergeable(LevelExperienceOrbEntity other) {
        return other.isAlive() && other != this;
    }

    private static boolean isMergeable(LevelExperienceOrbEntity orb, int seed, int amount) {
        return orb.isAlive();
    }

    private void merge(LevelExperienceOrbEntity other) {
        Map<Integer, Integer> otherMap = other.getClumpedMap();
        setClumpedMap(Stream.of(getClumpedMap(), otherMap).flatMap(map -> map.entrySet().stream()).collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue, Integer::sum)));
        this.pickingCount = getClumpedMap().values().stream().reduce(Integer::sum).orElse(1);
        this.orbAge = Math.min(this.orbAge, other.orbAge);
        other.discard();
    }

    private void applyWaterMovement() {
        Vec3 vec3d = this.getDeltaMovement();
        this.setDeltaMovement(vec3d.x * (double) 0.99f, Math.min(vec3d.y + (double) 5.0E-4f, (double) 0.06f), vec3d.z * (double) 0.99f);
    }

    @Override
    protected void doWaterSplashEffect() {
    }

    @Override
    public boolean hurtClient(DamageSource source) {
        return !this.isInvulnerableToBase(source);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (this.isInvulnerableToBase(source)) {
            return false;
        }
        this.markHurt();
        this.health = (int) ((float) this.health - amount);
        if (this.health <= 0) {
            this.discard();
        }
        return true;
    }

    @Override
    public void addAdditionalSaveData(ValueOutput nbt) {
        nbt.putShort("Health", (short) this.health);
        nbt.putShort("Age", (short) this.orbAge);
        nbt.putShort("Value", (short) this.amount);
        nbt.putInt("Count", this.pickingCount);

        Map<String, Integer> map = new HashMap<>();
        getClumpedMap().forEach((value, count) -> map.put(value + "", count));
        nbt.store("clumpedMap", CLUMPED_MAP_CODEC, map);
    }

    @Override
    public void readAdditionalSaveData(ValueInput nbt) {
        this.health = nbt.getShortOr("Health", (short) 5);
        this.orbAge = nbt.getShortOr("Age", (short) 0);
        this.amount = nbt.getShortOr("Value", (short) 0);
        this.pickingCount = Math.max(nbt.getIntOr("Count", 1), 1);

        Map<Integer, Integer> map = new HashMap<>();
        Optional<Map<String, Integer>> clumpedMap = nbt.read("clumpedMap", CLUMPED_MAP_CODEC);
        if (clumpedMap.isPresent()) {
            for (Map.Entry<String, Integer> entry : clumpedMap.get().entrySet()) {
                map.put(Integer.parseInt(entry.getKey()), entry.getValue());
            }
        } else {
            map.put(this.amount, this.pickingCount);
        }
        setClumpedMap(map);
    }

    @Override
    public void playerTouch(Player player) {
        if (!this.level().isClientSide() && player.takeXpDelay == 0 && this.orbAge > 20) {
            player.takeXpDelay = 2;
            player.take(this, 1);
            getClumpedMap().forEach((value, amount) -> {
                ((ServerPlayerSyncAccess) player).addLevelExperience(value * amount);
            });
            this.discard();
        }

    }

    public int getExperienceAmount() {
        return this.amount;
    }

    public int getOrbSize() {
        if (this.amount >= 2477) {
            return 10;
        }
        if (this.amount >= 1237) {
            return 9;
        }
        if (this.amount >= 617) {
            return 8;
        }
        if (this.amount >= 307) {
            return 7;
        }
        if (this.amount >= 149) {
            return 6;
        }
        if (this.amount >= 73) {
            return 5;
        }
        if (this.amount >= 37) {
            return 4;
        }
        if (this.amount >= 17) {
            return 3;
        }
        if (this.amount >= 7) {
            return 2;
        }
        if (this.amount >= 3) {
            return 1;
        }
        return 0;
    }

    public static int roundToOrbSize(int value) {
        if (value >= 2477) {
            return 2477;
        }
        if (value >= 1237) {
            return 1237;
        }
        if (value >= 617) {
            return 617;
        }
        if (value >= 307) {
            return 307;
        }
        if (value >= 149) {
            return 149;
        }
        if (value >= 73) {
            return 73;
        }
        if (value >= 37) {
            return 37;
        }
        if (value >= 17) {
            return 17;
        }
        if (value >= 7) {
            return 7;
        }
        if (value >= 3) {
            return 3;
        }
        return 1;
    }

    @Override
    public boolean isAttackable() {
        return false;
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket(ServerEntity entityTrackerEntry) {
        return new ClientboundAddEntityPacket(this, entityTrackerEntry, this.amount);
    }

    @Override
    public void recreateFromPacket(ClientboundAddEntityPacket packet) {
        super.recreateFromPacket(packet);
        this.amount = packet.getData();
    }

    @Override
    public SoundSource getSoundSource() {
        return SoundSource.AMBIENT;
    }

    private Map<Integer, Integer> getClumpedMap() {
        if (this.clumpedMap == null) {
            this.clumpedMap = new HashMap<>();
            this.clumpedMap.put(this.amount, 1);
        }
        return this.clumpedMap;
    }

    private void setClumpedMap(Map<Integer, Integer> map) {
        this.clumpedMap = map;
        this.amount = getClumpedMap().entrySet().stream().map(entry -> entry.getKey() * entry.getValue()).reduce(Integer::sum).orElse(1);
    }

}
