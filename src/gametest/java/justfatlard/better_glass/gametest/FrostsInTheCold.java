package justfatlard.better_glass.gametest;

import justfatlard.pandorical.api.BlockEntry;
import justfatlard.pandorical.api.PandoricalApi;
import justfatlard.pandorical.api.RelPos;
import justfatlard.pandorical.api.StructurePose;
import justfatlard.pandorical.client.contextmodel.ContextModels;
import justfatlard.pandorical.client.structure.StructureManager;
import justfatlard.pandorical.client.structure.StructureMesh;
import justfatlard.pandorical.gametest.Pictures;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerConnection;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.IntPredicate;

/**
 * A window's edges frost over in the cold: a rim in a cold biome, the corners too where it snows,
 * nothing where it is mild or where no daylight comes. Each is a window of blocks and one of panes,
 * asked for the pieces the game draws it with. Glass carried into the snow aboard a structure frosts too.
 */
public final class FrostsInTheCold implements FabricClientGameTest {
	private static final String SHIP = "better-glass-gametest:ship";

	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			TestServerContext server = world.getServer();
			TestServerConnection connection = world.getConnection();
			connection.waitForChunksRender();
			server.waitFor(s -> PandoricalApi.isAvailable(connection.getServerPlayer()));
			BlockPos at = server.computeOnServer(s -> connection.getServerPlayer().blockPosition()).above(30);

			check(context, server, at, "minecraft:plains", false, false);
			check(context, server, at, "minecraft:taiga", true, false);
			check(context, server, at, "minecraft:snowy_plains", true, true);

			aboard(context, server, at.above(30));

			// The same window with every side of it walled in, so no daylight reaches the glass.
			fill(server, at.offset(-3, -3, -3), at.offset(7, 6, 7), "minecraft:stone");
			windows(server, at);
			context.waitTicks(40);
			for (BlockPos corner : new BlockPos[] {at, at.south(4)}) {
				if (!drawn(context, corner)) throw new AssertionError("a window no daylight reaches is drawn with nothing at all");
				Set<String> dark = frost(context, corner);
				if (!dark.isEmpty()) throw new AssertionError("a window no daylight reaches frosted over: " + dark);
			}

			if (Pictures.wanted()) picture(context, server, connection, at.above(20));
		}
		System.out.println("[better-glass test] PASSED FrostsInTheCold");
	}

	private static void check(ClientGameTestContext context, TestServerContext server, BlockPos at, String biome, boolean rim, boolean corners) {
		server.runCommand("fillbiome %s %s %s".formatted(spot(at.offset(-12, -12, -12)), spot(at.offset(12, 12, 12)), biome));
		windows(server, at);
		context.waitFor(client -> client.level.getBiome(at).is(id(biome)), 200);
		context.waitTicks(20);
		for (BlockPos corner : new BlockPos[] {at, at.south(4)}) {
			String what = context.computeOnClient(client -> client.level.getBlockState(corner).toString()) + " in " + biome;
			if (!drawn(context, corner)) throw new AssertionError(what + " is drawn with nothing at all");
			Set<String> found = frost(context, corner);
			boolean hasRim = found.stream().anyMatch(name -> !name.contains("corner"));
			boolean hasCorners = found.stream().anyMatch(name -> name.contains("corner"));
			if (hasRim != rim || hasCorners != corners) throw new AssertionError(what + " has frost " + found);
			// The middle of the window has no edge for frost to come from; clear glass draws nothing there.
			Set<String> middle = frost(context, corner.offset(1, 1, 0));
			if (!middle.isEmpty()) {
				throw new AssertionError("the middle of " + what + " has frost " + middle);
			}
		}
	}

	/** A block of glass aboard a structure frosts as it is carried into the snow and clears as it comes back. */
	private static void aboard(ClientGameTestContext context, TestServerContext server, BlockPos at) {
		server.runCommand("fillbiome %s %s minecraft:plains".formatted(spot(at.offset(-12, -8, -12)), spot(at.offset(11, 8, 12))));
		server.runCommand("fillbiome %s %s minecraft:snowy_plains".formatted(spot(at.offset(12, -8, -12)), spot(at.offset(36, 8, 12))));
		fill(server, at.offset(8, -2, 11), at.offset(16, -2, 11), "minecraft:barrier");
		server.runCommand("tp @a %s 180 0".formatted(spot(at.offset(12, -1, 11))));
		context.waitFor(client -> client.level.getBiome(at.east(24)).is(id("minecraft:snowy_plains")), 200);
		server.runOnServer(s -> {
			ArmorStand anchor = new ArmorStand(EntityTypes.ARMOR_STAND, s.overworld());
			anchor.setPos(at.getX(), at.getY(), at.getZ());
			anchor.setNoGravity(true);
			anchor.setInvisible(true);
			s.overworld().addFreshEntity(anchor);
			PandoricalApi.structures().spawn(anchor, SHIP, List.of(new BlockEntry(new RelPos(0, 0, 0), Blocks.GLASS.defaultBlockState())),
				new StructurePose(at.getX(), at.getY(), at.getZ(), 0));
		});
		context.waitFor(client -> pieces() > 0, 200);
		context.waitTicks(20);
		int clear = context.computeOnClient(client -> pieces());
		sail(server, at.east(24));
		waitForPieces(context, now -> now > clear, "glass aboard did not frost over in the snow");
		sail(server, at);
		waitForPieces(context, now -> now == clear, "glass aboard kept its frost back in mild land");
		server.runOnServer(s -> PandoricalApi.structures().despawn(SHIP));
	}

	private static void waitForPieces(ClientGameTestContext context, IntPredicate until, String otherwise) {
		for (int tick = 0; tick < 200; tick++) {
			if (until.test(context.computeOnClient(client -> pieces()))) return;
			context.waitTick();
		}
		throw new AssertionError(otherwise + ": drawn with " + context.computeOnClient(client -> pieces()) + " faces");
	}

	private static void sail(TestServerContext server, BlockPos to) {
		server.runOnServer(s -> PandoricalApi.structures().updatePose(SHIP, new StructurePose(to.getX(), to.getY(), to.getZ(), 0)));
	}

	/** How many faces the glass aboard is drawn with; none until it has been drawn. */
	private static int pieces() {
		var ship = StructureManager.byId().get(SHIP);
		StructureMesh mesh = ship == null ? null : ship.mesh();
		return mesh == null ? 0 : mesh.translucentQuads() + mesh.cutoutQuads() + mesh.solidQuads();
	}

	/** Three by three of glass, and of panes four blocks south. */
	private static void windows(TestServerContext server, BlockPos at) {
		fill(server, at, at.offset(2, 2, 0), "minecraft:glass");
		fill(server, at.south(4), at.offset(2, 2, 4), "minecraft:glass_pane[east=true,west=true]");
	}

	private static void picture(ClientGameTestContext context, TestServerContext server, TestServerConnection connection, BlockPos at) {
		Pictures.stage(context, server, Pictures.MORNING);
		// Three huts' fronts side by side, one biome each: mild, cold, snowy.
		String[] biomes = {"minecraft:plains", "minecraft:taiga", "minecraft:snowy_plains"};
		int x = (at.getX() >> 4) * 16, y = at.getY(), z = at.getZ();
		for (int i = 0; i < 3; i++) {
			int left = x + i * 8;
			server.runCommand("fillbiome %d %d %d %d %d %d %s".formatted(left, y - 4, z - 12, left + 7, y + 11, z + 12, biomes[i]));
			fill(server, new BlockPos(left, y - 1, z - 6), new BlockPos(left + 7, y - 1, z + 8), i == 2 ? "minecraft:snow_block" : "minecraft:grass_block");
			fill(server, new BlockPos(left, y, z), new BlockPos(left + 7, y + 4, z), "minecraft:spruce_planks");
			fill(server, new BlockPos(left, y, z - 5), new BlockPos(left + 7, y + 4, z - 5), "minecraft:dark_oak_planks");
			fill(server, new BlockPos(left + 1, y + 1, z), new BlockPos(left + 3, y + 3, z), "minecraft:glass_pane[east=true,west=true]");
			fill(server, new BlockPos(left + 5, y + 1, z), new BlockPos(left + 6, y + 3, z), "minecraft:light_blue_stained_glass");
		}
		server.runCommand("tp @a %d %d %d 180 4".formatted(x + 12, y, z + 8));
		Pictures.shoot(context, connection, "frosted-windows");
		server.runCommand("tp @a %d %d %d 180 0".formatted(x + 19, y + 1, z + 3));
		Pictures.shoot(context, connection, "frosted-close");
	}

	/** The frost among the pieces the client draws this block with, by texture. */
	private static Set<String> frost(ClientGameTestContext context, BlockPos pos) {
		return context.computeOnClient(client -> {
			Set<String> found = new TreeSet<>();
			for (BakedQuad quad : quads(client, pos)) {
				String name = quad.materialInfo().sprite().contents().name().getPath();
				if (name.contains("block/frost/")) found.add(name);
			}
			return found;
		});
	}

	private static boolean drawn(ClientGameTestContext context, BlockPos pos) {
		return context.computeOnClient(client -> !quads(client, pos).isEmpty());
	}

	private static List<BakedQuad> quads(Minecraft client, BlockPos pos) {
		BlockState state = client.level.getBlockState(pos);
		List<BlockStateModelPart> parts = new ArrayList<>();
		ContextModels.resolve(client.getModelManager().getBlockStateModelSet().get(state), state, client.level, pos)
			.collectParts(RandomSource.create(0), parts);
		List<BakedQuad> quads = new ArrayList<>();
		for (BlockStateModelPart part : parts) {
			quads.addAll(part.getQuads(null));
			for (Direction side : Direction.values()) quads.addAll(part.getQuads(side));
		}
		return quads;
	}

	private static ResourceKey<Biome> id(String biome) {
		return ResourceKey.create(Registries.BIOME, Identifier.parse(biome));
	}

	private static String spot(BlockPos pos) {
		return pos.getX() + " " + pos.getY() + " " + pos.getZ();
	}

	private static void fill(TestServerContext server, BlockPos from, BlockPos to, String block) {
		server.runCommand("fill %s %s %s".formatted(spot(from), spot(to), block));
	}
}
