title: For mod authors
group: Use it
about: What happens to Java 8 code on Java 25, and how to keep a mod working on both.

Build your mod as you always did: Java 8, Forge 1.8.9, LWJGL 2. It needs nothing from modern189.

## What is put right for you

| In a mod | Stopped working in | What modern189 does |
|---|---|---|
| `setAccessible(true)` on Java's own classes | Java 16 | Opens every package at the start |
| Finding `Field`'s `modifiers` | Java 12 | The field is found again |
| Writing a `static final` field | Java 18 | The write still happens |
| Casting the class loader to `URLClassLoader` | Java 9 | Gives the game's own loader |
| `sun.misc.BASE64Encoder` and `BASE64Decoder` | Java 9 | Replaced with the same behavior |
| `javax.xml.bind.DatatypeConverter` | Java 11 | Hex and base64 work |
| `sun.reflect.Reflection.getCallerClass` | Java 9 | Replaced |
| `Unsafe.defineClass` | Java 11 | Works |
| `javax.annotation`, which Mixin 0.7 needs | Java 11 | Included |
| `Thread.stop` | Java 20 | Interrupts the thread |
| `Thread.suspend` and `resume` | Java 20 | Do nothing |

LWJGL 2 calls keep their names and their results. `Mouse.getEventDWheel` is still 120 for one notch, and key codes are the old ones.

## Settings with one class

Forge 1.12's `@Config` is in modern189's Forge, with the same names:

```java
@Config(modid = "yourmod")
public class Settings {
    @Config.Comment("How far the light reaches.")
    @Config.RangeInt(min = 1, max = 16)
    public static int reach = 8;

    @Config.RequiresMcRestart
    public static boolean ores = true;
}
```

That is all. `config/yourmod.cfg` is read into the fields before `preInit`, and the Config button in the mod list opens a screen with them. Numbers, booleans, text, enums, arrays, maps and objects with fields of their own work.

- A change in the screen is in the field at once. `OnConfigChangedEvent` still tells you about it.
- After changing a field yourself, call `ConfigManager.sync("yourmod", Config.Type.INSTANCE)` to save it.
- A wrong value in the file never stops the game: a number becomes the nearest one allowed, anything else the default.

On another Forge the annotations do nothing and the fields keep their defaults, as long as you don't call `ConfigManager`. To need modern189, write `dependencies = "required-after:modern189"`.

A mod with the old `Configuration` and no screen gets a screen too. It reads its file at the start, so a change asks for a restart.

## Drawing next to a tooltip

Forge 1.12's `RenderTooltipEvent.PostText` is there too, on `MinecraftForge.EVENT_BUS`. It has the item, the lines and where they were drawn. The item is also known when another mod draws the tooltip, as long as it passes on the list from `ItemStack.getTooltip`.

Unlike in 1.12, lighting and depth are on again when it comes: turn them off to draw, and back on after. The other tooltip events of 1.12 are not there.

## Worth avoiding

- `System.exit` traps that use a `SecurityManager`. Java has none any more.
- JavaScript through Nashorn. Bring your own engine.
- Reading `java.version` and expecting it to start with `1.`

## Is modern189 there

```java
boolean modern = Loader.isModLoaded("modern189");
```

You should rarely need it. If your mod acts differently here than on Forge with Java 8, that is a bug of ours: [tell us](https://github.com/sebyaka864/corvid-client/issues).
