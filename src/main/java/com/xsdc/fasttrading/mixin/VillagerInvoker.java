package com.xsdc.fasttrading.mixin;

import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(Villager.class)
public interface VillagerInvoker {
	@Invoker("updateSpecialPrices")
	void fasttrading$updateSpecialPrices(Player player);
}
