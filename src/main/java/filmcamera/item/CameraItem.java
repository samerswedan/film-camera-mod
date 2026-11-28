package filmcamera.item;

import java.util.Optional;
import java.util.function.Consumer;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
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
import filmcamera.registry.ModComponents;
import filmcamera.registry.ModItems;

/**
 * The camera. Film is loaded bundle-style: click a fresh roll onto the camera in the inventory.
 * Right-click the camera in its slot with an empty cursor to take the roll out.
 */
public class CameraItem extends Item {
	public CameraItem(Item.Properties properties) {
		super(properties);
	}

	public static Optional<FilmRollContents> loadedFilm(ItemStack camera) {
		return Optional.ofNullable(camera.get(ModComponents.LOADED_FILM));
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
				return false;
			}
			carried.set(out);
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
			builder.accept(Component.translatable("filmcamera.tooltip.how_to_load").withStyle(ChatFormatting.DARK_GRAY));
			return;
		}
		FilmRollContents f = film.get();
		builder.accept(Component.translatable("filmcamera.film_type." + f.type().serializedName()).withStyle(ChatFormatting.GRAY));
		builder.accept(Component.translatable("filmcamera.tooltip.shots_left", f.shotsLeft(), f.capacity()).withStyle(ChatFormatting.GRAY));
	}
}
