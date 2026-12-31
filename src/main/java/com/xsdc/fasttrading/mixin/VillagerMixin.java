package com.xsdc.fasttrading.mixin;

import com.xsdc.fasttrading.server.FastTradingServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Villager.class)
public abstract class VillagerMixin {
	/**
	 * Uses the offers that were pinned for this level instead of rolling new
	 * ones. The vanilla method is cancelled only when such a pin exists.
	 */
	@Inject(method = "increaseMerchantCareer", at = @At("HEAD"), cancellable = true)
	private void fasttrading$usePinnedCareerOffers(ServerLevel level, CallbackInfo ci) {
		if (FastTradingServer.tryApplyPinnedLevelUp((Villager)(Object)this)) {
			ci.cancel();
		}
	}

	/**
	 * Any profession change invalidates all future offers that were pinned for
	 * the previous profession.
	 */
	@Inject(method = "setVillagerData", at = @At("HEAD"))
	private void fasttrading$onProfessionChange(VillagerData data, CallbackInfo ci) {
		Villager self = (Villager)(Object)this;
		if (!self.getVillagerData().profession().equals(data.profession())) {
			FastTradingServer.onVillagerProfessionChange(self);
		}
	}

	@Inject(method = "die", at = @At("HEAD"))
	private void fasttrading$onDeath(DamageSource source, CallbackInfo ci) {
		FastTradingServer.onVillagerRemoved((Villager)(Object)this);
	}
}
