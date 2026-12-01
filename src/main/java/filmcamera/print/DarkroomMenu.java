package filmcamera.print;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;

import filmcamera.FilmCamera;
import filmcamera.block.DarkroomTableBlockEntity;
import filmcamera.registry.ModMenus;

/**
 * Darkroom table, worked like vanilla's cartography table: developed film and paper go in, the selected frame's
 * print waits in the result slot, and taking it uses one paper. A frame is picked with {@code clickMenuButton(index)},
 * as the loom picks a pattern, so no custom packets are needed.
 */
public class DarkroomMenu extends AbstractContainerMenu {
	/** Indexes in both the table and the menu. */
	public static final int FILM_SLOT = 0;
	public static final int PAPER_SLOT = 1;
	/** The menu's result slot; the print in it isn't stored in the table. */
	public static final int RESULT_SLOT = 2;
	private static final int INVENTORY_START = 3;
	private static final int HOTBAR_START = INVENTORY_START + 27;

	private final Container table;
	private final ContainerData data;
	private final ResultContainer result = new ResultContainer();
	private long lastSoundTime;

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
		handBackLeftoverPrints(inventory.player);
		addSlot(new Slot(table, FILM_SLOT, 16, 20) {
			@Override
			public boolean mayPlace(ItemStack stack) {
				return PrintService.frameCount(stack) > 0;
			}

			@Override
			public net.minecraft.resources.Identifier getNoItemIcon() {
				return FilmCamera.id("container/slot/film");
			}
		});
		addSlot(new Slot(table, PAPER_SLOT, 16, 48) {
			@Override
			public boolean mayPlace(ItemStack stack) {
				return stack.is(Items.PAPER);
			}

			@Override
			public net.minecraft.resources.Identifier getNoItemIcon() {
				return FilmCamera.id("container/slot/paper");
			}
		});
		addSlot(new Slot(result, 0, 137, 69) {
			@Override
			public boolean mayPlace(ItemStack stack) {
				return false;
			}

			@Override
			public boolean mayPickup(Player player) {
				return hasItem() && table.getItem(PAPER_SLOT).is(Items.PAPER) && PrintService.frameCount(table.getItem(FILM_SLOT)) > 0;
			}

			@Override
			public void onTake(Player player, ItemStack taken) {
				table.removeItem(PAPER_SLOT, 1);
				playTakeSound();
				refreshResult();
				super.onTake(player, taken);
			}
		});
		addDataSlots(data);
		addStandardInventorySlots(inventory, 8, 108);
		refreshResult();
	}

	/** The old screen kept finished prints in the table's third slot; give any still there to whoever opens it. */
	private void handBackLeftoverPrints(Player player) {
		if (!(player instanceof ServerPlayer serverPlayer) || serverPlayer.isSpectator()) {
			return;
		}
		ItemStack leftover = table.removeItemNoUpdate(DarkroomTableBlockEntity.LEGACY_PRINT_SLOT);
		if (leftover.isEmpty()) {
			return;
		}
		table.setChanged();
		// Not Inventory.add: in creative it deletes whatever doesn't fit. This drops it at the player instead.
		serverPlayer.getInventory().placeItemBackInInventory(leftover, Prediction.SERVER_ONLY);
	}

	public int selectedFrame() {
		return data.get(0);
	}

	public ItemStack film() {
		return table.getItem(FILM_SLOT);
	}

	public ItemStack paper() {
		return table.getItem(PAPER_SLOT);
	}

	/** Selects frame {@code buttonId} of the roll. */
	@Override
	public boolean clickMenuButton(Player player, int buttonId) {
		if (buttonId < 0 || buttonId >= PrintService.frameCount(film())) {
			return false;
		}
		data.set(0, buttonId);
		refreshResult();
		return true;
	}

	@Override
	public void broadcastChanges() {
		refreshResult();
		super.broadcastChanges();
	}

	/** The result slot holds the selected frame's print while there is film and paper, and nothing otherwise. */
	private void refreshResult() {
		ItemStack print = paper().is(Items.PAPER) ? PrintService.print(film(), selectedFrame()) : ItemStack.EMPTY;
		if (!ItemStack.matches(result.getItem(0), print)) {
			result.setItem(0, print);
		}
	}

	private void playTakeSound() {
		if (table instanceof BlockEntity blockEntity && blockEntity.getLevel() != null) {
			long time = blockEntity.getLevel().getGameTime();
			if (time != lastSoundTime) {
				lastSoundTime = time;
				blockEntity.getLevel().playSound(null, blockEntity.getBlockPos(), SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT, SoundSource.BLOCKS, 1.0F, 1.0F);
			}
		}
	}

	@Override
	public boolean canTakeItemForPickAll(ItemStack carried, Slot target) {
		return target.container != result && super.canTakeItemForPickAll(carried, target);
	}

	@Override
	public ItemStack quickMoveStack(Player player, int slotIndex) {
		Slot slot = slots.get(slotIndex);
		if (!slot.hasItem() || !slot.mayPickup(player)) {
			return ItemStack.EMPTY;
		}
		ItemStack stack = slot.getItem();
		ItemStack original = stack.copy();
		int playerEnd = slots.size();
		if (slotIndex == RESULT_SLOT) {
			// Into the inventory; vanilla's quick-move loop calls this again while a print is waiting, so shift-click
			// prints until the paper runs out or the inventory is full.
			if (!moveItemStackTo(stack, INVENTORY_START, playerEnd, true)) {
				return ItemStack.EMPTY;
			}
			slot.onQuickCraft(stack, original);
		} else if (slotIndex < INVENTORY_START) {
			if (!moveItemStackTo(stack, INVENTORY_START, playerEnd, true)) {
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
		} else if (slotIndex < HOTBAR_START) {
			// Anything else goes between the inventory and the hotbar, as at vanilla's tables.
			if (!moveItemStackTo(stack, HOTBAR_START, playerEnd, false)) {
				return ItemStack.EMPTY;
			}
		} else if (!moveItemStackTo(stack, INVENTORY_START, HOTBAR_START, false)) {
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
