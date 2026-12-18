# Lupa
<!-- impeccable:product-schema 1 -->

## Platform
android

## Purpose
Buscador personal en español para el Xiaomi 15T Pro del usuario. Busca aplicaciones, contactos y archivos autorizados, y abre búsquedas en Internet y YouTube.

Incluye contactos de WhatsApp que la aplicación sincroniza con la agenda Android y permite abrir su chat. No indexa conversaciones ni la agenda privada interna de WhatsApp.

## Operating context
Invocación con el botón Encendido mediante el asistente predeterminado de Android. También tiene un icono normal. APK local sin anuncios ni servicios remotos propios.

## Constraints
Los datos privados de otras apps no son accesibles. Contactos requiere permiso; las carpetas se eligen mediante el selector del sistema. Las consultas se envían a la web o YouTube únicamente al pulsar su acción. El usuario pidió búsqueda de todo lo disponible, incluyendo canales de YouTube.

## Stack
Android nativo con Java y controles del sistema, sin dependencias de terceros. Elección de implementación para producir una APK pequeña y auditable.
