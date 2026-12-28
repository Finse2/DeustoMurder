<div align="center"><img src="docs/media/portada.svg" alt="Deusto Murder. Un asesinato. Seis sospechosos. Una sola verdad." width="100%" align="top" /><img src="docs/media/panel-caso.svg" alt="El caso. Llueve sobre Bilbao y los pasillos permanecen en silencio. Alguien ha cometido un crimen en la universidad, y la respuesta está en un sobre lacrado: quién, con qué y dónde. Seis sospechosos, seis armas y nueve habitaciones dan 324 combinaciones. Solo una es cierta. Si acusas y te equivocas, quedas fuera del caso." width="100%" align="top" /><a href="docs/media/trailer.mp4"><img src="docs/media/trailer.webp" alt="Ver el tráiler de Deusto Murder, un minuto, con sonido" width="100%" align="top" /></a><img src="docs/media/panel-juego.svg" alt="Cómo se juega" width="100%" align="top" /><img src="docs/media/dados.webp" alt="Dos dados ruedan sobre el tablero y se iluminan las casillas alcanzables" width="50%" align="top" /><img src="docs/media/cuaderno.webp" alt="El cuaderno del detective, con sospechosos y armas tachados" width="50%" align="top" /><img src="docs/media/panel-pasos-1.svg" alt="1. Lanza y muévete. El tablero ilumina cada casilla posible. Los pasadizos secretos unen el CRAI con el Decanato, y la Cafetería con la Sala de máquinas. 2. Sugiere y descarta. Plantea una teoría en cada habitación. Si alguien tiene una de esas cartas, te la enseña solo a ti. Táchala en tu cuaderno." width="100%" align="top" /><img src="docs/media/revelacion.webp" alt="El sobre se abre y se revelan las tres cartas de la solución" width="50%" align="top" /><img src="docs/media/manual.webp" alt="El manual del detective pasa sus páginas" width="50%" align="top" /><img src="docs/media/panel-pasos-2.svg" alt="3. Acusa. Entra en la Sala de Acusación cuando estés seguro. Hay una sola oportunidad. Si aciertas, el sobre se abre. ¿Primera vez?. El manual del detective explica las reglas con láminas interactivas. Ábrelo desde Handbook, en el menú." width="100%" align="top" /><img src="docs/media/sospechosos.svg" alt="Los seis sospechosos: Garaizar, Luka, David, Andrada, Antal y Bringas" width="100%" align="top" /><img src="docs/media/armas.svg" alt="Las seis armas: machete, tiza, teclado, cable, silla y destornillador" width="100%" align="top" /><img src="docs/media/habitaciones.svg" alt="Las nueve habitaciones: CRAI, Baños, Cafetería, Laboratorios, DeustoTech, Aula E208, Sala de máquinas, Polideportivo y Decanato" width="100%" align="top" /><img src="docs/media/panel-expediente.svg" alt="Dentro del expediente. Rivales con IA: Cuatro niveles, del que juega al azar al que calcula probabilidades. Partidas en red: Red local o Bluetooth, con espectadores, chat y emojis. Modo sin conexión: Hasta tres detectives artificiales. Guarda el caso y retómalo. 164 logros: 44 familias, desde ganar en la primera ronda hasta la peor sugerencia. Perfil y repeticiones: Rango, estadísticas, historial y repeticiones de tus partidas. Secretos: Hay cosas que este README no cuenta." width="100%" align="top" /><img src="docs/media/patio.webp" alt="Cuatro investigadores entran en el patio de la universidad, la sala de espera del juego" width="100%" align="top" /></div>

<div align="center">

<sub>Las escenas animadas están grabadas del propio juego. Pulsa el tráiler para verlo entero, con sonido.</sub>

[Jugar](#jugar) · [Arquitectura](#arquitectura) · [Equipo](#equipo)

</div>

## Jugar

Necesitas [Git](https://git-scm.com) y un **JDK 21 o posterior** completo. El proyecto recomienda el 25.

```bash
git clone https://github.com/Finse2/DeustoMurder.git
cd DeustoMurder
```

**macOS y Linux**

```bash
sh scripts/build.sh
java -cp "build/appbuilder/classes:lib/*:innerProy/ressources" app.Main
```

**Windows (PowerShell)**

```powershell
.\scripts\build.cmd
java -cp "build/appbuilder/classes;lib/*;innerProy/ressources" app.Main
```

Añade `--offline` al final para ir directamente al modo sin conexión, que no necesita base de datos.

> [!NOTE]
> El juego completo guarda perfiles y logros en [rqlite](https://rqlite.io), y lo prepara en el primer arranque. Si falla en ese paso, instala rqlite por tu cuenta o empieza por el modo sin conexión.

<details>
<summary><strong>Abrirlo en IntelliJ IDEA</strong></summary>

<br />

1. Abre la carpeta del repositorio.
2. En **File → Project Structure → Project SDK**, elige un JDK 25. Es la versión configurada en el proyecto.
3. Ejecuta `app.Main` o la configuración compartida **DeustoMurderDemo**.

</details>

<details>
<summary><strong>Crear una aplicación nativa</strong></summary>

<br />

El repositorio incluye un generador para Windows (`Build Windows App.cmd`) y macOS (`Build macOS App.command`). Cada uno se ejecuta en su propio sistema operativo. Los requisitos están en [BUILD_APP_README.txt](BUILD_APP_README.txt).

</details>

<details>
<summary><strong>Pasar las pruebas</strong></summary>

<br />

```bash
sh scripts/test.sh        # macOS y Linux
.\scripts\test.ps1        # Windows
```

Compilan el juego y ejecutan 14 pruebas sin interfaz gráfica: red, turnos, cartas, movimiento, Bluetooth y estadísticas.

</details>

<details>
<summary><strong>Si algo no arranca</strong></summary>

<br />

| Síntoma | Qué revisar |
|:--|:--|
| `JDK 21 or newer required` | `java -version` y la variable `JAVA_HOME`. |
| `Missing jpackage` o `Missing jlink` | Tienes un JRE o un JDK recortado. Instala el JDK completo. |
| Error con `Baños.png` en Linux | El sistema no usa UTF-8. Arranca con `LC_ALL=C.UTF-8`. |
| Un invitado no consigue entrar | Que todos tengan la misma versión, y que el cortafuegos del anfitrión permita el puerto. |

</details>

## Arquitectura

![Hasta cuatro clientes Swing se conectan por TCP o Bluetooth a la partida del anfitrión, que se comunica con la IA y con la base de datos rqlite. El modo sin conexión funciona sin servidor.](docs/media/arquitectura.svg)

<details>
<summary><strong>Mapa del código</strong></summary>

<br />

```text
innerProy/
├── src/
│   ├── app/              Arranque y contexto de la aplicación
│   ├── activation/       Menú principal y patio
│   ├── ui/               Tablero, cartas, manual, chat y diálogos
│   ├── game/             Reglas, turnos, dados, repeticiones y estadísticas
│   │   ├── ai/           Detectives artificiales
│   │   └── offline/      Partidas sin servidor
│   ├── Networking/       Servidor, cliente, paquetes y Bluetooth
│   ├── achievements/     Catálogo y evaluación de logros
│   ├── administration/   Comandos y permisos de administración
│   ├── utils/JDBC/       Acceso a rqlite y migraciones
│   └── EasterEgg/        Sin comentarios
└── ressources/           Arte, música y efectos
tests/                    Pruebas automáticas
scripts/                  Compilación, pruebas y empaquetado
```

</details>

Para profundizar: [protocolo de red](NETWORKING.md), [auditoría técnica](TECHNICAL_AUDIT.md), [plan de mejoras](IMPROVEMENT_PLAN.md), [registro de cambios](CHANGELOG_IMPROVEMENTS.md) y Javadoc en `docs/javadoc`.

> [!IMPORTANT]
> Deusto Murder es un proyecto universitario en desarrollo. La conexión entre jugadores no va cifrada ni verifica cuentas remotas, así que juega solo con anfitriones de confianza.

## Equipo

Hecho en la Universidad de Deusto, en Ciencia de Datos e Inteligencia Artificial.

| Detective | Especialidad |
|:--|:--|
| **David** | Lógica del juego y funcionamiento de las partidas |
| **Andrada** | Sala de espera multijugador y experiencia de los jugadores |
| **Antal** | Tablero y componentes de la interfaz |
| **Luka** | Interfaz principal y representación visual del tablero |

¿Quieres ayudar? Lee el [código de conducta](CODE_OF_CONDUCT.md) y abre una [incidencia](https://github.com/Finse2/DeustoMurder/issues). La licencia está en [LICENSE](LICENSE).

<div align="center">

![Cae el telón del juego con el rótulo Deusto Murder: todos son sospechosos](docs/media/telon.webp)

</div>
