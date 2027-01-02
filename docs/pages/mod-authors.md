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

## Worth avoiding

- `System.exit` traps that use a `SecurityManager`. Java has none any more.
- JavaScript through Nashorn. Bring your own engine.
- Reading `java.version` and expecting it to start with `1.`

## Is modern189 there

```java
boolean modern = Loader.isModLoaded("modern189");
```

You should rarely need it. If your mod acts differently here than on Forge with Java 8, that is a bug of ours: [tell us](https://github.com/sebyaka864/corvid-client/issues).
