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
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

import filmcamera.FilmCamera;
import filmcamera.camera.CameraSlot;
import filmcamera.camera.CameraSlots;
import filmcamera.film.FilmRollContents;
import filmcamera.flash.AttachedFlash;
import filmcamera.flash.FlashCharge;
import filmcamera.registry.ModComponents;
import filmcamera.registry.ModItems;
import filmcamera.registry.ModSounds;

/**
 * The camera. It loads like a bundle: click a fresh roll, a flash or glowstone dust onto it (or it onto them) in an
 * inventory. Scrolling over it highlights a slot, and a right-click with an empty cursor takes out the highlighted
 * slot; with nothing highlighted, only a fresh or finished roll, or else the flash, comes out, never a partly shot roll.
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

	/** The highlighted slot, but only if it holds something: a stale highlight on an emptied slot counts as none. */
	public static Optional<CameraSlot> highlight(ItemStack camera) {
		Optional<CameraSlot> highlighted = CameraSlot.byId(camera.getOrDefault(ModComponents.CAMERA_HIGHLIGHT, -1));
		if (highlighted.isEmpty()) {
			return Optional.empty();
		}
		CameraSlot slot = highlighted.get();
		boolean filled = slot == CameraSlot.FILM ? loadedFilm(camera).isPresent() : flash(camera).isPresent();
		return filled ? Optional.of(slot) : Optional.empty();
	}

	public static void setHighlight(ItemStack camera, Optional<CameraSlot> slot) {
		if (slot.isPresent()) {
			camera.set(ModComponents.CAMERA_HIGHLIGHT, slot.get().id());
		} else {
			camera.remove(ModComponents.CAMERA_HIGHLIGHT);
		}
	}

	/** Whether the camera answers a click with {@code other}: film at any stage, a flash or glowstone dust. */
	public static boolean isCameraRelated(ItemStack other) {
		return other.getItem() instanceof FilmRollItem || other.getItem() instanceof FlashItem || other.is(Items.GLOWSTONE_DUST);
	}

	/** What {@link #insert} took. */
	public enum Insert { FILM, FLASH, DUST, REFUSED }

	/** Takes {@code other} into the camera if it fits, shrinking it by what was taken. */
	public static Insert insert(ItemStack camera, ItemStack other) {
		if (other.getItem() instanceof FlashItem) {
			return fitFlash(camera, other) ? Insert.FLASH : Insert.REFUSED;
		}
		if (other.is(Items.GLOWSTONE_DUST)) {
			return chargeFlash(camera, other) ? Insert.DUST : Insert.REFUSED;
		}
		int before = other.getCount();
		loadFilm(camera, other);
		return other.getCount() != before ? Insert.FILM : Insert.REFUSED;
	}

	/**
	 * Takes out what a right-click with an empty cursor takes (see {@link CameraSlots#toTake}) and clears the highlight.
	 * Returns {@link ItemStack#EMPTY} if nothing comes out.
	 */
	public static ItemStack takeOut(ItemStack camera) {
		Optional<CameraSlot> slot = CameraSlots.toTake(highlight(camera), CameraSlots.roll(loadedFilm(camera)), flash(camera).isPresent());
		setHighlight(camera, Optional.empty());
		if (slot.isEmpty()) {
			return ItemStack.EMPTY;
		}
		return slot.get() == CameraSlot.FILM ? unloadFilm(camera) : removeFlash(camera);
	}

	@Override
	public boolean overrideOtherStackedOnMe(ItemStack self, ItemStack other, Slot slot, ClickAction action, Player player, SlotAccess carried) {
		if (action == ClickAction.PRIMARY && other.isEmpty()) {
			setHighlight(self, Optional.empty());
			return false;
		}
		if (action == ClickAction.PRIMARY && isCameraRelated(other)) {
			Insert result = slot.allowModification(player) ? insert(self, other) : Insert.REFUSED;
			play(player, insertSound(result));
			carried.set(other);
			return true;
		}
		if (action == ClickAction.SECONDARY && other.isEmpty()) {
			if (!slot.allowModification(player)) {
				play(player, ModSounds.REFUSE);
				return true;
			}
			boolean hadFilm = loadedFilm(self).isPresent();
			ItemStack out = takeOut(self);
			if (out.isEmpty()) {
				play(player, ModSounds.REFUSE);
			} else {
				play(player, hadFilm && loadedFilm(self).isEmpty() ? ModSounds.UNLOAD_FILM : ModSounds.REMOVE_FLASH);
				carried.set(out);
			}
			return true;
		}
		return false;
	}

	@Override
	public boolean overrideStackedOnOther(ItemStack self, Slot slot, ClickAction action, Player player) {
		ItemStack other = slot.getItem();
		if (action != ClickAction.PRIMARY || !isCameraRelated(other)) {
			return false;
		}
		Insert result = slot.allowModification(player) ? insert(self, other) : Insert.REFUSED;
		if (result != Insert.REFUSED) {
			slot.setChanged();
		}
		play(player, insertSound(result));
		return true;
	}

	private static SoundEvent insertSound(Insert result) {
		return switch (result) {
			case FILM -> ModSounds.LOAD_FILM;
			case FLASH -> ModSounds.ATTACH_FLASH;
			case DUST -> ModSounds.CHARGE_FLASH;
			case REFUSED -> ModSounds.REFUSE;
		};
	}

	/**
	 * Plays a loading sound to the player, as the bundle plays its own. The Brownie's back door, a real recording, varies
	 * its pitch only a little (±5 %), so it still sounds like the same camera; the bundle stand-ins vary as vanilla's do.
	 */
	static void play(Player player, SoundEvent sound) {
		boolean recorded = sound == ModSounds.LOAD_FILM || sound == ModSounds.UNLOAD_FILM;
		float spread = recorded ? 0.1F : 0.4F;
		player.playSound(sound, 0.8F, 1.0F - spread / 2 + player.level().getRandom().nextFloat() * spread);
	}

	@Override
	public Optional<TooltipComponent> getTooltipImage(ItemStack stack) {
		return Optional.of(new CameraTooltip(loadedFilm(stack), flash(stack), highlight(stack)));
	}

	/** The slots show what is inside (see {@link CameraTooltip}); these lines add only the flash's setting and warnings. */
	@Override
	@SuppressWarnings("deprecation")
	public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
		// The flash's on/off setting isn't listed: the viewfinder's lamp shows it.
		flash(stack).ifPresent(flash -> {
			if (FlashCharge.canTakeDust(flash.charges())) {
				builder.accept(Component.translatable("filmcamera.tooltip.uses_glowstone").withStyle(ChatFormatting.GRAY));
			}
		});
		if (highlight(stack).equals(Optional.of(CameraSlot.FILM)) && CameraSlots.roll(loadedFilm(stack)) == CameraSlots.Roll.STARTED) {
			builder.accept(Component.translatable("filmcamera.tooltip.opening_exposes").withStyle(ChatFormatting.RED));
		}
	}
}
