package com.actionflow;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.ItemStack;

// NOTA: los imports de Player Animation Library (PAL) salen de su documentacion.
// Si alguno falla al compilar, el nombre de la clase es correcto: solo cambia el paquete.
import com.zigythebird.playeranim.api.PlayerAnimationAccess;
import com.zigythebird.playeranim.api.PlayerAnimationFactory;
import com.zigythebird.playeranim.animation.PlayerAnimationController;
import com.zigythebird.playeranimcore.enums.PlayState;
import com.zigythebird.playeranimcore.api.firstPerson.FirstPersonMode;
import com.zigythebird.playeranimcore.api.firstPerson.FirstPersonConfiguration;
import com.zigythebird.playeranimcore.animation.layered.modifier.FirstPersonOffsetModifier;

public class ActionFlowClient implements ClientModInitializer {

    public static final String MOD_ID = "actionflow";

    // Dos capas por jugador: una para combate (prioridad alta) y otra para movimiento (baja).
    public static final Identifier COMBAT_LAYER =
            Identifier.fromNamespaceAndPath(MOD_ID, "combat_layer");
    public static final Identifier MOVE_LAYER =
            Identifier.fromNamespaceAndPath(MOD_ID, "move_layer");

    // Cadenas de combo: cada golpe seguido dentro de COMBO_WINDOW ticks avanza al siguiente.
    private static final String[] SWORD_CHAIN = {"slash_right", "slash_left", "spin_slash"};
    private static final String[] AXE_CHAIN = {"overhead_smash"};
    private static final String[] FIST_CHAIN = {"punch_right", "punch_left"};
    private static final int COMBO_WINDOW = 20; // 20 ticks = 1 segundo

    // Estado de movimiento
    private static final String MOVE_NONE = "none";
    private static final String MOVE_SPRINT = "sprint_lean";
    private static final String MOVE_FALL = "fall_pose";

    // Datos por jugador (se guardan por UUID).
    private final Map<UUID, Boolean> wasSwinging = new HashMap<>();
    private final Map<UUID, Long> lastAttackTick = new HashMap<>();
    private final Map<UUID, Integer> comboIndex = new HashMap<>();
    private final Map<UUID, String> currentMove = new HashMap<>();

    private static int debugCount = 0;

    // Mensajes de diagnostico en latest.log (solo los primeros 25, para no llenar el log).
    static void debug(String msg) {
        if (debugCount++ < 25) {
            System.out.println("[ActionFlow] " + msg);
        }
    }

    @Override
    public void onInitializeClient() {
        registerCombatLayer();
        registerMoveLayer();
        ClientTickEvents.END_CLIENT_TICK.register(client -> onClientTick(client));
        debug("Mod iniciado: capas de combate y movimiento registradas.");
    }

    // ---------------------------------------------------------------
    // Registro de capas
    // ---------------------------------------------------------------

    private void registerCombatLayer() {
        PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(COMBAT_LAYER, 1500, avatar -> {
            // El manejador siempre devuelve STOP: solo reproducimos animaciones
            // disparadas a mano con triggerAnimation().
            PlayerAnimationController controller = new PlayerAnimationController(
                    avatar,
                    (ctrl, state, animSetter) -> PlayState.STOP);

            // --- PRIMERA PERSONA ---
            // THIRD_PERSON_MODEL dibuja partes del modelo de tercera persona en primera persona.
            controller.setFirstPersonMode(FirstPersonMode.THIRD_PERSON_MODEL);
            controller.setFirstPersonConfiguration(
                    new FirstPersonConfiguration()
                            .setShowRightArm(true)
                            .setShowLeftArm(true)
                            .setShowRightItem(true)
                            .setShowLeftItem(true));
            // Los brazos siguen a la camara para que no queden fuera de pantalla,
            // y el modificador los sube un poco para que se vean.
            controller.setFirstPersonFollowsCamera(true);
            controller.addModifierLast(new FirstPersonOffsetModifier());
            return controller;
        });
    }

    private void registerMoveLayer() {
        PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(MOVE_LAYER, 10, avatar -> {
            PlayerAnimationController controller = new PlayerAnimationController(
                    avatar,
                    (ctrl, state, animSetter) -> PlayState.STOP);
            return controller;
        });
    }

    // ---------------------------------------------------------------
    // Tick del cliente: recorre a todos los jugadores que ves
    // ---------------------------------------------------------------

    private void onClientTick(Minecraft client) {
        if (client.level == null) {
            wasSwinging.clear();
            lastAttackTick.clear();
            comboIndex.clear();
            currentMove.clear();
            return;
        }

        long now = client.level.getGameTime();

        for (AbstractClientPlayer player : client.level.players()) {
            handleCombat(player, now);
            handleMovement(player);
        }
    }

    // ---------------------------------------------------------------
    // Combate
    // ---------------------------------------------------------------

    private void handleCombat(AbstractClientPlayer player, long now) {
        UUID id = player.getUUID();

        // getAttackAnim devuelve 0 si no esta golpeando y un valor > 0 durante el golpe.
        boolean swingingNow = SwingCompat.entitySwing(player, 1.0F) > 0.0F;
        boolean swingingBefore = wasSwinging.getOrDefault(id, false);
        wasSwinging.put(id, swingingNow);

        // Solo reaccionamos en el instante en que EMPIEZA el golpe.
        if (!swingingNow || swingingBefore) {
            return;
        }

        String[] chain = chooseChain(player);
        if (chain == null) {
            return; // herramienta (pico, pala...): se queda la animacion normal
        }

        int combo = nextComboIndex(id, now, chain.length);

        PlayerAnimationController controller = (PlayerAnimationController)
                PlayerAnimationAccess.getPlayerAnimationLayer(player, COMBAT_LAYER);
        if (controller == null) {
            debug("ERROR: no hay capa de combate para " + player.getName().getString()
                    + " (PAL no creo el controlador).");
            return;
        }
        debug("Golpe detectado -> animacion " + MOD_ID + ":" + chain[combo]);
        controller.triggerAnimation(Identifier.fromNamespaceAndPath(MOD_ID, chain[combo]));
    }

    // Elige la cadena de animaciones segun lo que tenga el jugador en la mano.
    private String[] chooseChain(AbstractClientPlayer player) {
        ItemStack stack = player.getMainHandItem();

        if (stack.is(ItemTags.SWORDS)) {
            return SWORD_CHAIN;
        }
        if (stack.is(ItemTags.AXES)) {
            return AXE_CHAIN;
        }
        if (stack.isEmpty()) {
            return FIST_CHAIN;
        }
        return null;
    }

    // Si el golpe anterior fue hace poco, avanza el combo; si no, vuelve al primero.
    private int nextComboIndex(UUID id, long now, int chainLength) {
        Long last = lastAttackTick.get(id);
        int combo = 0;

        if (last != null && (now - last) <= COMBO_WINDOW) {
            combo = (comboIndex.getOrDefault(id, 0) + 1) % chainLength;
        }

        lastAttackTick.put(id, now);
        comboIndex.put(id, combo);
        return combo;
    }

    // ---------------------------------------------------------------
    // Movimiento: correr inclinado y caida con brazos arriba
    // ---------------------------------------------------------------

    private void handleMovement(AbstractClientPlayer player) {
        UUID id = player.getUUID();

        String wanted = MOVE_NONE;
        if (player.isFallFlying() || player.isSwimming()) {
            wanted = MOVE_NONE;
        } else if (!player.onGround() && player.getDeltaMovement().y < -0.6) {
            wanted = MOVE_FALL;
        } else if (player.isSprinting() && player.onGround()) {
            wanted = MOVE_SPRINT;
        }

        String before = currentMove.getOrDefault(id, MOVE_NONE);
        if (wanted.equals(before)) {
            return; // nada cambio
        }
        currentMove.put(id, wanted);

        PlayerAnimationController controller = (PlayerAnimationController)
                PlayerAnimationAccess.getPlayerAnimationLayer(player, MOVE_LAYER);
        if (controller == null) {
            debug("ERROR: no hay capa de movimiento (PAL no creo el controlador).");
            return;
        }
        debug("Movimiento -> " + wanted);

        if (wanted.equals(MOVE_NONE)) {
            controller.stop();
        } else {
            controller.triggerAnimation(Identifier.fromNamespaceAndPath(MOD_ID, wanted));
        }
    }
}
