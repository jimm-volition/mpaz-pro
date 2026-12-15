# MPAZ PRO

Aplicación Android de apoyo al aprendizaje para **2° básico**. La UTP diseña y publica contenido pedagógico, el docente asigna objetivos y sigue el avance, el estudiante aprende y rinde actividades, y el administrador gestiona las cuentas.

Proyecto de **DSY1105 · Desarrollo de Aplicaciones Móviles** (Duoc UC).

## Integrantes

| Integrante | GitHub | Enfoque principal |
|---|---|---|
| Juan Mendoza | [@jimm-volition](https://github.com/jimm-volition) | Gateway, ms-actividades y ms-progreso; pantallas UTP, docente, actividades e informes; rol administrador, registro, recuperación y perfil; pruebas unitarias, POO, APK firmado y Docker |
| Gabriel Valdes | [@gavaldesi-wq](https://github.com/gavaldesi-wq) | Login y UI base del estudiante, unidades, TTS y navegación; ms-admin y ms-contenidos |

## Repositorios

| Parte | Repositorio |
|---|---|
| App Android (este repo) | [jimm-volition/mpaz-pro](https://github.com/jimm-volition/mpaz-pro) |
| Microservicios (backend) | [gavaldesi-wq/Backend-Aplicaciones](https://github.com/gavaldesi-wq/Backend-Aplicaciones) |
| Planificación (Trello) | [trello.com/b/eZ90zVyF/mpaz-pro](https://trello.com/b/eZ90zVyF/mpaz-pro) |

---

## Funcionalidades

### Roles y privilegios

| Rol | Usuario demo | Puede |
|---|---|---|
| **Estudiante** | `EST01` | Ver unidades y materiales **publicados**, escuchar el contenido (TTS), responder prácticas y la prueba final |
| **Docente** | `DOC01` | Ver su curso y estudiantes, asignar objetivos, ver resultados, generar, validar y abrir informes PDF |
| **UTP** | `UTP01` | Crear y editar unidades, objetivos, materiales, actividades, pruebas y preguntas; llevarlos de `BORRADOR` a `PUBLICADO`; subir imágenes |
| **Administrador** | `ADM01` | Crear, editar, filtrar y activar o desactivar cuentas de cualquier rol; crear cursos con su docente; matricular estudiantes y activar o desactivar matrículas |

- **Clave de todos los usuarios demo:** `demo1234`.
- **Respuesta de seguridad demo:** `firulais` (pregunta: *¿Cuál es el nombre de tu primera mascota?*).

Los permisos de cada rol se aplican en el backend (`@PreAuthorize` / `hasRole`) y en la app se modelan con la jerarquía `PerfilUsuario`.

### Cuenta de usuario
- **Inicio de sesión** con JWT. Si la cuenta está desactivada, la app muestra "cuenta deshabilitada" solo cuando la clave es correcta.
- **Registro** público de estudiantes. Los demás roles los crea el administrador.
- **Recuperación de contraseña** en 2 pasos con pregunta de seguridad. La respuesta se guarda con BCrypt.
- **Mi perfil** (los 4 roles): cambiar nombre, contraseña y pregunta de seguridad. Los cambios sensibles piden la clave actual.

### Flujo de contenido
`BORRADOR → EN_REVISION → AUTORIZADO → PUBLICADO` (y `DESHABILITADO`).
- El estudiante solo ve lo **publicado**.
- El docente asigna objetivos **autorizados** o **publicados**.

### Requisitos técnicos cubiertos

| Requisito | Implementación |
|---|---|
| Arquitectura | MVVM: `ui/screens` → `viewmodel` → `data/repository` → `core/network` / `data/local` |
| Estado desacoplado | `StateFlow` en los ViewModels; las pantallas solo observan y emiten eventos |
| POO | `PerfilUsuario` (abstracta) → `PerfilEstudiante` / `PerfilFuncionario` (abstracta) → `PerfilDocente`, `PerfilUtp`, `PerfilAdmin`; `sealed class ContenedorPreguntas`; `MpazRepository` → `RoomMpazRepository` |
| Formularios validados | La validación vive en la lógica (`ValidadorCuenta`, `ValidadorUsuario`, `erroresDeAsignacion`, `errorPregunta`…). Cada campo muestra borde rojo, ícono y mensaje |
| Almacenamiento local | **Room** (`data/local`): usuarios, unidades, progreso y resultados locales |
| Almacenamiento externo | **MySQL** de cada microservicio, a través del API Gateway |
| Recursos nativos | **Photo Picker** (UTP sube imágenes), **TextToSpeech** (estudiante escucha el material), **FileProvider + Intent** (docente abre el informe PDF) |
| API externa | **Wikimedia Commons** con Retrofit: buscador de imágenes de referencia, separado de los datos propios |
| Identidad visual | Nombre **MPAZ PRO**, ícono propio (libro y estrella, vector adaptativo en `res/drawable/ic_launcher_*`) y paleta azul MPAZ (`ui/theme/Color.kt`) |
| Animaciones | `AnimatedContent` (navegación login/registro/recuperación y pasos), `AnimatedVisibility`, `animateColorAsState`, `animateFloatAsState`, `animateItem` |
| Pruebas unitarias | JUnit + MockK + kotlinx-coroutines-test. **95% de líneas** de la lógica (ver [Pruebas](#pruebas-unitarias-y-cobertura)) |

---

## Endpoints

La app consume **solo el API Gateway** (`http://127.0.0.1:18080/api/v1/`), que enruta a cada microservicio.

### Propios (microservicios)

| Microservicio | Método y ruta | Rol |
|---|---|---|
| **ms-admin** | `POST /auth/demo-login` · `GET /auth/me` | público / sesión |
| | `POST /auth/registro` · `POST /auth/recuperacion/pregunta` · `POST /auth/recuperacion` | público |
| | `PUT /auth/perfil` | sesión |
| | `GET · POST /usuarios` · `GET · PUT · DELETE /usuarios/{id}` · `GET /usuarios/codigo/{codigo}` | ADMIN |
| | `GET · POST /admin/cursos` · `GET · PUT · DELETE /admin/cursos/{id}` | ADMIN |
| | `GET · POST /admin/matriculas` · `GET · PUT · DELETE /admin/matriculas/{id}` | ADMIN |
| | `GET /docente/cursos` · `GET /docente/estudiantes` | DOCENTE |
| | `GET /utp/unidades/{id}/historial` · `POST /utp/historial-aprobaciones` | UTP |
| **ms-contenidos** | `GET /asignaturas` · `GET /asignaturas/{id}` | sesión |
| | `GET · POST /utp/unidades` · `GET · PUT /utp/unidades/{id}` · `POST /utp/unidades/{id}/transiciones` | UTP |
| | `GET · POST /utp/objetivos` · `GET · PUT /utp/objetivos/{id}` · `POST /utp/objetivos/{id}/transiciones` | UTP |
| | `GET · POST /utp/contenidos` · `PUT /utp/contenidos/{id}` · `POST /utp/contenidos/{id}/transiciones` | UTP |
| | `POST /utp/recursos` | UTP |
| | `GET /recursos/{nombre}` | UTP, ESTUDIANTE |
| | `GET /estudiante/unidades` · `GET /estudiante/objetivos` · `GET /estudiante/objetivos/{id}/contenidos` | ESTUDIANTE |
| **ms-actividades-evaluaciones** | `GET · POST /utp/actividades` · `GET · PUT /utp/actividades/{id}` · `POST /utp/actividades/{id}/transiciones` · `GET /utp/actividades/{id}/preguntas` | UTP |
| | `GET · POST /utp/pruebas-finales` · `GET · PUT /utp/pruebas-finales/{id}` · `POST /utp/pruebas-finales/{id}/transiciones` · `GET /utp/pruebas-finales/{id}/preguntas` | UTP |
| | `POST /utp/preguntas` · `PUT /utp/preguntas/{id}` | UTP |
| | `GET /estudiante/objetivos/{id}/actividades` · `GET /estudiante/actividades/{id}` | ESTUDIANTE |
| **ms-progreso** | `POST /estudiante/actividades/{id}/respuestas` · `GET /estudiante/inicio` · `GET /estudiante/objetivos/{id}/progreso` | ESTUDIANTE |
| | `GET /estudiante/objetivos/{id}/prueba-final` · `POST /estudiante/pruebas/{id}/intentos` · `GET /estudiante/intentos/{id}/preguntas` · `POST /estudiante/intentos/{id}/entrega` | ESTUDIANTE |
| | `GET · POST /docente/asignaciones` · `PUT /docente/asignaciones/{id}` · `GET /docente/objetivos-disponibles` | DOCENTE |
| | `GET /docente/progreso` · `GET /docente/estudiantes/{id}/resultados` | DOCENTE |
| | `POST /docente/informes` · `GET /docente/informes/{id}` · `PATCH /docente/informes/{id}/validacion` · `GET /docente/informes/{id}/descarga` | DOCENTE |
| **gateway** | `GET /actuator/health` | público |

Los microservicios también exponen rutas `/api/v1/interno/**` para comunicarse entre ellos. El gateway no las publica.

### Externo

| API | Endpoint | Uso en la app |
|---|---|---|
| [Wikimedia Commons](https://commons.wikimedia.org/w/api.php) | `GET https://commons.wikimedia.org/w/api.php?action=query&generator=search&gsrnamespace=6&prop=imageinfo…` | Buscar imágenes de referencia con autor y licencia (`core/network/WikimediaApi.kt`, `ui/components/BuscadorWikimedia.kt`) |

---

## Cómo ejecutar

### 1. Requisitos
- Android Studio con SDK 37 y Platform Tools (ADB). Se usa el JDK que trae Android Studio.
- Docker Desktop.
- El backend: [gavaldesi-wq/Backend-Aplicaciones](https://github.com/gavaldesi-wq/Backend-Aplicaciones), rama `main`.

### 2. Levantar el backend
Con Docker Desktop abierto, en PowerShell desde la raíz del backend:
```powershell
powershell -ExecutionPolicy Bypass -File .\iniciar.ps1
```
Comprobar en [http://127.0.0.1:18080/actuator/health](http://127.0.0.1:18080/actuator/health) que responde `status: UP`.

### 3. Ejecutar la app
1. Abrir este proyecto en Android Studio y sincronizar Gradle.
2. Encender el emulador, o conectar un celular con depuración USB activa y autorizada.
3. Presionar **Run**. Gradle crea automáticamente el túnel `adb reverse` del puerto 18080 hacia el gateway del PC.
4. Ingresar con un usuario demo (ver [Roles](#roles-y-privilegios)).

**Si aparece "Failed to connect to 127.0.0.1:18080"**, el túnel ADB se perdió, por ejemplo al reconectar el celular o reiniciar el emulador. Con el dispositivo conectado, ejecutar:
```powershell
.\gradlew.bat :app:prepararConexionAndroid
```
Debe aparecer `Conexion MPAZ preparada: <dispositivo>`. También sirve `adb-reverse-mpaz.bat`.

### 4. Configuración de red
- La URL sale de `BuildConfig.MPAZ_BACKEND_URL`, que se centraliza en `core/network/ConfigBackend.kt`. Por defecto es `http://127.0.0.1:18080`.
- `-PmpazHostPort=18081`: si el gateway del PC usa otro puerto.
- `-PmpazBackendUrl=https://…`: para un backend accesible por red. En ese caso no hace falta ADB.

---

## APK firmado

| Archivo | Ubicación |
|---|---|
| **APK release firmado** | [`MPAZ-Pro-release.apk`](MPAZ-Pro-release.apk) (raíz del repo) |
| **Keystore** | [`mpaz-pro.jks`](mpaz-pro.jks) (raíz del repo) |
| **Configuración de firma** | [`keystore.properties`](keystore.properties): alias y contraseñas |
| **Uso en Gradle** | `app/build.gradle.kts` → `signingConfigs.release`, asignado al build type `release` |

Generar de nuevo y verificar la firma:
```powershell
.\gradlew.bat :app:assembleRelease --no-configuration-cache
# Resultado: app/build/outputs/apk/release/app-release.apk
& "$env:LOCALAPPDATA\Android\Sdk\build-tools\36.0.0\apksigner.bat" verify --print-certs app\build\outputs\apk\release\app-release.apk
```

El keystore es una llave de demostración creada solo para este ramo. La pauta pide versionarla, así que está en el repo. No debe reutilizarse en una app publicada.

La APK usa la misma URL local que el debug, así que necesita el backend y el túnel ADB del paso 3.

---

## Pruebas unitarias y cobertura

Las pruebas usan **JUnit 4**, **MockK** y **kotlinx-coroutines-test**, y están en `app/src/test`. Hay **265 tests**.

```powershell
.\gradlew.bat :app:testDebugUnitTest      # corre todos los tests
.\gradlew.bat :app:verificarCobertura     # tests + reporte + falla si la cobertura baja de 80%
```

El reporte HTML queda en `app/build/reports/cobertura-logica/index.html`.

- **Alcance medido:** `viewmodel/`, `data/repository/` y la jerarquía `data/model/Perfil*`, es decir, la lógica de la app.
- **Excluido:** la UI de Compose, el código que genera Room, las entidades y las interfaces Retrofit. Esas partes no se prueban con tests unitarios JVM.
- **Resultado actual:** **95% de líneas** y 84% de ramas.

| Clase de test | Qué valida |
|---|---|
| `LoginViewModelTest` | Validación, JWT, rol incorrecto, 401, 403 y sin conexión |
| `CuentaViewModelTest` · `PerfilViewModelTest` | Registro, recuperación en 2 pasos y edición de perfil |
| `AdminViewModelTest` · `AdminCursosViewModelTest` | CRUD de usuarios, cursos y matrículas; filtros, activar y desactivar |
| `DocenteViewModelTest` | Curso, asignaciones, resultados e informe PDF |
| `ActividadViewModelTest` | Prácticas, prueba final, intentos y envío |
| `UtpContenidosViewModel*Test` · `UtpActividadesViewModelTest` | Flujo de contenido y evaluaciones de la UTP |
| `ContenidoViewModelTest` · `UtpContenidoRepository*Test` | Lectura del JSON del backend y manejo de errores |
| `RoomMpazRepositoryTest` | Persistencia local: semilla, progreso y corrección de resultados |
| `PerfilUsuarioTest` | Jerarquía POO: fábrica, herencia, permisos y polimorfismo |

---

## Estructura

```
app/src/main/java/com/example/pruebaaplicacionesmoviles/
├── MainActivity.kt          # Navegación por rol y pantallas públicas (animada)
├── MpazApp.kt               # Application: crea Room y el repositorio local
├── core/network/            # Retrofit: gateway propio y Wikimedia
├── data/
│   ├── model/               # Modelos de dominio y jerarquía PerfilUsuario
│   ├── local/               # Room: entidades, DAO y base de datos
│   └── repository/          # Repositorios remotos y RoomMpazRepository
├── viewmodel/               # Estado (StateFlow) y validaciones
└── ui/
    ├── components/          # Componentes reutilizables (campos, tarjetas, buscador)
    ├── screens/             # Pantallas por rol + login, registro, recuperación y perfil
    └── theme/               # Colores, tipografía y tema MPAZ
```

## Trabajo colaborativo

- **Commits por persona:** se ven con `git shortlog -sn` o en la pestaña *Contributors* de GitHub. El archivo `.mailmap` agrupa las dos identidades git de Gabriel.
- **Ramas:** se trabaja en `juan`, `feature/gabriel` y `fix`, y se integra a `main` mediante pull requests.
- **Planificación:** [tablero Trello](https://trello.com/b/eZ90zVyF/mpaz-pro). Cada tarjeta enlaza al commit que la respalda.

## Notas
- Los usuarios y contenidos de demostración son **ficticios**.
- El HTTP sin cifrar (`usesCleartextTraffic`) solo está habilitado para la demo local.
