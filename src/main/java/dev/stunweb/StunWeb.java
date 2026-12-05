package dev.stunweb;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.glfw.GLFW;

import java.util.function.Predicate;

public class StunWeb implements ClientModInitializer {
    // Ticks between steps (20 ticks = 1 second). Raise if the server drops actions.
    private static final int DELAY = 1;

    private KeyBinding key;
    private LivingEntity target;
    private int step = 0;
    private int wait = 0;
    private int originalSlot;
    private int webSlot;

    @Override
    public void onInitializeClient() {
        KeyBinding.Category category = KeyBinding.Category.create(Identifier.of("stunweb", "main"));
        key = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.stunweb.run", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_R, category));
        ClientTickEvents.END_CLIENT_TICK.register(this::tick);
    }

    private void tick(MinecraftClient client) {
        boolean pressed = false;
        while (key.wasPressed()) pressed = true;

        if (client.player == null || client.world == null || client.interactionManager == null) {
            step = 0;
            target = null;
            return;
        }

        if (step == 0) {
            if (pressed && client.currentScreen == null) start(client);
            return;
        }

        if (wait > 0) {
            wait--;
            return;
        }

        if (step == 1) {
            if (client.currentScreen == null && target.isAlive()) placeWeb(client);
            step = 2;
            wait = DELAY;
        } else {
            client.player.getInventory().setSelectedSlot(originalSlot);
            step = 0;
            target = null;
        }
    }

    private void start(MinecraftClient client) {
        if (!(client.crosshairTarget instanceof EntityHitResult hit)
                || !(hit.getEntity() instanceof LivingEntity living)) return;

        int axeSlot = findHotbar(client, stack -> stack.isIn(ItemTags.AXES));
        webSlot = findHotbar(client, stack -> stack.isOf(Items.COBWEB));
        if (axeSlot < 0 || webSlot < 0) return;

        target = living;
        originalSlot = client.player.getInventory().getSelectedSlot();

        client.player.getInventory().setSelectedSlot(axeSlot);
        client.interactionManager.attackEntity(client.player, target);
        client.player.swingHand(Hand.MAIN_HAND);

        step = 1;
        wait = DELAY;
    }

    private void placeWeb(MinecraftClient client) {
        BlockPos feet = target.getBlockPos();
        BlockPos below = feet.down();

        // Needs an empty space at their feet and a block underneath to click on.
        if (!client.world.getBlockState(feet).isReplaceable()
                || client.world.getBlockState(below).isReplaceable()) return;

        Vec3d point = Vec3d.ofCenter(below).add(0, 0.5, 0);
        if (client.player.getEyePos().distanceTo(point) > client.player.getBlockInteractionRange()) return;

        client.player.getInventory().setSelectedSlot(webSlot);
        BlockHitResult place = new BlockHitResult(point, Direction.UP, below, false);
        if (client.interactionManager.interactBlock(client.player, Hand.MAIN_HAND, place).isAccepted()) {
            client.player.swingHand(Hand.MAIN_HAND);
        }
    }

    private int findHotbar(MinecraftClient client, Predicate<ItemStack> match) {
        for (int i = 0; i < 9; i++) {
            if (match.test(client.player.getInventory().getStack(i))) return i;
        }
        return -1;
    }
}
