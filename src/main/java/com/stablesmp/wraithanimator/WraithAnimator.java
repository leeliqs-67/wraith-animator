package com.stablesmp.wraithanimator;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.item.component.SwingAnimation;

import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * /wkanim - makes any entity play vanilla animations. Everything is sent through the normal
 * entity tracking, so players do NOT need the mod installed.
 *
 *   /wkanim ping
 *   /wkanim swing <targets> [main|off]
 *   /wkanim use <targets> <ticks>      hold the item in the main hand "in use" (eat / drink / bow draw / block) for N ticks, then cancel (nothing is consumed)
 *   /wkanim stop <targets>             cancel using the item
 *   /wkanim sneak <targets> <true|false>
 *   /wkanim sprint <targets> <true|false>
 *   /wkanim jump <targets>
 *   /wkanim hurt <targets>             red hurt flash + sound
 *   /wkanim crit <targets>             crit / magic-crit particles on the target
 *   /wkanim totem <targets>            totem of undying pop animation
 */
public class WraithAnimator implements ModInitializer {
	private static final Map<UUID, Integer> USING = new HashMap<>();
	private static final Set<UUID> SNEAKING = new HashSet<>();

	@Override
	public void onInitialize() {
		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> register(dispatcher));
		ServerTickEvents.END_SERVER_TICK.register(WraithAnimator::tick);
	}

	private static void register(CommandDispatcher<CommandSourceStack> d) {
		LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("wkanim");

		root.then(Commands.literal("ping").executes(c -> 1));

		root.then(Commands.literal("swing")
			.then(Commands.argument("targets", EntityArgument.entities())
				.executes(c -> forEach(c, e -> swing(e, InteractionHand.MAIN_HAND)))
				.then(Commands.literal("main").executes(c -> forEach(c, e -> swing(e, InteractionHand.MAIN_HAND))))
				.then(Commands.literal("off").executes(c -> forEach(c, e -> swing(e, InteractionHand.OFF_HAND))))));

		root.then(Commands.literal("use")
			.then(Commands.argument("targets", EntityArgument.entities())
				.then(Commands.argument("ticks", IntegerArgumentType.integer(1, 1200))
					.executes(c -> {
						int ticks = IntegerArgumentType.getInteger(c, "ticks");
						return forEach(c, e -> use(e, ticks));
					}))));

		root.then(Commands.literal("stop")
			.then(Commands.argument("targets", EntityArgument.entities())
				.executes(c -> forEach(c, WraithAnimator::stop))));

		root.then(Commands.literal("sneak")
			.then(Commands.argument("targets", EntityArgument.entities())
				.then(Commands.argument("on", BoolArgumentType.bool())
					.executes(c -> {
						boolean on = BoolArgumentType.getBool(c, "on");
						return forEach(c, e -> sneak(e, on));
					}))));

		root.then(Commands.literal("sprint")
			.then(Commands.argument("targets", EntityArgument.entities())
				.then(Commands.argument("on", BoolArgumentType.bool())
					.executes(c -> {
						boolean on = BoolArgumentType.getBool(c, "on");
						return forEach(c, e -> { e.setSprinting(on); return true; });
					}))));

		root.then(Commands.literal("jump")
			.then(Commands.argument("targets", EntityArgument.entities())
				.executes(c -> forEach(c, WraithAnimator::jump))));

		root.then(Commands.literal("hurt")
			.then(Commands.argument("targets", EntityArgument.entities())
				.executes(c -> forEach(c, e -> status(e, (byte) 2)))));

		root.then(Commands.literal("totem")
			.then(Commands.argument("targets", EntityArgument.entities())
				.executes(c -> forEach(c, e -> status(e, (byte) 35)))));

		root.then(Commands.literal("crit")
			.then(Commands.argument("targets", EntityArgument.entities())
				.executes(c -> forEach(c, WraithAnimator::crit))));

		d.register(root);
	}

	@FunctionalInterface
	private interface Action { boolean run(Entity e); }

	private static int forEach(CommandContext<CommandSourceStack> ctx, Action a) throws CommandSyntaxException {
		Collection<? extends Entity> list = EntityArgument.getEntities(ctx, "targets");
		int n = 0;
		for (Entity e : list) if (a.run(e)) n++;
		return n;
	}

	private static boolean swing(Entity e, InteractionHand hand) {
		if (e instanceof LivingEntity le) { le.swing(hand); return true; }
        	return le.swing(hand, SwingAnimation.DEFAULT, true);
        }
        return false;
    }

	private static boolean use(Entity e, int ticks) {
		if (e instanceof LivingEntity le) {
			le.startUsingItem(InteractionHand.MAIN_HAND);
			USING.put(le.getUUID(), ticks);
			return true;
		}
		return false;
	}

	private static boolean stop(Entity e) {
		if (e instanceof LivingEntity le) {
			USING.remove(le.getUUID());
			le.stopUsingItem();
			return true;
		}
		return false;
	}

	private static boolean sneak(Entity e, boolean on) {
		e.setShiftKeyDown(on);
		if (on) { SNEAKING.add(e.getUUID()); e.setPose(Pose.CROUCHING); }
		else { SNEAKING.remove(e.getUUID()); e.setPose(Pose.STANDING); }
		return true;
	}

	private static boolean jump(Entity e) {
		if (!e.onGround()) return false;
		Vec3 m = e.getDeltaMovement();
		e.setDeltaMovement(m.x, 0.42, m.z);
		e.hurtMarked = true;
		return true;
	}

	private static boolean status(Entity e, byte id) {
		if (e.level() instanceof ServerLevel level) { level.broadcastEntityEvent(e, id); return true; }
		return false;
	}

	private static boolean crit(Entity e) {
		if (e.level() instanceof ServerLevel level) {
			level.sendParticles(ParticleTypes.CRIT, e.getX(), e.getY() + e.getBbHeight() * 0.6, e.getZ(), 14, 0.3, 0.3, 0.3, 0.4);
			level.sendParticles(ParticleTypes.ENCHANTED_HIT, e.getX(), e.getY() + e.getBbHeight() * 0.6, e.getZ(), 8, 0.3, 0.3, 0.3, 0.3);
			return true;
		}
		return false;
	}

	private static Entity find(MinecraftServer server, UUID id) {
		for (ServerLevel level : server.getAllLevels()) {
			Entity e = level.getEntity(id);
			if (e != null) return e;
		}
		return null;
	}

	private static void tick(MinecraftServer server) {
		if (!USING.isEmpty()) {
			Iterator<Map.Entry<UUID, Integer>> it = USING.entrySet().iterator();
			while (it.hasNext()) {
				Map.Entry<UUID, Integer> en = it.next();
				int left = en.getValue() - 1;
				if (left <= 0) {
					Entity e = find(server, en.getKey());
					if (e instanceof LivingEntity le) le.stopUsingItem();
					it.remove();
				} else en.setValue(left);
			}
		}
		if (!SNEAKING.isEmpty()) {
			Iterator<UUID> it = SNEAKING.iterator();
			while (it.hasNext()) {
				Entity e = find(server, it.next());
				if (e == null || !e.isAlive()) { it.remove(); continue; }
				e.setShiftKeyDown(true);
				e.setPose(Pose.CROUCHING);
			}
		}
	}
}
