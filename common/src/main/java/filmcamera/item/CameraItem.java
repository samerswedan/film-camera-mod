package filmcamera.item;

import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Supplier;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

import filmcamera.FilmCamera;
import filmcamera.film.FilmRollContents;
import filmcamera.flash.AttachedFlash;
import filmcamera.registry.ModComponents;
import filmcamera.registry.ModItems;
import filmcamera.registry.ModSounds;

/**
 * The camera. Film is loaded bundle-style: click a fresh roll onto the camera in the inventory. A flash is fitted the
 * same way, and glowstone dust clicked onto a camera with a flash charges it. Right-click the camera in its slot with
 * an empty cursor to take the roll out; with no roll in, the same click takes the flash off.
 */
public class CameraItem extends Item {
	private final Supplier<SoundEvent> shutter;
	private final Supplier<SoundEvent> advance;

	public CameraItem(Item.Properties properties) {
		this(properties, () -> ModSounds.SHUTTER, () -> ModSounds.ADVANCE);
	}

	/** A camera with its own shutter and film-advance sounds (read when they play, so after registration). */
	public CameraItem(Item.Properties properties, Supplier<SoundEvent> shutter, Supplier<SoundEvent> advance) {
		super(properties);
		this.shutter = shutter;
		this.advance = advance;
	}

	/** The film-advance sound of the camera in {@code stack}, or the usual one if it isn't a camera. */
	public static SoundEvent advanceSound(ItemStack stack) {
		return stack.getItem() instanceof CameraItem camera ? camera.advance.get() : ModSounds.ADVANCE;
	}

	/** The shutter sound of the camera in {@code stack}, or the usual one if it isn't a camera. */
	public static SoundEvent shutterSound(ItemStack stack) {
		return stack.getItem() instanceof CameraItem camera ? camera.shutter.get() : ModSounds.SHUTTER;
	}

	public static Optional<FilmRollContents> loadedFilm(ItemStack camera) {
		return Optional.ofNullable(camera.get(ModComponents.LOADED_FILM));
	}

	public static Optional<AttachedFlash> flash(ItemStack camera) {
		return Optional.ofNullable(camera.get(ModComponents.FLASH));
	}

	/**
	 * Fits a flash to a camera that has none, moving the flash's charge into the camera.
	 *
	 * @return true if it was fitted (the caller then empties the flash stack)
	 */
	public static boolean fitFlash(ItemStack camera, ItemStack flash) {
		if (flash(camera).isPresent() || !(flash.getItem() instanceof FlashItem) || flash.isEmpty()) {
			return false;
		}
		camera.set(ModComponents.FLASH, AttachedFlash.fitted(FlashItem.charges(flash)));
		flash.shrink(1);
		return true;
	}

	/** Takes the flash off, as a flash item holding its charge, or {@link ItemStack#EMPTY} if none was fitted. */
	public static ItemStack removeFlash(ItemStack camera) {
		Optional<AttachedFlash> flash = flash(camera);
		if (flash.isEmpty()) {
			return ItemStack.EMPTY;
		}
		camera.remove(ModComponents.FLASH);
		ItemStack out = new ItemStack(ModItems.FLASH);
		out.set(ModComponents.FLASH_CHARGE, flash.get().charges());
		return out;
	}

	/** Charges the fitted flash from {@code dust}. Returns false if there is no flash or no room. */
	public static boolean chargeFlash(ItemStack camera, ItemStack dust) {
		Optional<AttachedFlash> flash = flash(camera);
		if (flash.isEmpty()) {
			return false;
		}
		int charged = FlashItem.charge(flash.get().charges(), dust);
		if (charged < 0) {
			return false;
		}
		camera.set(ModComponents.FLASH, flash.get().withCharges(charged));
		return true;
	}

	/**
	 * Loads one fresh roll from {@code rolls} into an empty camera.
	 *
	 * @return what is left of {@code rolls} (unchanged if nothing was loaded)
	 */
	public static ItemStack loadFilm(ItemStack camera, ItemStack rolls) {
		if (loadedFilm(camera).isPresent()) {
			return rolls;
		}
		if (!(rolls.getItem() instanceof FilmRollItem roll) || roll.stage() != FilmRollItem.Stage.FRESH || rolls.isEmpty()) {
			return rolls;
		}
		camera.set(ModComponents.LOADED_FILM, FilmRollContents.empty(roll.type(), FilmCamera.config().shotsPerRoll));
		rolls.shrink(1);
		return rolls;
	}

	/**
	 * Takes the roll out of the camera: an exposed roll if anything was shot, a fresh roll if not,
	 * or {@link ItemStack#EMPTY} if the camera was empty.
	 */
	public static ItemStack unloadFilm(ItemStack camera) {
		Optional<FilmRollContents> film = loadedFilm(camera);
		if (film.isEmpty()) {
			return ItemStack.EMPTY;
		}
		camera.remove(ModComponents.LOADED_FILM);
		FilmRollContents contents = film.get();
		if (contents.isEmpty()) {
			return new ItemStack(ModItems.freshRoll(contents.type()));
		}
		ItemStack exposed = new ItemStack(ModItems.exposedRoll(contents.type()));
		exposed.set(ModComponents.FILM_ROLL, contents);
		return exposed;
	}

	@Override
	public boolean overrideOtherStackedOnMe(ItemStack self, ItemStack other, Slot slot, ClickAction action, Player player, SlotAccess carried) {
		if (action == ClickAction.SECONDARY && other.isEmpty()) {
			ItemStack out = unloadFilm(self);
			if (out.isEmpty()) {
				out = removeFlash(self);
			}
			if (out.isEmpty()) {
				return false;
			}
			carried.set(out);
			return true;
		}
		if (action == ClickAction.PRIMARY && other.getItem() instanceof FlashItem) {
			if (!fitFlash(self, other)) {
				return false;
			}
			carried.set(other);
			return true;
		}
		if (action == ClickAction.PRIMARY && chargeFlash(self, other)) {
			carried.set(other);
			return true;
		}
		if (action == ClickAction.PRIMARY && other.getItem() instanceof FilmRollItem) {
			int before = other.getCount();
			ItemStack left = loadFilm(self, other);
			if (left.getCount() == before) {
				return false;
			}
			carried.set(left);
			return true;
		}
		return false;
	}

	@Override
	@SuppressWarnings("deprecation")
	public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
		Optional<FilmRollContents> film = loadedFilm(stack);
		if (film.isEmpty()) {
			builder.accept(Component.translatable("filmcamera.tooltip.no_film").withStyle(ChatFormatting.GRAY));
		} else {
			FilmRollContents f = film.get();
			builder.accept(Component.translatable("filmcamera.film_type." + f.type().serializedName()).withStyle(ChatFormatting.GRAY));
			builder.accept(Component.translatable("filmcamera.tooltip.shots_left", f.shotsLeft(), f.capacity()).withStyle(ChatFormatting.GRAY));
		}
		flash(stack).ifPresent(flash -> builder.accept(Component.translatable("filmcamera.tooltip.camera_flash",
			Component.translatable("filmcamera.flash_mode." + flash.mode().serializedName()), flash.charges(), filmcamera.flash.FlashCharge.MAX)
			.withStyle(ChatFormatting.GRAY)));
	}
}
