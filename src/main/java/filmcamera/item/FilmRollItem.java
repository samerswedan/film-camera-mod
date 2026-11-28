package filmcamera.item;

import java.util.function.Consumer;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

import filmcamera.film.FilmRollContents;
import filmcamera.film.FilmType;
import filmcamera.registry.ModComponents;

/** A roll of film at one stage: fresh (unshot), exposed (shot, not developed) or developed (a negative strip). */
public class FilmRollItem extends Item {
	public enum Stage { FRESH, EXPOSED, DEVELOPED }

	private final FilmType type;
	private final Stage stage;

	public FilmRollItem(FilmType type, Stage stage, Item.Properties properties) {
		super(properties);
		this.type = type;
		this.stage = stage;
	}

	public FilmType type() {
		return type;
	}

	public Stage stage() {
		return stage;
	}

	@Override
	@SuppressWarnings("deprecation")
	public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
		builder.accept(Component.translatable("filmcamera.film_type." + type.serializedName()).withStyle(ChatFormatting.GRAY));
		FilmRollContents film = stack.get(ModComponents.FILM_ROLL);
		if (film != null && stage != Stage.FRESH) {
			builder.accept(Component.translatable("filmcamera.tooltip.frames", film.frames().size()).withStyle(ChatFormatting.GRAY));
		}
		if (stage == Stage.EXPOSED) {
			String bath = type == FilmType.COLOR ? "filmcamera.tooltip.needs_color_bath" : "filmcamera.tooltip.needs_bw_bath";
			builder.accept(Component.translatable(bath).withStyle(ChatFormatting.DARK_GRAY));
		}
	}
}
