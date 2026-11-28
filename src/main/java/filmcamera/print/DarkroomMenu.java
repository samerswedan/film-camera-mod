package filmcamera.print;

import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import filmcamera.registry.ModMenus;

/**
 * Darkroom table screen: developed film, paper and the print output. Buttons go through vanilla's
 * {@code clickMenuButton}, so no custom packets are needed.
 */
public class DarkroomMenu extends AbstractContainerMenu {
	public static final int FILM_SLOT = 0;
	public static final int PAPER_SLOT = 1;
	public static final int OUTPUT_SLOT = 2;
	public static final int BUTTON_PREVIOUS = 0;
	public static final int BUTTON_NEXT = 1;
	public static final int BUTTON_PRINT = 2;

	private final Container table;
	private final ContainerData data;

	/** Client-side constructor. */
	public DarkroomMenu(int containerId, Inventory inventory) {
		this(containerId, inventory, new SimpleContainer(3), new SimpleContainerData(1));
	}

	public DarkroomMenu(int containerId, Inventory inventory, Container table, ContainerData data) {
		super(ModMenus.DARKROOM, containerId);
		checkContainerSize(table, 3);
		checkContainerDataCount(data, 1);
		this.table = table;
		this.data = data;
		addSlot(new Slot(table, FILM_SLOT, 17, 108) {
			@Override
			public boolean mayPlace(ItemStack stack) {
				return PrintService.frameCount(stack) > 0;
			}
		});
		addSlot(new Slot(table, PAPER_SLOT, 143, 108) {
			@Override
			public boolean mayPlace(ItemStack stack) {
				return stack.is(Items.PAPER);
			}
		});
		addSlot(new Slot(table, OUTPUT_SLOT, 143, 18) {
			@Override
			public boolean mayPlace(ItemStack stack) {
				return false;
			}
		});
		addDataSlots(data);
		addStandardInventorySlots(inventory, 8, 140);
	}

	public int selectedFrame() {
		return data.get(0);
	}

	public ItemStack film() {
		return table.getItem(FILM_SLOT);
	}

	@Override
	public boolean clickMenuButton(Player player, int buttonId) {
		int frames = PrintService.frameCount(table.getItem(FILM_SLOT));
		switch (buttonId) {
			case BUTTON_PREVIOUS, BUTTON_NEXT -> {
				if (frames == 0) {
					return false;
				}
				int step = buttonId == BUTTON_NEXT ? 1 : -1;
				data.set(0, Math.floorMod(selectedFrame() + step, frames));
				return true;
			}
			case BUTTON_PRINT -> {
				return print();
			}
			default -> {
				return false;
			}
		}
	}

	private boolean print() {
		ItemStack paper = table.getItem(PAPER_SLOT);
		if (!paper.is(Items.PAPER)) {
			return false;
		}
		ItemStack photo = PrintService.print(table.getItem(FILM_SLOT), selectedFrame());
		if (photo.isEmpty()) {
			return false;
		}
		ItemStack output = table.getItem(OUTPUT_SLOT);
		if (output.isEmpty()) {
			table.setItem(OUTPUT_SLOT, photo);
		} else if (ItemStack.isSameItemSameComponents(output, photo) && output.getCount() < output.getMaxStackSize()) {
			output.grow(1);
		} else {
			return false;
		}
		paper.shrink(1);
		table.setChanged();
		return true;
	}

	@Override
	public ItemStack quickMoveStack(Player player, int slotIndex) {
		Slot slot = slots.get(slotIndex);
		if (!slot.hasItem()) {
			return ItemStack.EMPTY;
		}
		ItemStack stack = slot.getItem();
		ItemStack original = stack.copy();
		int playerStart = 3;
		int playerEnd = slots.size();
		if (slotIndex < playerStart) {
			if (!moveItemStackTo(stack, playerStart, playerEnd, true)) {
				return ItemStack.EMPTY;
			}
		} else if (PrintService.frameCount(stack) > 0) {
			if (!moveItemStackTo(stack, FILM_SLOT, FILM_SLOT + 1, false)) {
				return ItemStack.EMPTY;
			}
		} else if (stack.is(Items.PAPER)) {
			if (!moveItemStackTo(stack, PAPER_SLOT, PAPER_SLOT + 1, false)) {
				return ItemStack.EMPTY;
			}
		} else {
			return ItemStack.EMPTY;
		}
		if (stack.isEmpty()) {
			slot.setByPlayer(ItemStack.EMPTY);
		} else {
			slot.setChanged();
		}
		if (stack.getCount() == original.getCount()) {
			return ItemStack.EMPTY;
		}
		slot.onTake(player, stack);
		return original;
	}

	@Override
	public boolean stillValid(Player player) {
		return table.stillValid(player);
	}
}
