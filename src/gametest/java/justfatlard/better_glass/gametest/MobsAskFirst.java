package justfatlard.better_glass.gametest;

import justfatlard.better_glass.Fragile;
import justfatlard.better_glass.Main;
import justfatlard.pandorical.gametest.Smoke;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.gamerules.GameRules;

/**
 * Cracked glass gives way under a mob only where mobs may grief, as Brittle Ice does.
 *
 * <p>A pig is penned on a block of cracked glass with mob_griefing off and left there well past the
 * time the glass bears weight: it holds. Then again with the rule on: it goes. The second pen is also
 * what shows the pig was heavy enough for the first to have gone at all.
 */
public final class MobsAskFirst implements FabricClientGameTest {

	@Override
	public void runTest(ClientGameTestContext context) {
		if (!Smoke.full()) return;
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			TestServerContext server = world.getServer();
			world.getConnection().waitForChunksRender();
			BlockPos origin = server.computeOnServer(s -> world.getConnection().getServerPlayer().blockPosition().above(20));

			if (!holds(context, server, origin, false)) throw new AssertionError("cracked glass gave way under a pig with mob_griefing off");
			if (holds(context, server, origin.offset(6, 0, 0), true)) throw new AssertionError("cracked glass held a pig for good with mob_griefing on");
		}
	}

	/** A pig penned on cracked glass, dropped onto it as anything lands; whether the glass is still there after. */
	private static boolean holds(ClientGameTestContext context, TestServerContext server, BlockPos glass, boolean griefing) {
		server.runOnServer(s -> {
			ServerLevel level = s.overworld();
			level.getGameRules().set(GameRules.MOB_GRIEFING, griefing, s);
			level.setBlock(glass, Main.CRACKED_GLASS.defaultBlockState(), Block.UPDATE_ALL);
			for (BlockPos side : new BlockPos[] {glass.north(), glass.south(), glass.east(), glass.west()}) {
				level.setBlock(side.above(), Blocks.BARRIER.defaultBlockState(), Block.UPDATE_ALL);
				level.setBlock(side.above(2), Blocks.BARRIER.defaultBlockState(), Block.UPDATE_ALL);
			}
			Pig pig = new Pig(EntityTypes.PIG, level);
			pig.snapTo(glass.getX() + 0.5, glass.getY() + 1.5, glass.getZ() + 0.5, 0, 0);
			pig.setPersistenceRequired();
			level.addFreshEntity(pig);
		});
		context.waitTicks(Fragile.BEARS_TICKS + 40);
		return server.computeOnServer(s -> s.overworld().getBlockState(glass).is(Main.CRACKED_GLASS));
	}
}
