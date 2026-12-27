# MOBILE QUEST 0.13

El fondo es la camara trasera (activado por defecto; se apaga en la pantalla AR).
La imagen se amplia para llenar la vista (pantalla AR > Imagen: llena/real).
La imagen es plana y no detecta obstaculos: usar sentado o quieto, en un sitio despejado.

## Instalar
1. Copia `MobileQuest-debug.apk` al movil y abrelo (permite "instalar apps desconocidas").
2. Android 7 o superior. Permisos: Internet; microfono solo si pulsas Dictar; camara solo si activas Manos o la realidad aumentada.

## Usar
- Mira un boton hasta que se llene el anillo. Tambien: volumen arriba, boton A del mando o tocar la pantalla.
- Recentrar: boton inferior o Y del mando. Volver: boton "Volver", B del mando o Atras.
- Sin gafas: "Salir de VR", arrastra para girar y toca los botones.
- Imagen doble o incomoda: Ajustes > Lentes +/- y Profundidad 3D.

## Compilar
`./build.sh` (ver dependencias dentro del script). La clave `debug.keystore` sirve solo para pruebas;
conservala para poder actualizar la app sin desinstalar.

## Arquitectura
Java + OpenGL ES 2.0, sin librerias externas.
- `core/`: sensores, matematicas, seleccion por mirada, ajustes
- `render/`: estereo, correccion de lentes, habitacion
- `ui/`: pantallas y dibujo de paneles
- No usa Cardboard SDK: no lee el QR del visor; las lentes se ajustan a mano.

## Ventanas (hasta 3)
- Cada ventana: Mover (se suelta al pulsar o al quedarte quieto), tamano, distancia, minimizar, cerrar.
- "Puntero: si" hace clic donde mantienes la mirada; "no" para ver sin clics. El boton fisico pulsa siempre.
- "Cine" agranda la pantalla y oscurece la sala.
- Los inicios de sesion los gestiona cada web; la app no guarda contrasenas (las cookies quedan en WebView).
- Google no permite "Iniciar sesion con Google" dentro de apps (WebView).
- El temporizador solo avisa con la app abierta.

## Manos (experimental)
Ajustes > Manos (camara). Usa la camara trasera: el visor debe dejarla destapada.
Pinza = seleccionar. Puno cerrado medio segundo = menu. Sin mano visible vuelve la mirada.
Deteccion: MediaPipe Hands 0.4 (Apache 2.0), incluido en el APK; la imagen no sale del movil.

## Apps y juegos
"Aplicaciones": todas, juegos, favoritas, VR (apps que declaran Cardboard), busqueda con teclado.
Las apps instaladas se abren fuera. "Juegos" incluye Dianas, que se juega dentro.
Galeria y Archivos usan el selector del sistema (imagen, video, audio, texto).

## Realidad aumentada
"Camara / AR": fondo con la camara trasera y objetos 3D. No usa ARCore: los objetos acompanan el
giro de la cabeza pero no se anclan al suelo real al caminar. La camara se ve igual en ambos ojos.

## Mando y accesibilidad (Ajustes > Controles)
A seleccionar, B atras, Y recentrar, X menu, Start play/pausa, L1/R1 subir/bajar. Se pueden cambiar.
Cruceta: saltar entre botones. Palanca izquierda: girar. Palanca derecha: desplazar la pagina.
Accesibilidad: tamano del menu, puntero grande, alto contraste, menos movimiento, sonido y vibracion,
desactivar la seleccion por mirada. Con manos: pinza y arrastrar desplaza la pagina.

## Rendimiento (Ajustes > Rendimiento)
Calidad automatica segun los FPS, ahorro a 30 fps, calidad baja si la bateria pasa de 43 grados.
Si la app se cierra por un fallo, al volver a abrirla muestra el error para copiarlo.

## Juegos en VR (propios)
Bloques, Pilla-bots, Dianas, Meteoritos, Parejas, Secuencia y Tres en raya.
En 3D: "Andar" camina hacia donde miras (o palanca izquierda). En Bloques, mira quieto, pinza o boton
para poner o quitar.

## Multijugador (misma Wi-Fi)
Bloques y Pilla-bots: un jugador pulsa "Crear sala" y los demas "Unirse a sala" (hasta 4 personas).
No hay servidor ni contrasena: usalo en redes de confianza. No funciona por internet.
A solas: en Pilla-bots compiten 2 bots contigo y en Bloques un bot construye.

## Licencias de terceros
assets/hands: MediaPipe Hands 0.4.1675469240 (Google), Apache License 2.0.
