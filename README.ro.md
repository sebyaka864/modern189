# modern189 — Forge 1.8.9 pe Java 25

*English: [README.md](README.md)*

Scop: Forge 1.8.9 (11.15.1.2318) pe Java modern, în stilul Cleanroom (LWJGL 3, librării noi),
cu mod-urile 1.8.9 existente funcționale. Forge **nu** e rescris: un Java agent corectează
bytecode-ul la încărcare.

## Folosire

```powershell
python tools/setup.py          # descarcă Minecraft 1.8.9, Forge, librării, assets în run/
./tools/build.ps1              # compilează build/boot.jar (bootstrap + agent)
./tools/build-testmod.ps1      # opțional: mod de test în run/game/mods
./tools/launch.ps1             # pornește clientul (log: run/last-launch.log, run/game/logs/)
```

Cerințe: JDK 25, Python 3.

## Ce e rezolvat (etapa 1)

| Problemă pe Java 25 | Fix | Unde |
|---|---|---|
| LaunchWrapper cere `URLClassLoader` ca app loader | `Boot` încarcă jocul într-un `URLClassLoader` propriu | `Boot.java` |
| `System.setSecurityManager` aruncă excepție | apel redirecționat la no-op | `Agent` / `Hooks.setSecurityManager` |
| `java.util.jar.Pack200` eliminat (patch-urile binare Forge) | remap global la commons-compress + hook pentru `unpack` (output doar la close, unwrap greșit al LZMA) | `Remaps`, `Hooks.unpackPack200` |
| `sun.reflect.FieldAccessor` (`@ObjectHolder`) | scriere în static final prin `jdk.internal.misc.Unsafe` | `FinalFields`, `Hooks.objectHolderInvoke` |
| `EnumHelper` (ReflectionFactory, `Field.modifiers`) | constructor enum prin trusted `Lookup`, cache-uri `Class` golite | `Hooks.enumMake` / `cleanEnumCache` |

Verificat: Forge încarcă 825 patch-uri binare, trece prin toate etapele, meniul principal și o lume
single-player funcționează; modul de test (`testmod/`) trece testele `EnumHelper`.

## Etapa 2: LWJGL 3.3.6 (GLFW + OpenAL)

`./tools/build-shim.ps1` construiește `build/lwjgl2shim.jar`: API-ul LWJGL 2 (Display, Keyboard, Mouse,
GLContext, GLU, ...) peste LWJGL 3. Bază: [legacy-lwjgl3](https://github.com/Zarzelcow/legacy-lwjgl3)
(Zarzelcow, după MC-LWJGL3 de gudenau; LGPL-2.1, părțile din LWJGL 2 BSD), importat cu
`tools/import_shim.py` și adaptat pentru Forge: `Display` rescris în Java, `Drawable`/`SharedDrawable`
pentru splash-ul Forge, fără Kotlin/javassist. Agentul (`Lwjgl3Compat`) adaugă în clasele LWJGL 3
numele LWJGL 2 (`glGetFloat` → `glGetFloatv`, `alSourceStop` → `alSourceStopv`, ...), `AL.create()`
și `glShaderSource(int, ByteBuffer)`.

`./tools/launch.ps1 -Lwjgl2` pornește varianta veche, pe LWJGL 2.9.4.

JVM: `-XX:+UseZGC -XX:+UseCompactObjectHeaders`, `-Xms` = `-Xmx` (implicit 4G, `-Memory 6G` pentru altă valoare).

## Etapa 3: librării moderne

| Librărie | Înainte | Acum | Compatibilitate |
|---|---|---|---|
| Log4j | 2.0-beta9 (vulnerabil la Log4Shell) | 2.24.3 | `log4jshim` (vechiul `PatternLayout.createLayout`), remap `core.helpers` → `core.util`; în plus, `JndiLookup.lookup` întoarce mereu null |
| Guava | 17.0 | 33.4.0-jre | `guavashim` (`CheckedFuture`, `Futures.addCallback` fără executor etc.), `Objects.toStringHelper/firstNonNull` → `MoreObjects`, constantele `CharMatcher.X` → metodele `x()` |
| Netty | 4.0.23 | rămâne | vezi mai jos |

Redirecționările se fac la încărcare, în agent (`MethodRedirects.java`): se aplică și mod-urilor compilate cu API-urile vechi.
Modul de test e compilat intenționat cu Log4j beta9 și Guava 17 și verifică asta (`RESULT guava17 PASS`, plus o probă Log4Shell care trebuie să apară în log ca text simplu).

`tools/api_diff.py` arată ce membri folosesc jar-urile (MC, Forge, mod-uri) care lipsesc într-o versiune nouă a unei librării:
`python tools/api_diff.py com/google/common/ --consumers mod.jar --library guava-33.4.0-jre.jar`

**Netty rămâne 4.0.23**:
- Mojang a pus în `netty-1.8.8.jar` o clasă `io.netty.bootstrap.Bootstrap` modificată (blocklist de servere).
- În 4.1, clasele epoll sunt într-un modul separat.
- Multe mod-uri PvP/client umblă direct în pipeline-ul Netty, iar semantica s-a schimbat între 4.0 și 4.1.

Riscul de a strica mod-uri e mare, iar câștigul e mic: clientul nu folosește codec-urile afectate de CVE-urile mari.

## Etapa 4: compatibilitate cu mod-urile

Echivalentul ImagineBreaker + Fugue de la Cleanroom. Totul se face la încărcarea claselor; jar-urile mod-urilor nu se modifică.

| Ce fac mod-urile vechi | Crapă din | Ce face modern189 |
|---|---|---|
| `setAccessible(true)` pe clase interne JDK | Java 16 | deschide toate pachetele JDK la pornire (`ReflectionUnlock`) |
| `Field.class.getDeclaredField("modifiers")` | Java 12 | golește filtrele de reflecție ale JDK-ului |
| scriere în `static final` după ce scot `FINAL` | Java 18 | `Field.set*` e redirecționat; scrierea se face oricum (`ModCompat`) |
| `(URLClassLoader) ClassLoader.getSystemClassLoader()` | Java 9 | întoarce `URLClassLoader`-ul jocului |
| `sun.misc.BASE64Encoder/Decoder` | Java 9 | înlocuitor peste `java.util.Base64` |
| `javax.xml.bind.DatatypeConverter` | Java 11 | înlocuitor hex/base64 |
| `sun.reflect.Reflection.getCallerClass` | Java 9 | înlocuitor cu `StackWalker` |
| `sun.misc.Unsafe.defineClass` | Java 11 | `ClassLoader.defineClass` prin trusted lookup |
| `Thread.stop/suspend/resume` | Java 20 | `stop` → `interrupt()`, celelalte nu fac nimic |
| Mixin 0.7 (`MixinTweaker`) | Java 11 | `javax.annotation-api` pe classpath |

Verificat în joc:
- `testmod/` (12 teste);
- `mixintest/`, un mod care include Mixin 0.7.11 și aplică un mixin (`./tools/build-mixintest.ps1`, scos cu `-Remove`).

OptiFine 1.8.9 HD U M6_pre2 merge (meniu, lume, connected textures, ~1700 FPS în lumea de test).

Netestat încă: mixin-uri direct pe clasele Minecraft (au nevoie de refmap).

## Etapa 5: performanță și ajustări pentru client

Performanță:
- agentul citește o singură dată constant pool-ul fiecărei clase și sare peste clasele fără nimic de modificat (înainte, căutarea lua ~11% din pornire);
- jar-urile din `libraries/` nu mai sunt scanate de Forge ca mod-uri;
- pornirea până la meniu: 6,70 s → 6,42 s (mediana a 5 rulări, `tools/bench-startup.ps1`).

Ajustări (fiecare se poate opri din `config/modern189.properties`):
- **mouse cu polling rate mare** (mereu activ): mișcările consecutive se unesc într-un singur eveniment, așa că un mouse de 4000 Hz nu mai umple coada și nu mai pierde click-uri;
- **no hit delay** (`noHitDelay`): un swing în aer nu mai blochează atacul 10 tick-uri;
- **keybind-uri ca în 1.12+** (`betterKeybinds`): tastele ținute apăsate când se închide un GUI se aplică imediat;
- **bara de titlu după tema Windows** (`windowTheme`): întunecată sau deschisă, ca pe Cleanroom.

## Urmează

- pachete mari de mod-uri
- un mod separat cu ajustări (ca Fugue sau Patcher), fără să strice compatibilitatea
