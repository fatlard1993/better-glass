package justfatlard.better_glass.gametest;

import justfatlard.pandorical.api.PandoricalApi;
import justfatlard.pandorical.gametest.Pictures;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerConnection;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;

/**
 * The picture for the readme and the mod page: walls of glass and panes joined into sheets, with
 * something behind them to see through to, and the cracked glass broken glass comes back as.
 */
public final class Showcase implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		// Only a picture comes of this, so without -Ppictures its world is not built at all.
		if (!Pictures.wanted()) return;
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			TestServerContext server = world.getServer();
			TestServerConnection connection = world.getConnection();
			connection.waitForChunksRender();
			server.waitFor(s -> PandoricalApi.isAvailable(connection.getServerPlayer()));

			// No chat line, notice badge or crosshair over the glass, and the light held.
			Pictures.stage(context, server, Pictures.MORNING);

			BlockPos origin = server.computeOnServer(s -> connection.getServerPlayer().blockPosition());
			int x = origin.getX();
			int y = origin.getY() + 20;
			int z = origin.getZ();

			// A floor and a backdrop in the air, clear of whatever terrain the seed put here.
			fill(server, x - 12, y - 1, z - 14, x + 12, y - 1, z + 2, "minecraft:smooth_stone");
			fill(server, x - 12, y, z - 14, x + 12, y + 6, z - 14, "minecraft:bricks");
			fill(server, x - 8, y, z - 12, x - 6, y + 2, z - 12, "minecraft:oak_log");

			// Left to right: clear glass, a stained wall, a window of panes, and the cracked kinds.
			fill(server, x - 10, y, z - 8, x - 7, y + 3, z - 8, "minecraft:glass");
			fill(server, x - 5, y, z - 8, x - 3, y + 2, z - 8, "minecraft:light_blue_stained_glass");
			fill(server, x - 5, y + 3, z - 8, x - 3, y + 3, z - 8, "minecraft:tinted_glass");
			fill(server, x - 1, y, z - 8, x + 3, y + 3, z - 8, "minecraft:glass_pane[east=true,west=true]");
			server.runCommand("setblock %d %d %d minecraft:glass_pane[east=true]".formatted(x - 1, y + 4, z - 8));
			fill(server, x + 5, y, z - 8, x + 6, y + 1, z - 8, "better-glass-justfatlard:cracked_glass");
			fill(server, x + 8, y, z - 8, x + 10, y + 2, z - 8, "better-glass-justfatlard:cracked_glass_pane[east=true,west=true]");
			fill(server, x + 5, y + 2, z - 8, x + 6, y + 3, z - 8, "minecraft:red_stained_glass_pane[east=true,west=true]");
			// A pane run that turns a corner and ends against a wall.
			fill(server, x - 10, y, z - 5, x - 10, y + 1, z - 3, "minecraft:glass_pane[north=true,south=true]");
			fill(server, x - 11, y, z - 6, x - 11, y + 1, z - 6, "minecraft:stone_bricks");

			look(server, x + 0.5, y + 1.5, z + 1.5, x + 0.5, y + 1.5, z - 8.0);
			Pictures.shoot(context, connection, "glass-front");
		}
	}

	private static void fill(TestServerContext server, int x1, int y1, int z1, int x2, int y2, int z2, String block) {
		server.runCommand("fill %d %d %d %d %d %d %s".formatted(x1, y1, z1, x2, y2, z2, block));
	}

	/**
	 * Stand the camera at one place and point it at another. The camera's y is the feet, so it
	 * looks from 1.62 above where it stands.
	 */
	private static void look(TestServerContext server, double x, double y, double z,
			double atX, double atY, double atZ) {
		double dx = atX - x;
		double dy = atY - (y + 1.62);
		double dz = atZ - z;
		double yaw = -Math.toDegrees(Math.atan2(dx, dz));
		double pitch = -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
		server.runCommand("tp @a %.2f %.2f %.2f %.1f %.1f".formatted(x, y, z, yaw, pitch));
	}
}
