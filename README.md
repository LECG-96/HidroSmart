# HidroSmart

Aplicación Android (Java) para monitorear y controlar un **huerto hidropónico inteligente**. Proyecto H2H, Instituto Profesional Santo Tomás. Los datos del huerto son **simulados** (no requiere hardware ni MQTT); la integración IoT queda como mejora futura.

## Resumen
HidroSmart muestra mediciones del cultivo (temperatura, humedad, pH, EC, luz, nivel de agua), estado de actuadores y alertas. Incluye gestión de usuarios por roles, observaciones compartidas y un **Diario del huerto** local con foto, GPS y sensor de luz.

## Requisitos de ejecución
| Elemento | Versión |
|---|---|
| Android Studio | Reciente (compatible con AGP 9.0.0) |
| Android Gradle Plugin (AGP) | 9.0.0 |
| compileSdk / targetSdk | 36 |
| minSdk | 31 (Android 12) |
| Java | 11 |
| Internet | Necesario para Firebase y para los mosaicos del mapa |

**Firebase:** crea tu propio proyecto (Authentication con correo/contraseña y Firestore), registra la app `com.devst.hidrosmart` y copia tu `google-services.json` en `app/`. Publica las reglas de seguridad de Firestore incluidas en el proyecto. No subas credenciales privadas al repositorio.

**Ejecutar:** abrir el proyecto en Android Studio → *Sync* → *Run* en un emulador o dispositivo. APK: *Build → Build APK(s)* (`app/build/outputs/apk/debug/`).

## Funcionalidades
- **Login / sesión** con Firebase Authentication (inicio y cierre de sesión; creación de cuentas por el administrador).
- **Inicio:** mediciones con color según rango, estado de actuadores, diagnóstico.
- **Control:** modo manual, forzar parámetros y escenarios de simulación.
- **Historial:** eventos de alerta, gráfico y **Observaciones (CRUD completo en Firestore)**.
- **Usuarios (admin):** lista paginada, cambiar rol, activar/desactivar cuenta.
- **Diario del huerto (SQLite, CRUD local):** título, detalle, tipo (RadioButton), salud (RatingBar), foto, ubicación GPS, luz ambiente (sensor), resumen en TableLayout.
- **Mapa:** entradas con ubicación sobre OpenStreetMap (osmdroid).
- **Ajustes:** tema claro/oscuro/sistema y accesos a soporte.

## Arquitectura
MVVM con una Activity principal y Fragments (`view`, `viewmodel`, `data`, `modelo`). Los datos simulados se guardan en colecciones `_sim` de Firestore.

## Activities (6)
`Login`, `MainActivity` (Inicio / Control / Historial), `GestionUsuariosActivity`, `AjustesActivity`, `DiarioActivity`, `MapaActivity`.

## Intents
**Explícitos**
1. `Login` → `MainActivity`
2. `MainActivity` → `AjustesActivity`
3. `MainActivity` → `GestionUsuariosActivity`
4. `AjustesActivity` → `DiarioActivity`
5. `DiarioActivity` → `MapaActivity` (transfiere `lat`/`lon` por extras)

**Implícitos**
1. `ACTION_IMAGE_CAPTURE`: tomar foto del cultivo (Diario)
2. Selector de fotos del sistema (`PickVisualMedia`): elegir imagen (Diario)
3. `ACTION_SEND`: compartir una entrada (Diario)
4. `ACTION_VIEW` `geo:`: abrir ubicación en app de mapas (Mapa)
5. `ACTION_DIAL` `tel:`: llamar a soporte (Ajustes)
6. `ACTION_SENDTO` `mailto:`: escribir a soporte (Ajustes)
7. `ACTION_VIEW` `https:`: guía de cultivo (Ajustes)

## Procesos en segundo plano y sensores
- `ExecutorService` para SQLite, Firestore y carga de imágenes, sin bloquear la interfaz.
- Sensor de **luminosidad** del dispositivo: se registra la luz ambiente en cada entrada del Diario.
- **GPS** con `LocationManager` y permiso en tiempo de ejecución.

## Almacenamiento: SQLite vs Firestore
| Dato | Dónde | Motivo |
|---|---|---|
| Entradas del Diario (notas personales, fotos, GPS) | **SQLite** | Son personales y deben funcionar sin conexión. |
| Usuarios, observaciones, alertas y mediciones | **Firestore** | Son datos compartidos entre usuarios y roles. |

## Seguridad y validaciones
- Reglas de Firestore por rol (administrador, operador, demo) y cuenta activa.
- Observaciones: solo el autor edita; autor o administrador eliminan; confirmación antes de eliminar.
- Sin borrado de cuentas desde el cliente: se **desactivan** (el cliente no puede eliminar cuentas de Authentication).
- Validación de campos obligatorios, largos y tipos; manejo de errores de red y permisos.

## Permisos
`INTERNET`, `ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION`. La cámara usa un intent del sistema y `FileProvider` (no requiere permiso `CAMERA`).

## Pasos de prueba
1. Iniciar sesión → navegar por Inicio, Control e Historial.
2. Historial → crear, editar y eliminar una observación.
3. Ajustes → Diario → crear entrada con foto, GPS y luz; editar; eliminar (confirmación); cerrar y reabrir la app.
4. Diario → Ver mapa; Compartir; Abrir en app de mapas.
5. Ajustes → probar llamada, correo y guía web.
6. Usuarios (admin) → cambiar rol, desactivar y activar una cuenta.

## Capturas

### Acceso
<table>
  <tr>
    <td align="center" width="33%"><img src="docs/caps/login.png" width="240" alt="Inicio de sesión"><br><b>Inicio de sesión</b></td>
  </tr>
</table>

### Inicio (monitoreo)
<table>
  <tr>
    <td align="center" width="33%"><img src="docs/caps/inicio.png" width="240" alt="Mediciones"><br><b>Mediciones</b></td>
    <td align="center" width="33%"><img src="docs/caps/inicio_2.png" width="240" alt="Estado de actuadores"><br><b>Estado de actuadores</b></td>
    <td align="center" width="33%"><img src="docs/caps/inicio_3.png" width="240" alt="Diagnóstico"><br><b>Diagnóstico</b></td>
  </tr>
</table>

### Control
<table>
  <tr>
    <td align="center" width="33%"><img src="docs/caps/control.png" width="240" alt="Modo y actuadores"><br><b>Modo y actuadores</b></td>
    <td align="center" width="33%"><img src="docs/caps/control_2.png" width="240" alt="Forzar parámetros"><br><b>Forzar parámetros</b></td>
    <td align="center" width="33%"><img src="docs/caps/control_3.png" width="240" alt="Escenarios"><br><b>Escenarios</b></td>
  </tr>
</table>

### Historial y observaciones
<table>
  <tr>
    <td align="center" width="33%"><img src="docs/caps/historial.png" width="240" alt="Alertas activas"><br><b>Alertas activas</b></td>
    <td align="center" width="33%"><img src="docs/caps/historial_2.png" width="240" alt="Historial de eventos"><br><b>Historial de eventos</b></td>
    <td align="center" width="33%"><img src="docs/caps/historial_3.png" width="240" alt="Gráfico"><br><b>Gráfico</b></td>
  </tr>
  <tr>
    <td align="center" width="33%"><img src="docs/caps/historial_4.png" width="240" alt="Observaciones"><br><b>Observaciones</b></td>
  </tr>
</table>

### Administración
<table>
  <tr>
    <td align="center" width="33%"><img src="docs/caps/usuarios.png" width="240" alt="Gestión de usuarios"><br><b>Gestión de usuarios</b></td>
  </tr>
</table>

### Diario del huerto, GPS y mapa
<table>
  <tr>
    <td align="center" width="33%"><img src="docs/caps/diario_del_huerto.png" width="240" alt="Diario y resumen"><br><b>Diario y resumen</b></td>
    <td align="center" width="33%"><img src="docs/caps/diario_del_huerto_form.png" width="240" alt="Nueva entrada"><br><b>Nueva entrada</b></td>
    <td align="center" width="33%"><img src="docs/caps/mapa_del_huerto.png" width="240" alt="Mapa"><br><b>Mapa</b></td>
  </tr>
</table>

### Ajustes y soporte
<table>
  <tr>
    <td align="center" width="33%"><img src="docs/caps/ajustes.png" width="240" alt="Ajustes"><br><b>Ajustes</b></td>
  </tr>
</table>

## Autores
Equipo H2H, IP Santo Tomás, 2026.
