# Paleta

Aplicación Android independiente para seleccionar hasta ocho colores de una imagen y guardar paletas en el teléfono.

Usa Cámara para tomar una fotografía temporal o Elegir foto para abrir el selector de imágenes. Toca los puntos que te interesan. Pulsa una muestra para copiar su código HEX y usa Guardar paleta para conservarla con un nombre.

Las fotos se procesan en el dispositivo. La cámara se abre mediante la aplicación de cámara instalada y la fotografía temporal se elimina después de cargarla. Las paletas guardadas pertenecen al almacenamiento de la aplicación y se borrarán si se desinstala.

Para compilar ejecuta Compilar.ps1 con PowerShell. El archivo colores-local.jks contiene la clave necesaria para instalar actualizaciones; consérvalo y transfiérelo por separado al cambiar de equipo. Git lo excluye del repositorio.
