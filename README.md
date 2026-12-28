<div align="center">

![Deusto Murder. Un asesinato. Seis sospechosos. Una sola verdad.](docs/media/portada.svg)

**Un juego de deducción para hasta cuatro detectives, ambientado en la Universidad de Deusto.**<br />
Java 21 y Swing, en red o contra inteligencia artificial.

[Tráiler](#tráiler) · [El caso](#el-caso) · [Cómo se juega](#cómo-se-juega) · [Las pruebas](#las-pruebas) · [Jugar](#jugar) · [Arquitectura](#arquitectura) · [Equipo](#equipo)

</div>

## Tráiler

<div align="center">

[![Ver el tráiler de Deusto Murder, un minuto, con sonido](docs/media/trailer.webp)](docs/media/trailer.mp4)

<sub>Pulsa la imagen para verlo entero, con sonido. Un minuto.</sub>

</div>

## El caso

Llueve sobre Bilbao y los pasillos permanecen en silencio. Alguien ha cometido un crimen en la universidad, y la respuesta está en un sobre lacrado: **quién**, **con qué** y **dónde**.

Seis sospechosos, seis armas y nueve habitaciones dan **324 combinaciones**. Solo una es cierta. Lánzate a recorrer el edificio, pon a prueba tus teorías y acusa antes que nadie. Si te equivocas, quedas fuera del caso.

<div align="center">

![Cuatro investigadores entran caminando en el patio de la universidad, la sala de espera del juego](docs/media/patio.webp)

<sub>El patio, donde se reúnen los detectives antes de cada partida. Las escenas animadas de esta página están grabadas del propio juego.</sub>
</div>

![](docs/media/hilo.svg)

## Cómo se juega

<table>
<tr>
<td width="50%" valign="top">

![Dos dados ruedan sobre el tablero y se iluminan en verde las casillas alcanzables](docs/media/dados.webp)

**1. Lanza y muévete**<br />
Los dados marcan tu alcance y el tablero ilumina cada casilla posible. Los pasadizos secretos unen el CRAI con el Decanato, y la Cafetería con la Sala de máquinas.

</td>
<td width="50%" valign="top">

![Cuaderno del detective: se tachan sospechosos y armas](docs/media/cuaderno.webp)

**2. Sugiere y descarta**<br />
Al entrar en una habitación puedes plantear una teoría. Si otro detective tiene una de esas cartas, te la enseña solo a ti. Táchala en tu cuaderno.

</td>
</tr>
<tr>
<td width="50%" valign="top">

![El sobre se abre y las tres cartas de la solución se dan la vuelta](docs/media/revelacion.webp)

**3. Acusa**<br />
Entra en la Sala de Acusación cuando estés seguro. Hay una sola oportunidad. Si aciertas, el sobre se abre y el caso es tuyo.

</td>
<td width="50%" valign="top">

![El manual del detective pasa sus páginas, con reglas y láminas interactivas](docs/media/manual.webp)

**¿Primera vez?**<br />
El manual del detective explica las reglas con láminas interactivas. Ábrelo desde *Handbook*, en el menú principal.

</td>
</tr>
</table>

## Las pruebas

**Seis sospechosos**

![Garaizar, Luka, David, Andrada, Antal y Bringas](docs/media/sospechosos.svg)

**Seis armas**

![Machete, tiza, teclado, cable, silla y destornillador](docs/media/armas.svg)

**Nueve habitaciones**

![CRAI, Baños, Cafetería, Laboratorios, DeustoTech, Aula E208, Sala de máquinas, Polideportivo y Decanato](docs/media/habitaciones.svg)

![](docs/media/hilo.svg)

## Dentro del expediente

![Secuencia inicial del juego: expediente confidencial, medalla con lupa y título Deusto Murder](docs/media/secuencia-inicial.webp)

| En el juego | Qué encontrarás |
|:--|:--|
| **Rivales con IA** | Cuatro niveles: *Rookie* juega al azar, *Detective* usa heurísticas, *Inspector* aplica lógica y *Mastermind* calcula probabilidades. |
| **Partidas en red** | Un jugador hace de anfitrión y los demás se unen por red local o Bluetooth. Admite espectadores, chat y emojis. |
| **Modo sin conexión** | Una persona contra uno, dos o tres detectives artificiales. Puedes guardar el caso y retomarlo. |
| **164 logros** | 44 familias con varios niveles, desde ganar en la primera ronda hasta proponer la peor sugerencia posible. |
| **Perfil y repeticiones** | Rango, estadísticas de tu carrera, historial de la partida y repeticiones. |
| **Secretos** | Hay cosas que este README no cuenta. |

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
