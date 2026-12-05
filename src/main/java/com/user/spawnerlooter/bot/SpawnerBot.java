package com.user.spawnerlooter.bot;

import com.user.spawnerlooter.config.ModConfig;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.MobSpawnerBlockEntity;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.chunk.WorldChunk;

import java.util.ArrayList;
import java.util.List;

/**
 * Prosty bot klienta: szuka naturalnych spawnerów (dungeonów) w promieniu
 * ograniczonym do aktualnie załadowanych chunków, podchodzi do nich kopiąc
 * przeszkadzające bloki (normalnym tempem kopania, bez instant-breaka) i
 * niszczy spawner. Zbieranie/odrzucanie itemów obsługuje osobno
 * {@link com.user.spawnerlooter.SpawnerLooterClient#onAutoDropTick}.
 *
 * To NIE jest pathfinding klasy Baritone — to celowo prosty "idź prosto
 * i wykop co w drodze" algorytm. Dobrze radzi sobie w typowych korytarzach
 * dungeona, może utknąć w bardziej złożonym terenie (np. nad lawą) — wtedy
 * bota trzeba wyłączyć ręcznie (ten sam klawisz co włączenie).
 */
public class SpawnerBot {

	public enum State { IDLE, SCANNING, MOVING, MINING, DONE_WAIT }

	private State state = State.IDLE;
	private BlockPos target;
	private BlockPos miningTarget;
	private int miningProgressTicks = 0;
	private int stuckTicks = 0;
	private Vec3d lastPos = Vec3d.ZERO;

	public void toggle() {
		boolean enabled = !ModConfig.INSTANCE.botEnabled;
		ModConfig.INSTANCE.botEnabled = enabled;
		ModConfig.INSTANCE.save();
		state = enabled ? State.SCANNING : State.IDLE;
		target = null;
		miningTarget = null;
		MinecraftClient client = MinecraftClient.getInstance();
		if (client.player != null) {
			client.player.sendMessage(
				net.minecraft.text.Text.literal(enabled
					? "[SpawnerLooter] Bot: WŁĄCZONY"
					: "[SpawnerLooter] Bot: wyłączony"),
				true
			);
		}
	}

	public boolean isEnabled() {
		return ModConfig.INSTANCE.botEnabled;
	}

	public State getState() {
		return state;
	}

	public void tick(MinecraftClient client) {
		if (!ModConfig.INSTANCE.botEnabled) return;
		ClientPlayerEntity player = client.player;
		if (player == null || client.world == null) return;

		switch (state) {
			case IDLE -> state = State.SCANNING;
			case SCANNING -> {
				BlockPos found = findNearestSpawner(client, player);
				if (found != null) {
					target = found;
					state = State.MOVING;
				}
				// jeśli nic nie znaleziono, po prostu czekamy na kolejny tick
				// (np. gracz sam przejdzie dalej i załadują się nowe chunki)
			}
			case MOVING -> tickMoving(client, player);
			case MINING -> tickMining(client, player);
			case DONE_WAIT -> {
				// krótka przerwa po zniszczeniu spawnera zanim szukamy kolejnego
				target = null;
				miningTarget = null;
				state = State.SCANNING;
			}
		}
	}

	// ---------------------------------------------------------------------
	// Skanowanie
	// ---------------------------------------------------------------------

	private BlockPos findNearestSpawner(MinecraftClient client, ClientPlayerEntity player) {
		int radius = ModConfig.INSTANCE.searchRadius;
		int chunkRadius = Math.max(1, radius / 16 + 1);
		BlockPos origin = player.getBlockPos();
		BlockPos best = null;
		double bestDist = Double.MAX_VALUE;

		int pcx = origin.getX() >> 4;
		int pcz = origin.getZ() >> 4;

		for (int cx = pcx - chunkRadius; cx <= pcx + chunkRadius; cx++) {
			for (int cz = pcz - chunkRadius; cz <= pcz + chunkRadius; cz++) {
				if (!client.world.isChunkLoaded(cx, cz)) continue;
				WorldChunk chunk = client.world.getChunk(cx, cz);
				for (BlockEntity be : chunk.getBlockEntities().values()) {
					if (be instanceof MobSpawnerBlockEntity spawner) {
						BlockPos pos = spawner.getPos();
						double dist = pos.getSquaredDistance(origin);
						if (dist <= (double) radius * radius && dist < bestDist) {
							bestDist = dist;
							best = pos;
						}
					}
				}
			}
		}
		return best;
	}

	// ---------------------------------------------------------------------
	// Ruch w stronę celu
	// ---------------------------------------------------------------------

	private void tickMoving(MinecraftClient client, ClientPlayerEntity player) {
		if (target == null || !isSpawnerStillThere(client, target)) {
			state = State.DONE_WAIT;
			return;
		}

		double dist = player.getPos().distanceTo(Vec3d.ofCenter(target));
		if (dist < 2.2) {
			// jesteśmy wystarczająco blisko, zaczynamy kopać spawner
			miningTarget = target;
			state = State.MINING;
			return;
		}

		// blok na drodze na wysokości oczu/nóg gracza -> kopiemy zamiast wchodzić
		BlockPos blockingPos = findBlockingBlock(client, player, target);
		if (blockingPos != null) {
			miningTarget = blockingPos;
			state = State.MINING;
			return;
		}

		steerTowards(player, Vec3d.ofCenter(target));
		detectStuck(player);
	}

	private BlockPos findBlockingBlock(MinecraftClient client, ClientPlayerEntity player, BlockPos goal) {
		Vec3d dir = Vec3d.ofCenter(goal).subtract(player.getPos()).normalize();
		BlockPos feet = player.getBlockPos();
		BlockPos ahead = BlockPos.ofFloored(
			feet.getX() + dir.x,
			feet.getY(),
			feet.getZ() + dir.z
		);
		BlockPos aheadHead = ahead.up();

		if (!isPassable(client, ahead)) return ahead;
		if (!isPassable(client, aheadHead)) return aheadHead;
		return null;
	}

	private boolean isPassable(MinecraftClient client, BlockPos pos) {
		BlockState state = client.world.getBlockState(pos);
		return state.isAir() || !state.isSolidBlock(client.world, pos);
	}

	private void steerTowards(ClientPlayerEntity player, Vec3d goal) {
		Vec3d diff = goal.subtract(player.getPos());
		double yaw = Math.toDegrees(Math.atan2(-diff.x, diff.z));
		player.setYaw((float) yaw);
		player.setPitch(0);

		// ustawiamy wejście "do przodu" tak jak normalny input gracza (nie teleport)
		player.input.movementForward = 1.0f;
		player.input.movementSideways = 0.0f;
		if (diff.y > 0.5 && player.isOnGround()) {
			// 1.21.4: nie ma już pola "jumping" - skok wywołujemy metodą jump()
			player.input.jump();
		}
	}

	private void detectStuck(ClientPlayerEntity player) {
		Vec3d pos = player.getPos();
		if (pos.squaredDistanceTo(lastPos) < 0.0009) {
			stuckTicks++;
		} else {
			stuckTicks = 0;
		}
		lastPos = pos;
		if (stuckTicks > 40) {
			// utknęliśmy na czymś nieprzewidzianym (np. płynącej wodzie/lawie) - poddajemy cel
			stuckTicks = 0;
			state = State.DONE_WAIT;
		}
	}

	// ---------------------------------------------------------------------
	// Kopanie (normalne tempo, z użyciem interactionManager jak przy trzymaniu PPM)
	// ---------------------------------------------------------------------

	private void tickMining(MinecraftClient client, ClientPlayerEntity player) {
		if (miningTarget == null) {
			state = State.MOVING;
			return;
		}
		BlockState blockState = client.world.getBlockState(miningTarget);
		if (blockState.isAir()) {
			// gotowe - jeśli to był spawner, wracamy do szukania kolejnego
			boolean wasFinalTarget = miningTarget.equals(target);
			miningTarget = null;
			miningProgressTicks = 0;
			state = wasFinalTarget ? State.DONE_WAIT : State.MOVING;
			return;
		}

		// patrz na blok i "trzymaj" kopanie, dokładnie jak zwykłe wydobywanie w survivalu
		Vec3d center = Vec3d.ofCenter(miningTarget);
		Vec3d diff = center.subtract(player.getEyePos());
		float yaw = (float) Math.toDegrees(Math.atan2(-diff.x, diff.z));
		float pitch = (float) Math.toDegrees(-Math.atan2(diff.y, Math.sqrt(diff.x * diff.x + diff.z * diff.z)));
		player.setYaw(yaw);
		player.setPitch(pitch);
		player.input.movementForward = 0;
		player.input.movementSideways = 0;

		Direction side = Direction.UP;
		client.interactionManager.updateBlockBreakingProgress(miningTarget, side);
		player.swingHand(net.minecraft.util.Hand.MAIN_HAND);

		miningProgressTicks++;
		if (miningProgressTicks > 20 * 30) {
			// 30 sekund na jednym bloku to ewidentnie coś poszło nie tak (np. bedrock)
			miningProgressTicks = 0;
			miningTarget = null;
			state = State.DONE_WAIT;
		}
	}

	private boolean isSpawnerStillThere(MinecraftClient client, BlockPos pos) {
		return client.world.getBlockState(pos).getBlock() == Blocks.SPAWNER;
	}
}
