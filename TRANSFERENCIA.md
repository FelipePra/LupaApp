# Guía para continuar Lupa y Paleta en otro computador

Esta guía sirve para llevar el proyecto a otro PC y continuar desde el estado actual.

## Repositorio

El proyecto está en el repositorio privado [FelipePra/LupaApp](https://github.com/FelipePra/LupaApp). El repositorio contiene el código fuente y la documentación de Lupa y Paleta. Para acceder desde otro equipo, inicia sesión con una cuenta que tenga acceso al repositorio.

## Clonar y preparar Windows

Instala Git para Windows y abre PowerShell. Clona el repositorio y entra en la carpeta:

```powershell
git clone https://github.com/FelipePra/LupaApp.git
cd LupaApp
```

Prepara una vez las herramientas de compilación:

```powershell
.\Preparar-herramientas.ps1
```

El script descarga Microsoft JDK 17 y Android SDK Platform / Build Tools 35 desde Microsoft y Google. Las descargas se guardan en `tools/`, que Git ignora.

## Compilar las aplicaciones

Desde la raíz del proyecto:

```powershell
.\Compilar.ps1
.\colores\Compilar.ps1
```

La primera orden genera `Lupa.apk`; la segunda genera `colores/Paleta.apk`. Los archivos de compilación y APK se quedan en el computador y no se suben al repositorio.

## Claves de firma: necesarias para actualizar las apps instaladas

La clave de Lupa está en la raíz de este repositorio privado porque se necesita para actualizar la app existente. Descarga `lupa-local.jks` del repositorio y déjala en la raíz de `LupaApp/` **antes de compilar**. Mantén privado el repositorio y no compartas el archivo públicamente.

La clave de Paleta sigue fuera del repositorio. Si quieres actualizar Paleta que ya está instalada, transfiere `colores-local.jks` del computador original por separado y déjala en `LupaApp/colores/` antes de compilar.

Si compilas sin la clave original de una app, el script crea una nueva y Android no permitirá instalar esa APK encima de la aplicación existente; desinstalarla podría borrar sus datos locales.

Las paletas guardadas por Paleta se almacenan en los datos privados de la app en el teléfono. Esta guía y el repositorio no las respaldan ni las trasladan.

## Qué contiene el proyecto

- **Lupa**: buscador Android en Java, con interfaz de cristal, búsqueda local y accesos a Manga Blossom, Internet, YouTube, ChatGPT, apps, contactos y archivos autorizados. La versión 1.7 incorpora comandos de voz al pulsar el micrófono.
- **Paleta**: aplicación Android independiente para elegir fotos o tomar una foto, seleccionar hasta ocho colores, copiar sus códigos HEX y guardar paletas en el dispositivo.

## Estado y próximo trabajo

Paleta ya tiene código fuente y APK compilable. Se abrió en el teléfono y se abrió la cámara durante la revisión; falta completar una comprobación de selección de foto, toma de colores, guardado y borrado de paletas.

El **widget de lectura todavía no está implementado**. El plan acordado es:

- Mostrar automáticamente el último manga abierto, con título, portada y capítulo.
- Tocar el widget para abrir ese capítulo en Manga Blossom.
- Conservar el último dato visible sin conexión y actualizarlo cuando haya conexión.
- Sincronizarlo con la cuenta iniciada en Lupa.
- Registrar por separado la última lectura abierta; abrir un capítulo no debe marcarlo como leído.

Los comandos de voz se activan al pulsar el micrófono y decir «Jarvis» u «Oye Jarvis» en la misma frase. No hay escucha permanente de la palabra de activación. Para preguntas, Lupa comparte el texto con ChatGPT si la app acepta el intent; como alternativa copia la pregunta y abre ChatGPT para pegarla. Las órdenes de WhatsApp preparan el texto y requieren confirmación en Lupa y un toque final en Enviar dentro de WhatsApp.

Para retomar el widget, revisa también el código de la web Manga Blossom y su integración de autenticación/base de datos. Esos archivos no forman parte de este repositorio Android. No publiques cambios en la web ni en producción sin autorización del usuario.

## Instrucción para el siguiente asistente

Lee este archivo junto con `README.md`, `DESIGN.md` y `PRODUCT.md`. Después continúa desde el estado descrito aquí, conserva privado el repositorio y no publiques las claves de firma.
