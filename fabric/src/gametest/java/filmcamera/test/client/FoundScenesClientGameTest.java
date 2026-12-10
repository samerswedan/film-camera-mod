package filmcamera.test.client;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;

import com.mojang.datafixers.util.Pair;

import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.BuiltinStructures;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.structures.MineshaftPieces;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

import filmcamera.FilmCamera;
import filmcamera.client.camera.CameraInput;
import filmcamera.film.FilmLook;
import filmcamera.film.FilmRollContents;
import filmcamera.film.FilmType;
import filmcamera.found.FoundPhotos;
import filmcamera.photo.PhotoStore;
import filmcamera.photo.ServerPhotos;
import filmcamera.registry.ModComponents;
import filmcamera.registry.ModItems;

/**
 * Shoots the found photos' raw pictures with the mod's own camera, only when asked:
 * {@code ./gradlew :fabric:runClientGameTest -PclientTests=FoundScenes -PshootFoundScenes=shoot}. With
 * {@code =survey} it takes a plain screenshot from each camera spot instead, to frame the scenes quickly; with
 * {@code =shoot:explorer_5,explorer_6} only those scenes are taken. Each scene is set up in a seeded world: at the
 * real structure (ancient city, trail ruins, desert pyramid, mineshaft) or on a cleared site built from vanilla's own
 * structure templates. Developed shots go to {@code tools/textures/found_shots/<name>.png}; found_photos.py ages them.
 *
 * Scenes run in this order because the ancient city's explorer shots need it as it is, before the ancient shots
 * clean it up.
 */
public class FoundScenesClientGameTest implements FabricClientGameTest {
	static final String SEED = "found photographs";
	static final Path SHOTS = Path.of(System.getProperty("filmcamera.foundShots", "found_shots"));

	/** Where the camera stands and looks. Yaw 0 looks south (+z), 90 west, 180 north, -90 east. */
	record Pose(double x, double y, double z, float yaw, float pitch) {
		String tp() {
			return "tp @a " + x + " " + y + " " + z + " " + yaw + " " + pitch;
		}
	}

	/** Sets a scene up on the server and gives the camera's pose. */
	interface Setup extends Function<Scenes, Pose> {
	}

	record Scene(String name, Setup setup, int focalNotches) {
	}

	@Override
	public void runTest(ClientGameTestContext ctx) {
		String mode = System.getProperty("filmcamera.shootFoundScenes", "");
		if (!ClientTests.selected(this) || mode.isEmpty()) {
			return;
		}
		boolean survey = mode.startsWith("survey");
		List<String> only = mode.contains(":") ? Arrays.asList(mode.substring(mode.indexOf(':') + 1).split(",")) : List.of();
		try (TestSingleplayerContext sp = ctx.worldBuilder()
			.setUseConsistentSettings(false)
			.adjustSettings(s -> {
				s.setGameMode(WorldCreationUiState.SelectedGameMode.CREATIVE);
				s.setSeed(SEED);
				s.setGenerateStructures(true);
			})
			.create()) {
			TestServerContext server = sp.getServer();
			for (String command : List.of("gamerule send_command_feedback false", "gamerule advance_time false",
				"gamerule advance_weather false", "weather clear", "gamerule spawn_mobs false", "gamerule spawn_monsters false",
				"gamerule spawn_wardens false", "gamerule max_block_modifications 4000000", "gamerule show_advancement_messages false")) {
				server.runCommand(command);
			}
			ctx.runOnClient(mc -> mc.options.gamma().set(0.5));
			List<String> report = new ArrayList<>();
			for (Scene scene : SCENES) {
				if (!only.isEmpty() && !only.contains(scene.name())) {
					continue;
				}
				// The scene needs its chunks: go there first (the setup says where), then set it up.
				Pose pose = server.computeOnServer(s -> scene.setup().apply(new Scenes(s, sp, true)));
				server.runCommand(pose.tp());
				sp.getConnection().waitForChunksRender();
				ctx.waitTicks(20);
				pose = server.computeOnServer(s -> scene.setup().apply(new Scenes(s, sp, false)));
				server.runCommand(pose.tp());
				sp.getConnection().waitForChunksRender();
				ctx.waitTicks(40);
				report.add(scene.name() + ": " + pose);
				if (survey) {
					ctx.takeScreenshot("scene_" + scene.name());
				} else {
					shoot(ctx, server, scene);
				}
			}
			write(SHOTS.resolve(survey ? "survey.txt" : "shots.txt"), String.join("\n", report) + "\n");
			FilmCamera.LOGGER.info("Found scenes:\n{}", String.join("\n", report));
		}
	}

	private static void shoot(ClientGameTestContext ctx, TestServerContext server, Scene scene) {
		FoundPhotos.Photo photo = FoundPhotos.byId(FoundPhotos.id(scene.name())).orElseThrow();
		server.runOnServer(s -> {
			ItemStack camera = new ItemStack(ModItems.CAMERA);
			camera.set(ModComponents.LOADED_FILM, FilmRollContents.empty(photo.type(), 16));
			ServerPlayer player = s.getPlayerList().getPlayers().getFirst();
			player.getInventory().setSelectedSlot(0);
			player.setItemInHand(InteractionHand.MAIN_HAND, camera);
		});
		ctx.waitTicks(5);
		ctx.getInput().holdKey(o -> o.keyUse);
		ctx.waitFor(mc -> CameraInput.STATE.isFullyRaised(CameraInput.now()), 100);
		for (int i = 0; i < scene.focalNotches(); i++) {
			ctx.getInput().scroll(1);
		}
		ctx.waitTicks(10);
		ctx.getInput().pressKey(o -> o.keyAttack);
		ctx.waitTicks(40);
		ctx.getInput().releaseKey(o -> o.keyUse);
		ctx.waitTicks(10);
		server.runOnServer(s -> {
			ServerPlayer player = s.getPlayerList().getPlayers().getFirst();
			List<UUID> frames = player.getMainHandItem().get(ModComponents.LOADED_FILM).frames();
			if (frames.isEmpty()) {
				throw new AssertionError(scene.name() + ": the camera took no shot");
			}
			UUID frame = frames.getLast();
			PhotoStore store = ServerPhotos.get(s);
			store.develop(frame, FilmLook.forType(photo.type()));
			byte[] png = store.developedPng(frame).orElseThrow(() -> new AssertionError(scene.name() + ": not developed"));
			try {
				Files.createDirectories(SHOTS);
				Files.write(SHOTS.resolve(scene.name() + ".png"), png);
			} catch (IOException e) {
				throw new UncheckedIOException(e);
			}
			player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
		});
	}

	private static void write(Path file, String text) {
		try {
			Files.createDirectories(file.getParent());
			Files.writeString(file, text);
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	/** Helpers a scene's setup uses, on the server thread. In the first (scouting) pass setups only say where. */
	static final class Scenes {
		final MinecraftServer server;
		final ServerLevel level;
		final boolean scouting;

		Scenes(MinecraftServer server, TestSingleplayerContext sp, boolean scouting) {
			this.server = server;
			this.level = server.overworld();
			this.scouting = scouting;
		}

		void run(String... commands) {
			if (scouting) {
				return;
			}
			for (String command : commands) {
				FilmCamera.LOGGER.info("Scene command: {}", command);
				server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), command);
			}
		}

		/** Runs commands with ~ relative to (x, y, z). */
		void at(BlockPos pos, String... commands) {
			for (String command : commands) {
				run("execute positioned " + pos.getX() + " " + pos.getY() + " " + pos.getZ() + " run " + command);
			}
		}

		StructureStart structure(ResourceKey<Structure> key) {
			Holder<Structure> holder = level.registryAccess().lookupOrThrow(Registries.STRUCTURE).getOrThrow(key);
			Pair<BlockPos, Holder<Structure>> found = level.getChunkSource().getGenerator()
				.findNearestMapStructure(level, HolderSet.direct(holder), BlockPos.ZERO, 100, false);
			if (found == null) {
				throw new AssertionError("no " + key.identifier() + " near spawn");
			}
			BlockPos start = found.getFirst();
			level.getChunk(start);
			for (int y = level.getMinY(); y < level.getMaxY(); y += 4) {
				StructureStart s = level.structureManager().getStructureAt(start.atY(y), holder.value());
				if (s.isValid()) {
					return s;
				}
			}
			throw new AssertionError(key.identifier() + " has no start at " + start);
		}

		BlockPos biome(ResourceKey<Biome> key) {
			Pair<BlockPos, Holder<Biome>> found = level.findClosestBiome3d(b -> b.is(key), BlockPos.ZERO.atY(64), 6400, 32, 64);
			if (found == null) {
				throw new AssertionError("no " + key.identifier() + " near spawn");
			}
			return found.getFirst();
		}

		/** The ground's height (the first air above it) at x, z; the chunk is loaded if needed. */
		int ground(int x, int z) {
			level.getChunk(new BlockPos(x, 0, z));
			return level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
		}

		/** The first air above a floor at x, z, searching up then down from y (out of rock, down to the floor). */
		BlockPos floor(int x, int y, int z) {
			level.getChunk(new BlockPos(x, 0, z));
			BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(x, y, z);
			while (!level.getBlockState(pos).isAir() && pos.getY() < level.getMaxY()) {
				pos.move(0, 1, 0);
			}
			while (level.getBlockState(pos.below()).isAir() && pos.getY() > level.getMinY()) {
				pos.move(0, -1, 0);
			}
			return pos.immutable();
		}

		Vec3i templateSize(String template) {
			return server.getStructureTemplateManager().get(Identifier.withDefaultNamespace(template)).orElseThrow().getSize();
		}

		/** A spot in the nearest plains, {@code dx}, {@code dz} blocks from where they were found: flat ground for a site. */
		BlockPos plains(int dx, int dz) {
			BlockPos found = biome(Biomes.PLAINS);
			return new BlockPos(found.getX() + dx, 0, found.getZ() + dz);
		}

		/**
		 * Clears a square site {@code radius} blocks round (x, z) down to one level, floored with {@code floor}, and
		 * gives the floor's top: the first air.
		 */
		BlockPos site(int x, int z, int radius, String floor) {
			int y = ground(x, z);
			run("fill " + (x - radius) + " " + y + " " + (z - radius) + " " + (x + radius) + " " + (y + 40) + " " + (z + radius) + " air",
				"fill " + (x - radius) + " " + (y - 4) + " " + (z - radius) + " " + (x + radius) + " " + (y - 1) + " " + (z + radius) + " " + floor);
			return new BlockPos(x, y, z);
		}

		/** Summons a mob that stays put, facing {@code yaw}. */
		void still(BlockPos pos, String entity, float yaw, String extra) {
			run("summon " + entity + " " + (pos.getX() + 0.5) + " " + pos.getY() + " " + (pos.getZ() + 0.5)
				+ " {NoAI:1b,Silent:1b,PersistenceRequired:1b,Invulnerable:1b,Rotation:[" + yaw + "f,0f]" + extra + "}");
		}

		/** The dark figure: empty netherite armour standing on its own, a tall dark shape with no face. */
		void figure(BlockPos pos, float yaw) {
			run("summon armor_stand " + (pos.getX() + 0.5) + " " + pos.getY() + " " + (pos.getZ() + 0.5)
				+ " {Invisible:1b,NoBasePlate:1b,Invulnerable:1b,Rotation:[" + yaw + "f,0f],equipment:{"
				+ "head:{id:\"netherite_helmet\"},chest:{id:\"netherite_chestplate\"},"
				+ "legs:{id:\"netherite_leggings\"},feet:{id:\"netherite_boots\"}}}");
		}

		List<StructurePiece> pieces(StructureStart start, Class<?> type) {
			return start.getPieces().stream().filter(type::isInstance).toList();
		}
	}

	/** Standing with feet at {@code feet}, looking at the point {@code at}. */
	static Pose lookAt(double x, double y, double z, double ax, double ay, double az) {
		double dx = ax - x;
		double dz = az - z;
		double dy = ay - (y + 1.62);
		float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
		float pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
		return new Pose(x, y, z, yaw, pitch);
	}

	static Pose lookAt(BlockPos feet, BlockPos at) {
		return lookAt(feet.getX() + 0.5, feet.getY(), feet.getZ() + 0.5, at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5);
	}

	/** A street in the middle of the ancient city: the camera's spot for every scene there. */
	private static BlockPos cityStreet(Scenes s) {
		BoundingBox city = s.structure(BuiltinStructures.ANCIENT_CITY).getBoundingBox();
		return s.floor((city.minX() + city.maxX()) / 2, (city.minY() + city.maxY()) / 2, (city.minZ() + city.maxZ()) / 2);
	}

	/**
	 * The ancient city as its builders had it: the sculk gone, the figure and the explorer's lanterns gone, and the
	 * streets lit. Running it again changes nothing.
	 */
	private static BlockPos restoreCity(Scenes s) {
		BlockPos p = cityStreet(s);
		String box = (p.getX() - 70) + " " + (p.getY() - 20) + " " + (p.getZ() - 70) + " " + (p.getX() + 70) + " " + (p.getY() + 25) + " " + (p.getZ() + 70);
		s.run("kill @e[type=armor_stand]",
			"fill " + box + " deepslate_tiles replace sculk",
			"fill " + box + " air replace sculk_vein",
			"fill " + box + " air replace sculk_sensor",
			"fill " + box + " air replace sculk_shrieker",
			"fill " + box + " air replace soul_lantern",
			"fill " + box + " chiseled_deepslate replace sculk_catalyst",
			"fill " + box + " light[level=12] replace air");
		return p;
	}

	/** {@code ahead} blocks north of the street spot, on the floor there. */
	private static BlockPos up(Scenes s, BlockPos from, int ahead) {
		return s.floor(from.getX(), from.getY() + 2, from.getZ() - ahead);
	}

	private static BlockPos centre(BoundingBox box) {
		return new BlockPos((box.minX() + box.maxX()) / 2, box.minY(), (box.minZ() + box.maxZ()) / 2);
	}

	/** The n-th long straight corridor of the nearest mineshaft (longest first). */
	private static BoundingBox corridor(Scenes s, int n) {
		List<BoundingBox> corridors = new ArrayList<>(s.pieces(s.structure(BuiltinStructures.MINESHAFT), MineshaftPieces.MineShaftCorridor.class)
			.stream().map(StructurePiece::getBoundingBox).toList());
		corridors.sort((a, b) -> Integer.compare(Math.max(b.getXSpan(), b.getZSpan()), Math.max(a.getXSpan(), a.getZSpan())));
		return corridors.get(n);
	}

	/** Standing at one end of a corridor, looking down its length. */
	private static Pose downCorridor(BoundingBox box) {
		boolean alongX = box.getXSpan() > box.getZSpan();
		double y = box.minY() + 0.0;
		if (alongX) {
			return new Pose(box.minX() + 1.5, y, (box.minZ() + box.maxZ()) / 2 + 0.5, -90, 5);
		}
		return new Pose((box.minX() + box.maxX()) / 2 + 0.5, y, box.minZ() + 1.5, 0, 5);
	}

	private static final String SCULK = "minecraft:sculk";

	private static final List<Scene> SCENES = List.of(
		// --- The explorer's last photos, in the ancient city as it is ---
		new Scene("explorer_6", s -> {
			BlockPos p = cityStreet(s);
			s.at(p, "fill ~-3 ~-1 ~-12 ~3 ~-1 ~-1 " + SCULK + " replace #minecraft:sculk_replaceable",
				"fill ~-2 ~-1 ~-12 ~2 ~-1 ~-1 " + SCULK, "fill ~-1 ~ ~-6 ~1 ~ ~-3 sculk_vein replace air",
				"setblock ~2 ~ ~-1 soul_lantern", "setblock ~-2 ~ ~-3 soul_lantern", "setblock ~1 ~ ~-7 soul_lantern",
				"setblock ~-3 ~ ~-10 soul_lantern");
			return new Pose(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, 180, 32);
		}, 0),
		new Scene("explorer_7", s -> {
			BlockPos p = cityStreet(s);
			BlockPos far = p.offset(1, 0, -13);
			s.at(far, "setblock ~ ~-1 ~ deepslate_tiles", "setblock ~ ~ ~ air", "setblock ~ ~1 ~ air", "setblock ~-1 ~ ~1 soul_lantern");
			s.figure(far, 0);
			s.at(far, "setblock ~2 ~ ~1 soul_lantern");
			s.at(p, "setblock ~2 ~ ~-2 soul_lantern", "setblock ~-2 ~ ~-8 soul_lantern", "setblock ~2 ~ ~-15 soul_lantern");
			return new Pose(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, 180, -2);
		}, 2),
		new Scene("explorer_8", s -> {
			BlockPos p = cityStreet(s).offset(0, 0, -1);
			s.run("kill @e[type=armor_stand]");
			BlockPos near = p.offset(0, 0, -2);
			s.at(near, "setblock ~ ~-1 ~ deepslate_tiles", "setblock ~ ~ ~ air", "setblock ~ ~1 ~ air", "setblock ~2 ~ ~1 soul_lantern");
			s.figure(near, 0);
			return new Pose(p.getX() + 0.9, p.getY() + 0.2, p.getZ() + 0.5, 168, -8);
		}, 0),
		new Scene("explorer_5", s -> {
			BoundingBox box = corridor(s, 1);
			Pose pose = downCorridor(box);
			BlockPos p = BlockPos.containing(pose.x(), pose.y(), pose.z());
			boolean alongX = box.getXSpan() > box.getZSpan();
			s.at(p, "setblock ~ ~ ~ air", "setblock " + (alongX ? "~1 ~ ~1" : "~1 ~ ~1") + " lantern");
			s.figure(alongX ? p.offset(11, 0, 0) : p.offset(0, 0, 11), alongX ? 90 : 180);
			return pose;
		}, 1),
		new Scene("explorer_1", s -> {
			BoundingBox box = corridor(s, 0);
			Pose pose = downCorridor(box);
			BlockPos p = BlockPos.containing(pose.x(), pose.y(), pose.z());
			boolean alongX = box.getXSpan() > box.getZSpan();
			BlockPos cart = alongX ? p.offset(4, 0, 0) : p.offset(0, 0, 4);
			s.at(cart, "setblock ~ ~ ~ rail", "summon minecart ~0.5 ~ ~0.5", "setblock ~ ~2 ~ lantern[hanging=true]");
			s.at(p, "setblock " + (alongX ? "~2 ~ ~1" : "~1 ~ ~2") + " lantern");
			return pose;
		}, 0),
		// --- The explorer's early photos ---
		new Scene("explorer_2", s -> {
			BlockPos at = s.plains(-90, 0);
			BlockPos site = s.site(at.getX(), at.getZ(), 30, "sand");
			s.at(site, "fill ~-30 ~-1 ~10 ~30 ~-1 ~30 water", "fill ~-30 ~-2 ~16 ~30 ~-2 ~30 water");
			Vec3i size = s.templateSize("shipwreck/with_mast_degraded");
			BlockPos corner = site.offset(-size.getX() / 2, -2, -size.getZ() / 2);
			s.run("place template minecraft:shipwreck/with_mast_degraded " + corner.getX() + " " + corner.getY() + " " + corner.getZ(),
				"time set 12350");
			BlockPos ship = site.offset(0, 3, 0);
			return lookAt(site.offset(16, 0, -14), ship);
		}, 0),
		new Scene("explorer_3", s -> {
			BlockPos at = s.plains(0, 0);
			BlockPos site = s.site(at.getX(), at.getZ(), 22, "grass_block");
			s.run("place template minecraft:ruined_portal/portal_6 " + (site.getX() - 4) + " " + (site.getY() - 1) + " " + (site.getZ() - 4),
				"time set 4000");
			return lookAt(site.offset(3, 0, -13), site.offset(0, 3, 0));
		}, 0),
		new Scene("explorer_4", s -> {
			StructureStart ruins = s.structure(BuiltinStructures.TRAIL_RUINS);
			BoundingBox box = ruins.getBoundingBox();
			BlockPos c = centre(box);
			int top = s.ground(c.getX(), c.getZ());
			// A dig: the earth over the ruins taken away in a pit, the walls left standing in it.
			String pit = (c.getX() - 9) + " " + (top - 9) + " " + (c.getZ() - 9) + " " + (c.getX() + 9) + " " + (top + 10) + " " + (c.getZ() + 9);
			for (String earth : List.of("#minecraft:dirt", "gravel", "suspicious_gravel", "#minecraft:logs", "#minecraft:leaves",
				"short_grass", "tall_grass", "fern", "large_fern", "sweet_berry_bush", "#minecraft:flowers", "stone", "andesite", "granite", "diorite")) {
				s.run("fill " + pit + " air replace " + earth);
			}
			s.run("time set 11500");
			BlockPos camp = s.floor(c.getX() + 11, top + 4, c.getZ() + 11);
			s.at(camp, "setblock ~ ~ ~ campfire[lit=false]", "setblock ~-1 ~ ~3 lantern", "setblock ~2 ~ ~ barrel[facing=up]");
			return lookAt(camp.offset(1, 1, 1), new BlockPos(c.getX(), top - 7, c.getZ()));
		}, 0),
		// --- The ancient photos: the builders' world whole ---
		new Scene("ancient_1", s -> {
			BlockPos p = restoreCity(s);
			return new Pose(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, 180, -4);
		}, 1),
		new Scene("ancient_2", s -> {
			BlockPos p = restoreCity(s);
			for (int i = 0; i < 7; i++) {
				BlockPos at = p.offset((i % 3) - 1, 0, -5 - i * 2);
				s.at(at, "setblock ~ ~ ~ air", "setblock ~ ~1 ~ air");
				s.still(at, "villager", 180 + (i - 3) * 25, ",VillagerData:{profession:\"minecraft:cleric\"}");
			}
			return new Pose(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, 180, 2);
		}, 0),
		new Scene("ancient_3", s -> {
			BlockPos at = s.plains(80, 0);
			BlockPos site = s.site(at.getX(), at.getZ(), 28, "grass_block");
			Vec3i size = s.templateSize("trail_ruins/tower/tower_1");
			s.run("place template minecraft:trail_ruins/tower/tower_1 " + (site.getX() - size.getX() / 2) + " " + site.getY() + " " + (site.getZ() - size.getZ() / 2),
				"time set 2000");
			for (int i = 0; i < 4; i++) {
				s.still(site.offset(i * 3 - 5, 0, -size.getZ() / 2 - 3), "villager", i * 50, ",VillagerData:{profession:\"minecraft:farmer\"}");
			}
			return new Pose(site.getX() + 0.5, site.getY() + 2, site.getZ() - size.getZ() / 2 - 16.5, 0, -6);
		}, 0),
		new Scene("ancient_4", s -> {
			BoundingBox box = s.structure(BuiltinStructures.DESERT_PYRAMID).getBoundingBox();
			BlockPos c = centre(box);
			// The pyramid's front, with the sand before it levelled: a square the builders kept clear.
			int y = s.ground(c.getX(), box.minZ() - 1);
			s.run("fill " + (box.minX() - 14) + " " + y + " " + (box.minZ() - 36) + " " + (box.maxX() + 14) + " " + (y + 30) + " " + (box.minZ() - 1) + " air",
				"fill " + (box.minX() - 14) + " " + (y - 3) + " " + (box.minZ() - 36) + " " + (box.maxX() + 14) + " " + (y - 1) + " " + (box.minZ() - 1) + " sandstone",
				"fill " + (box.minX() - 14) + " " + (y - 1) + " " + (box.minZ() - 36) + " " + (box.maxX() + 14) + " " + (y - 1) + " " + (box.minZ() - 1) + " smooth_sandstone",
				"time set 3000");
			for (int i = 0; i < 5; i++) {
				s.still(new BlockPos(c.getX() + i * 3 - 6, y, box.minZ() - 4 - (i % 2) * 2), "villager", 180 + (i - 2) * 30,
					",VillagerData:{profession:\"minecraft:mason\",type:\"minecraft:desert\"}");
			}
			return lookAt(new BlockPos(c.getX() + 7, y, box.minZ() - 30), new BlockPos(c.getX(), y + 6, c.getZ()));
		}, 0),
		new Scene("ancient_5", s -> {
			BlockPos at = s.plains(0, 80);
			BlockPos site = s.site(at.getX(), at.getZ(), 18, "grass_block");
			s.at(site, "fill ~-2 ~ ~ ~1 ~4 ~ obsidian", "fill ~-1 ~1 ~ ~0 ~3 ~ nether_portal[axis=x]",
				"fill ~-8 ~ ~-8 ~8 ~ ~-2 poppy replace air", "fill ~-8 ~ ~-6 ~8 ~ ~-4 dandelion replace poppy",
				"fill ~-8 ~ ~-1 ~-4 ~ ~3 oxeye_daisy replace air", "fill ~4 ~ ~-1 ~8 ~ ~3 azure_bluet replace air",
				"time set 5000");
			return new Pose(site.getX() + 0.5, site.getY() + 1, site.getZ() - 11.5, 0, -6);
		}, 0),
		new Scene("ancient_6", s -> {
			BlockPos at = s.plains(80, 80);
			BlockPos site = s.site(at.getX(), at.getZ(), 30, "grass_block");
			s.at(site, "fill ~-3 ~ ~-3 ~3 ~14 ~3 deepslate_bricks", "fill ~-2 ~ ~-2 ~2 ~14 ~2 air",
				"fill ~-3 ~10 ~-3 ~3 ~14 ~-3 air", "fill ~-4 ~ ~-5 ~4 ~16 ~-5 scaffolding",
				"fill ~-1 ~ ~-3 ~1 ~2 ~-3 air", "setblock ~5 ~ ~-6 stonecutter", "fill ~-7 ~ ~-7 ~-5 ~1 ~-6 polished_deepslate",
				"time set 7000");
			for (int i = 0; i < 4; i++) {
				s.still(site.offset(i * 3 - 5, i == 2 ? 6 : 0, -7), "villager", 180 + i * 20, ",VillagerData:{profession:\"minecraft:mason\"}");
			}
			return new Pose(site.getX() + 0.5, site.getY() + 3, site.getZ() - 22.5, 0, -10);
		}, 0));
}
