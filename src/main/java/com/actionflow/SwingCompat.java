package com.actionflow;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * Lee el progreso del golpe sin depender de nombres que cambian entre versiones
 * de Minecraft. Prueba varios nombres posibles y usa el primero que exista.
 */
public final class SwingCompat {

    private static final String[] STATE_FIELDS = {
            "attackTime", "handSwingProgress", "swingProgress", "attackAnim"};
    private static final String[] ENTITY_METHODS = {
            "getAttackAnim", "getSwingProgress", "getAttackAnimation"};
    private static final String[] ENTITY_FIELDS = {
            "attackAnim", "swingProgress"};

    private static boolean stateResolved;
    private static Field stateField;

    private static boolean entityResolved;
    private static Method entityMethod;
    private static Field entityFloatField;
    private static Field entitySwingingField;

    private SwingCompat() {}

    /** Progreso del golpe (0 = sin golpear) a partir del render state de un mob. */
    public static float stateSwing(Object state) {
        if (!stateResolved) {
            stateResolved = true;
            stateField = findField(state.getClass(), STATE_FIELDS, float.class);
            ActionFlowClient.debug("Lectura del golpe de mobs: campo=" + stateField);
            if (stateField == null) {
                System.err.println("[ActionFlow] No encontre el campo de golpe en "
                        + state.getClass().getName() + ": los mobs no se animaran.");
            }
        }
        if (stateField == null) {
            return 0.0F;
        }
        try {
            return stateField.getFloat(state);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return 0.0F;
        }
    }

    /** Progreso del golpe de una entidad (0 = sin golpear). */
    public static float entitySwing(Object entity, float partialTick) {
        if (!entityResolved) {
            entityResolved = true;
            Class<?> c = entity.getClass();
            entityMethod = findMethod(c, ENTITY_METHODS);
            if (entityMethod == null) {
                entityFloatField = findField(c, ENTITY_FIELDS, float.class);
            }
            if (entityMethod == null && entityFloatField == null) {
                entitySwingingField = findField(c, new String[]{"swinging"}, boolean.class);
            }
            ActionFlowClient.debug("Lectura del golpe del jugador: metodo=" + entityMethod
                    + ", campo float=" + entityFloatField + ", campo swinging=" + entitySwingingField);
            if (entityMethod == null && entityFloatField == null && entitySwingingField == null) {
                System.err.println("[ActionFlow] No encontre como leer el golpe del jugador: "
                        + "no habra animaciones de combate.");
            }
        }
        try {
            if (entityMethod != null) {
                return (Float) entityMethod.invoke(entity, partialTick);
            }
            if (entityFloatField != null) {
                return entityFloatField.getFloat(entity);
            }
            if (entitySwingingField != null) {
                return entitySwingingField.getBoolean(entity) ? 1.0F : 0.0F;
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            // se ignora: devolvemos 0
        }
        return 0.0F;
    }

    private static Field findField(Class<?> start, String[] names, Class<?> type) {
        for (Class<?> c = start; c != null && c != Object.class; c = c.getSuperclass()) {
            for (String n : names) {
                try {
                    Field f = c.getDeclaredField(n);
                    if (f.getType() == type) {
                        f.setAccessible(true);
                        return f;
                    }
                } catch (NoSuchFieldException | RuntimeException e) {
                    // probar el siguiente nombre
                }
            }
        }
        return null;
    }

    private static Method findMethod(Class<?> start, String[] names) {
        for (Class<?> c = start; c != null && c != Object.class; c = c.getSuperclass()) {
            for (String n : names) {
                try {
                    Method m = c.getDeclaredMethod(n, float.class);
                    if (m.getReturnType() == float.class) {
                        m.setAccessible(true);
                        return m;
                    }
                } catch (NoSuchMethodException | RuntimeException e) {
                    // probar el siguiente nombre
                }
            }
        }
        return null;
    }
}
