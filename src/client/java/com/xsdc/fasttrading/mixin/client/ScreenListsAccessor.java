package com.xsdc.fasttrading.mixin.client;

import java.util.List;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.components.Updatable;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Screen.class)
public interface ScreenListsAccessor {
	@Accessor("children")
	List<GuiEventListener> fasttrading$children();

	@Accessor("renderables")
	List<Renderable> fasttrading$renderables();

	@Accessor("narratables")
	List<NarratableEntry> fasttrading$narratables();

	@Accessor("updatables")
	List<Updatable> fasttrading$updatables();
}
