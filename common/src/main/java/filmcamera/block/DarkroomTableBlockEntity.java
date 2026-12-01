package filmcamera.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.network.chat.Component;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import filmcamera.print.DarkroomMenu;
import filmcamera.print.PrintService;
import filmcamera.registry.ModBlockEntities;

/** Holds the darkroom table's film and paper and which frame is selected (plus any print the old screen left behind). */
public class DarkroomTableBlockEntity extends BaseContainerBlockEntity {
	/** Where the old darkroom screen left finished prints; emptied into the player's inventory when the table is opened. */
	public static final int LEGACY_PRINT_SLOT = 2;
	private NonNullList<ItemStack> items = NonNullList.withSize(3, ItemStack.EMPTY);
	private int selectedFrame;

	private final ContainerData data = new ContainerData() {
		@Override
		public int get(int index) {
			return selectedFrame;
		}

		@Override
		public void set(int index, int value) {
			selectedFrame = value;
			setChanged();
		}

		@Override
		public int getCount() {
			return 1;
		}
	};

	public DarkroomTableBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.DARKROOM_TABLE, pos, state);
	}

	@Override
	protected Component getDefaultName() {
		return Component.translatable("block.filmcamera.darkroom_table");
	}

	@Override
	protected NonNullList<ItemStack> getItems() {
		return items;
	}

	@Override
	protected void setItems(NonNullList<ItemStack> items) {
		this.items = items;
	}

	@Override
	public int getContainerSize() {
		return 3;
	}

	@Override
	public void setItem(int slot, ItemStack stack) {
		super.setItem(slot, stack);
		if (slot == DarkroomMenu.FILM_SLOT) {
			int frames = PrintService.frameCount(stack);
			if (selectedFrame >= frames) {
				selectedFrame = 0;
			}
		}
	}

	@Override
	public boolean canPlaceItem(int slot, ItemStack stack) {
		return switch (slot) {
			case DarkroomMenu.FILM_SLOT -> PrintService.frameCount(stack) > 0;
			case DarkroomMenu.PAPER_SLOT -> stack.is(Items.PAPER);
			default -> false;
		};
	}

	@Override
	protected AbstractContainerMenu createMenu(int containerId, Inventory inventory) {
		return new DarkroomMenu(containerId, inventory, this, data);
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		items = NonNullList.withSize(getContainerSize(), ItemStack.EMPTY);
		ContainerHelper.loadAllItems(input, items);
		selectedFrame = Math.max(0, input.getIntOr("selected_frame", 0));
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		ContainerHelper.saveAllItems(output, items);
		output.putInt("selected_frame", selectedFrame);
	}
}
