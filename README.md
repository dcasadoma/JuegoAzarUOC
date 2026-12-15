# 🎰 Lucky UOC Casino - Juego de Azar en Android

Repositorio correspondiente a los **Productos 1, 2 y 3** del módulo *Desarrollo de aplicaciones móviles nativas* (UOC).

## 📱 Descripción del Proyecto

Aplicación nativa para Android desarrollada en Java que simula una máquina tragaperras de 3 rodillos con soporte multimedia, localización multiidioma y modo multijugador en línea. Los jugadores inician sesión con su cuenta de Google para gestionar su saldo e historial local independiente, competir en un ranking **Top 10 Global** y luchar por un **Premio Común** compartido en tiempo real.

## 🛠️ Características y Tecnologías Utilizadas

- **Interfaz, Navegación y Ayuda:** Diseño adaptable (`ConstraintLayout`), pantallas conectadas mediante `Intent` (acceso, inicio con pestañas de ranking global/local, sala de juego, detalle de victoria y ayuda), barra de acción (`ActionBar`), animaciones gráficas (`ObjectAnimator`), recursos vectoriales (`VectorDrawable`) y guía integrada mediante `WebView` con HTML/CSS local.
- **Lógica de Azar:** Generación aleatoria mediante `SecureRandom` desacoplada en su propia clase de negocio (`SlotMachineGame`).
- **Audio Inteligente y Multimedia:** Música de fondo continua en un `Service` dedicado (`MusicService` y `MusicState`), selector de pistas del dispositivo (`OpenDocument`), gestión del foco de audio (`AudioFocusRequest`) y del ciclo de vida (`AppLifecycleObserver`) para pausar en llamadas o segundo plano, además de efectos sonoros sincronizados con los rodillos (`ToneGenerator`).
- **Funciones Nativas del Dispositivo:** Capturas de pantalla de victoria en formato PNG mediante *Storage Access Framework* (`CreateDocument`), registro de victorias en el calendario (`CalendarContract`), geolocalización legible (`LocationManager` + `Geocoder`) y notificaciones interactivas con sonido, vibración y tiempo de resolución (`NotificationCompat`).
- **Internacionalización (i18n):** Soporte completo en español e inglés con detección automática del idioma del sistema y selector manual en tiempo real (`LocaleHelper`), adaptando vistas, histórico y ayuda en `WebView`.
- **Autenticación y Multijugador (Firebase):** Inicio y cierre de sesión con Google mediante **Firebase Authentication**, y sincronización del **Premio Común** (incremento en cada derrota y reinicio atómico a `0` mediante transacciones al ganar) y del **Top 10 Global** en **Firebase Realtime Database** (`europe-west1`).
- **Consumo de API REST:** Peticiones asíncronas a los *endpoints* JSON de Firebase utilizando **Retrofit 2** y deserialización con **Moshi** desacoplados bajo patrón Repository (`MultiplayerRepository`, `RetrofitClient`, `FirebaseRestApi`).
- **Persistencia Local Multiusuario:** Base de datos local **SQLite** (`SQLiteOpenHelper`, versión 3) particionada por el `uid` de Firebase para aislar las monedas y el historial local de cada cuenta de Google.
- **Asincronía:** Uso de **RxJava 3** y **RxAndroid** (`Schedulers.io()` y `AndroidSchedulers.mainThread()`) para ejecutar operaciones de red, base de datos, calendario, capturas y geocodificación sin bloquear el hilo principal.

## 🚀 Requisitos y Ejecución

1. Clonar este repositorio o descargarlo como archivo `.zip`.
2. Abrir el proyecto en **Android Studio**.
3. Asegurarse de contar con el archivo `app/google-services.json` vinculado al proyecto de Firebase (con autenticación de Google y Realtime Database habilitadas y la huella SHA-1 del entorno registrada).
4. Sincronizar las dependencias de Gradle y ejecutar sobre un emulador o dispositivo físico con **Android 7.0 (API 24)** o superior.

**Autor:** Daniel Casado
