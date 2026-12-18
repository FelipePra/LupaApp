---
name: Lupa
description: Búsqueda nativa flotante con cristal suave, en español.
colors:
  accent-light: "#191919"
  accent-dark: "#FAFAFA"
  surface-light: "#F5F5F5"
  surface-dark: "#242424"
  text-light: "#191919"
  text-dark: "#FAFAFA"
  muted-light: "#353535"
  muted-dark: "#E0E0E0"
  container-light: "#10000000"
  container-dark: "#18FFFFFF"
  icon-background: "#0B1410"
  icon-magnifier: "#A8F06A"
typography:
  search:
    fontFamily: "sans-serif"
    fontSize: "19sp"
    fontWeight: 400
    letterSpacing: "-0.015em"
  result:
    fontFamily: "sans-serif-medium"
    fontSize: "16sp"
    fontWeight: 500
  action:
    fontFamily: "sans-serif-medium"
    fontSize: "14sp"
    fontWeight: 500
  supporting:
    fontFamily: "sans"
    fontSize: "13sp"
  result-detail:
    fontFamily: "sans"
    fontSize: "12sp"
rounded:
  panel: "32dp"
  action: "18dp"
  icon-touch: "24dp"
  result-touch: "22dp"
  result-icon: "14dp"
spacing:
  panel-inset: "8dp"
  screen-margin: "16dp"
  system-top-gap: "20dp"
  action-gap: "8dp"
  result-text-gap: "16dp"
components:
  search-panel:
    rounded: "{rounded.panel}"
    padding: "8dp"
    width: "600dp maximum"
  search-bar:
    height: "64dp"
    typography: "{typography.search}"
  icon-button:
    size: "48dp"
    rounded: "{rounded.icon-touch}"
  action-light:
    backgroundColor: "{colors.container-light}"
    textColor: "{colors.accent-light}"
    rounded: "{rounded.action}"
    height: "48dp"
    padding: "0 16dp"
    typography: "{typography.action}"
  action-dark:
    backgroundColor: "{colors.container-dark}"
    textColor: "{colors.accent-dark}"
    rounded: "{rounded.action}"
    height: "48dp"
    padding: "0 16dp"
    typography: "{typography.action}"
  result-row:
    padding: "10dp 12dp"
    typography: "{typography.result}"
  settings-dialog:
    rounded: "{rounded.panel}"
---

# Design System: Lupa

## Overview

**Creative North Star: "Cristal suave de búsqueda"**

Una cápsula nativa flota sobre la pantalla anterior. El cristal blanco frío o grafito, los controles neutros y la tipografía del sistema acompañan una única acción inicial: Buscar. La dirección integra el cristal suave solicitado de HyperOS 4 y conserva la sencillez anterior.

La apertura muestra únicamente la lupa y el campo vacío, con el teclado oculto. Los resultados y las acciones externas aparecen al escribir. El icono de aplicación conserva el fondo casi negro y la lupa verde elegidos por el usuario; esa paleta identifica el lanzador y se mantiene independiente de los controles neutros.

**Key Characteristics:**
- Cristal suave con alternativa casi opaca.
- Una única acción inicial y altura según el contenido.
- Controles nativos, texto escalable y temas del sistema.
- Icono adaptativo verde sobre fondo casi negro.

## Colors

### Primary
Color neutro de acción: accent-light y accent-dark para lupa, botones y símbolos locales. Los pares light/dark siguen el modo Android; no hay selector propio.

### Neutral
surface-light y surface-dark son superficies sólidas, incluido Ajustes; text-light y text-dark son texto principal; muted-light y muted-dark son pistas y detalles; container-light y container-dark son fondos de botones e iconos. icon-background e icon-magnifier se reservan al vector adaptativo del lanzador.

El cristal usa un degradado diagonal con alfa, documentado en el sidecar. Los colores sólidos de superficie no describen ese degradado.

## Typography

Fuente del sistema: sans-serif para Buscar, sans-serif-medium para resultados y acciones, sans para texto auxiliar. Todas las medidas son sp y respetan la escala Android. Buscar usa 19sp, los nombres 16sp, acciones 14sp, estados y explicaciones 13sp, subtítulos 12sp. La frase introductoria de Ajustes usa 18sp. No se fuerza altura de línea propia. Los nombres admiten dos líneas y los subtítulos una, con elipsis final.

## Layout

Cápsula inicial de 64dp, relleno de 8dp, controles de 48dp y márgenes laterales de 16dp. Esta medida reemplaza la barra anterior de 56dp. Ancho máximo 600dp; separación superior de 20dp después del inset del sistema. Altura máxima 560dp, limitada por el espacio disponible sobre teclado y barras del sistema.

Al escribir aparecen dos acciones del mismo ancho y 48dp de alto, separadas 8dp. Hasta cinco resultados en altura antes del desplazamiento: filas de mínimo 72dp, icono de 40dp y separación de texto de 16dp. El estado sin resultados reserva 44dp. Revisar escalas de texto grandes al modificar esta geometría.

## Elevation & Depth

Elevación nativa del panel de 18dp; Android dibuja la sombra. En Android 12 o posterior se solicita desenfoque detrás de ventana de 20dp si el sistema lo permite, con oscurecimiento de 0.02. Sin desenfoque se usa material casi opaco y oscurecimiento de 0.10. Un listener actualiza la alternativa cuando cambia la disponibilidad del sistema.

Entrada de 240ms con DecelerateInterpolator(2), desde -10dp y alfa 0.55 hasta posición y opacidad finales. Se omite si ValueAnimator.areAnimatorsEnabled() es falso. RippleDrawable usa blanco con alfa 0x24 en oscuro y negro con alfa 0x18 en claro.

## Shapes

Radio principal de 32dp en panel y Ajustes. Botones de 18dp; controles de icono de 24dp; selector de fila de 22dp; fondos de iconos locales de 14dp. Panel recortado al contorno, sin bordes decorativos.

## Components

**Barra.** Sin título, pestañas, contador ni apps iniciales. Tocar Buscar o la lupa abre el teclado. Mantener pulsada la lupa abre Ajustes; su descripción accesible explica ambas acciones. Borrar aparece con consulta y tiene descripción propia. Tocar fuera cierra la búsqueda.

**Acciones externas.** Internet y YouTube aparecen con consulta, separadas de resultados locales. Envían la consulta solo al pulsar su bot?n. Iconos lineales, caja normal y ripple nativo.

**Resultados.** Filas nativas sin divisores con icono, nombre y tipo. Los iconos decorativos carecen de descripción duplicada. Apps conservan sus iconos reales; contactos y archivos usan símbolos vectoriales. Selector ripple redondeado.

**Estados.** Una consulta sin coincidencias muestra «Sin resultados en el teléfono» junto a acciones externas. La pantalla vacía no añade sugerencias ni mensajes. Ajustes explica permisos y estados parciales o fallidos del índice, sin éxito ficticio.

**Ajustes.** Diálogo nativo desplazable de fondo sólido y radio principal. Botones de mínimo 48dp, explicaciones y acción Cerrar. Los controles de diálogo siguen el tema Android instalado.

## Do's and Don'ts

### Do:
- **Do** conservar la apertura mínima con teclado oculto y cápsula de 64dp.
- **Do** mantener controles táctiles de al menos 48dp y texto en sp.
- **Do** respetar insets, teclado, tema y desactivación de animaciones del sistema.
- **Do** conservar el icono adaptativo verde sobre fondo casi negro.
- **Do** mantener el material casi opaco cuando Android no permite desenfoque.

### Don't:
- **Don't** añadir título, pestañas, contador o resultados antes de escribir.
- **Don't** enviar consultas externas sin pulsar Internet o YouTube.
- **Don't** simular permisos concedidos ni índices completos tras un fallo.
- **Don't** sustituir los símbolos nativos por recursos raster sin una necesidad nueva.

<!-- Alcance: implementación 1.2 instalada en Xiaomi HyperOS 4 / Android 17. Capturas válidas revisadas: resultados en ambos temas, texto grande, teclado y Ajustes. Se recapturaron vacío claro, sin resultados claro y vacío oscuro tras desbloquear el dispositivo; veredicto final SHIP tras revisar las capturas corregidas. La revisión final aprobó las capturas corregidas de los estados indicados. Sin generación de imágenes ni nuevos raster de producción. Detector web omitido por ser Android nativo. -->

## Revisión de cristal 1.2

Petición del usuario: eliminar el azul y aumentar la transparencia. Cristal neutro con alfa de 60–70% cuando el desenfoque está disponible; botones de 6% negro en claro y 9% blanco en oscuro, sin elevación propia ni tinte del tema. El fondo permanece visible a través del panel y de las acciones. Lupa y acciones usan el color del texto. Internet usa una brújula lineal en lugar del globo. La alternativa sin desenfoque mantiene opacidad alta para legibilidad.

## Contactos unificados 1.3

Cada contacto de Android aparece una vez. Si tiene una acción de WhatsApp sincronizada, la fila muestra «Contacto · WhatsApp» y al pulsarla abre un selector nativo con «Contacto» y «WhatsApp». La unión usa CONTACT_ID, conserva personas distintas que compartan nombre y no abre un chat hasta que el usuario elige esa opción. El selector usa superficie neutra y radio de 32dp.
