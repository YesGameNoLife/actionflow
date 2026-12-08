# ActionFlow (Fabric, Minecraft Java 26.3)

Mod cliente con animaciones de accion, hechas con Player Animation Library (PAL).
Las animaciones son originales (carpeta `assets/actionflow/player_animations`).

## Que incluye
- **Combate (jugadores):** combos encadenados si golpeas de nuevo en menos de 1 segundo.
  - Espada: tajo derecho, tajo izquierdo, tajo giratorio.
  - Hacha: golpe por encima de la cabeza.
  - Mano vacia: punetazo derecho e izquierdo.
  - Herramientas (pico, pala...): se queda la animacion normal.
- **Movimiento:** inclinacion al correr y brazos arriba al caer rapido.
- **Primera persona:** las animaciones se ven en tu propia vista (brazos siguen a la camara).
- **Otros jugadores:** tambien los ves animados.
- **Mobs humanoides:** zombie, esqueleto, piglin y similares hacen un golpe con
  preparacion, impacto y recuperacion (mixin en `HumanoidModelMixin`).

## Compilar
GitHub Actions (`.github/workflows/build.yml`) compila el jar al subir cambios,
o en local: `gradle build` con JDK 25 y Gradle 9.6.0. Sale en `build/libs/actionflow-0.1.0.jar`.

## Instalar
Pon en la carpeta `mods` el jar de ActionFlow, Fabric API (26.3) y Player Animation Library (26.3).

## Limitaciones conocidas
- **Mobs no humanoides** (arana, creeper, lobo...) no se animan: tienen otros modelos.
- En **zombies** el codigo vanilla de los brazos corre despues y puede tapar parte del efecto.
- La **direccion de los giros** (izquierda/derecha, arriba/abajo) puede salir invertida y hay
  que ajustar los signos de `combat.json` tras probarlo en el juego.
- Golpear con la **mano vacia** un bloque o una puerta tambien dispara el punetazo.
- El codigo se escribio sin poder compilarlo localmente: pueden aparecer errores de imports
  de PAL o de Minecraft 26.3 que se corrigen con el mensaje de error.
