# Lupa

Para trasladar el proyecto a otro equipo y continuar el trabajo, sigue [TRANSFERENCIA.md](TRANSFERENCIA.md).

Lupa 1.7 para Android 11 o posterior, preparada para el Xiaomi 15T Pro con HyperOS 4.

El botón GPT de la barra abre directamente la aplicación de ChatGPT instalada.

El micrófono de la barra abre el reconocimiento de voz del teléfono. El servicio de voz procesa el audio según su configuración y devuelve el texto a Lupa para buscar. La app no solicita permiso de micrófono directamente.

Di «Jarvis» o «Oye Jarvis» seguido de una pregunta para abrir ChatGPT, o de una orden como «abre YouTube». Para preparar un mensaje, di «Jarvis, manda un mensaje por WhatsApp a [contacto] diciendo [mensaje]». Lupa pide confirmación y abre WhatsApp con el texto listo; debes tocar Enviar en WhatsApp. El reconocimiento ocurre al pulsar el micrófono; Lupa no escucha continuamente en segundo plano.

Escribe un título como «Blue Box» o su nombre alternativo. Toca «Manga Blossom · Leer» o pulsa Buscar en el teclado si el título coincide exactamente con una sola obra del catálogo local. Lupa abre /leer/ en Manga Blossom o en el navegador si falta la aplicación web. El lector gestiona el acceso, los capítulos disponibles y el progreso.

La búsqueda al escribir usa los 55 títulos incluidos en res/raw/mangas.json. El botón Manga abre coincidencias exactas locales o consulta la primera página del catálogo general de Manga Blossom y permite elegir entre los títulos encontrados.

La versión 1.4 corrige la apertura de WhatsApp: utiliza el enlace oficial `https://wa.me/` dirigido a la aplicación, con el número internacional sincronizado. Descarta identificadores de grupos o identificadores internos que no sean teléfonos. La apertura real del chat desde el selector se comprobó en el teléfono. No se envían mensajes automáticamente.

La versión 1.3 elimina el acento azul, aumenta la transparencia del cristal y usa una brújula para Internet. Busca también contactos de WhatsApp sincronizados con la agenda de Android: escribe su nombre o «WhatsApp nombre». Cada persona aparece una sola vez; si tiene WhatsApp, al pulsarla eliges «Contacto» o «WhatsApp». Se vinculan mediante el identificador de contacto de Android, sin unir personas distintas solo porque tienen el mismo nombre. No lee conversaciones ni los contactos que WhatsApp no comparte con la agenda del sistema. Usa el permiso de contactos ya existente. Si faltan resultados, revisa la sincronización de contactos de WhatsApp y usa Actualizar resultados en Ajustes de Lupa.

La versión 1.1 incorpora un panel de cristal inspirado en HyperOS 4, desenfoque del fondo cuando Android lo permite, temas claro y oscuro, controles redondeados y una entrada animada que respeta la opción de desactivar animaciones. Si el sistema desactiva el desenfoque, el panel aumenta su opacidad para conservar la lectura. Se conserva la barra inicial sin teclado y los ajustes mediante pulsación larga en la lupa.

El respaldo anterior al cambio se conserva localmente y no forma parte del repositorio. Después de una actualización de HyperOS, comprueba que Lupa siga elegida como asistente digital si deja de abrirse con Encendido.

- Busca apps instaladas por nombre, sin distinguir mayúsculas ni tildes.
- Busca contactos por nombre después de conceder acceso desde Ajustes de Lupa.
- Busca nombres de archivos en las carpetas elegidas mediante el selector de Android. Puedes añadir varias carpetas, actualizar o retirar accesos.
- Internet abre la consulta en el navegador; YouTube abre sus resultados de búsqueda, también para nombres de canales. No adivina ni resuelve automáticamente un canal exacto.
- Puede elegirse como asistente digital para el gesto de mantener pulsado Encendido. También tiene un icono propio negro y verde.

## Uso

Abre Lupa y escribe en la barra flotante. Al abrir no hay título, pestañas ni resultados. Pulsa un resultado local para abrirlo, o Internet / YouTube para enviar la consulta a ese servicio. Mantén pulsado el icono de lupa para abrir Ajustes y activar contactos, añadir carpetas o elegir Lupa como asistente. Toca fuera del panel para cerrarlo.

Los mensajes y otros datos internos de aplicaciones no son accesibles. La búsqueda de archivos cubre nombres, no el contenido de PDF o documentos. Android impide conceder acceso a algunas raíces, como Android/data y la raíz de Descargas; elige subcarpetas. El índice se limita a 30.000 archivos y 60 segundos por actualización, y avisa cuando queda parcial.

## Privacidad

Lupa usa el permiso de Internet para consultar el catálogo al pulsar Manga. Solo se envía la consulta escrita. Al abrir una obra se usa su identificador. Internet y YouTube envían la consulta al servicio seleccionado. Apps, contactos e índice permanecen en el dispositivo.

## Compilación

Ejecuta `Preparar-herramientas.ps1` una vez y `Compilar.ps1` para generar `Lupa.apk`. Se usan JDK 17 de Microsoft y Android SDK Platform / Build Tools 35 de Google. El script compila Java, produce DEX, alinea, firma y verifica la APK sin Gradle ni dependencias externas. La clave `lupa-local.jks` permite instalar futuras actualizaciones y está guardada en la raíz de este repositorio privado para trasladar Lupa. Mantén el repositorio privado. La contraseña de compilación está en el script y no debe tratarse como una clave de publicación.

La app oficial de ChatGPT no ofrece un enlace público documentado para rellenar automáticamente una pregunta dentro de su campo de texto. Lupa intenta compartir la pregunta con ChatGPT; si esa app no acepta el texto, copia la pregunta y abre ChatGPT para que puedas pegarla.

Para compilar Paleta desde la carpeta raíz, ejecuta `colores/Compilar.ps1` después de preparar las herramientas.

## Trasladar el proyecto a otro equipo

Clona este repositorio privado y ejecuta `Preparar-herramientas.ps1` en Windows PowerShell. Luego compila Lupa con `Compilar.ps1` y Paleta con `colores/Compilar.ps1`.

`lupa-local.jks` está en la raíz de este repositorio privado. `colores/colores-local.jks` no se sube y debe transferirse por separado. Copia las claves a sus rutas antes de compilar si necesitas que las APK actualicen las apps instaladas. Sin la clave correspondiente se generará una nueva y Android no aceptará esa APK como actualización de la actual.

## Restaurar el asistente anterior

Puedes seleccionar Google en los ajustes de asistente digital de Android. Los archivos para restaurar el rol anterior se mantienen locales porque dependen del teléfono conectado.
