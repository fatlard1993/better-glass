package justfatlard.better_glass.gametest;

import justfatlard.better_glass.Main;
import justfatlard.pandorical.gametest.CreativePlacing;
import justfatlard.pandorical.gametest.Smoke;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Items;

/**
 * Cracked glass and its pane sit straight after vanilla's glass and glass pane in Colored Blocks,
 * and the glass shard after the glass bottle in Ingredients.
 */
public final class CreativeTabPlacing implements FabricClientGameTest {
	private static final String MOD_ID = "better-glass-justfatlard";

	@Override
	public void runTest(ClientGameTestContext context) {
		Smoke.run(context, MOD_ID, session -> CreativePlacing.check(session, MOD_ID)
			.after(CreativeModeTabs.COLORED_BLOCKS, Items.GLASS, Main.CRACKED_GLASS)
			.after(CreativeModeTabs.COLORED_BLOCKS, Items.GLASS_PANE, Main.CRACKED_GLASS_PANE)
			.after(CreativeModeTabs.INGREDIENTS, Items.GLASS_BOTTLE, Main.GLASS_SHARD)
			.verify());
		System.out.println("[better-glass test] PASSED CreativeTabPlacing");
	}
}
