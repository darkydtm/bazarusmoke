# Bazarusmoke

A survival mod for Minecraft Java Edition 1.20.1 and Forge 47.4.28. Build and
run it with JDK 17. On a dedicated server, put the same version of the mod JAR
in the server's `mods/` folder and in every connecting client's `mods/` folder.

## Build and run

```sh
./gradlew check build
./gradlew runGameTestServer
./gradlew runClient
./gradlew runServer
```

Release JARs are written to `build/libs/`. `runGameTestServer` runs the headless
Forge gameplay tests. `runServer` starts a development dedicated server; accept
the Minecraft EULA in `run/eula.txt` if prompted before starting it again.

Run `./gradlew runClient -PwithJei` to enable JEI and its MezzConfig dependency
in the development client. Leave off `-PwithJei` for headless runs.

## Playing

JEI is optional and only needed on the client to browse workstation operations.
With JEI 15.75.0.244 for Forge, install MezzConfig as well. You still place the
items in each workstation yourself.

- Craft parts using the vanilla recipe book. Batteries, boards, tanks, and coils
  have Copper, Iron, Gold, Diamond, and Netherite tiers. Use the Assembly
  Station to build or take apart a pod or cartridge. Batteries start charged.
- In the Liquid Mixer, combine a potion or water bottle with up to three doses
  of nicotine concentrate. Right-click a cartridge or a pod with the liquid
  bottle on the cursor to refill it. Right-click a pod with a compatible
  cartridge on the cursor to insert or swap it, or use an empty cursor to remove
  the installed cartridge.
- Press right-click with the device in hand to take a short puff immediately.
  Nicotine causes camera drag as you turn, starting with the first puff.
  Nicotine-free liquid has no camera drag. Smoke or vapor appears on release.
  At 1.25 seconds, the puff becomes long if you started with enough resources.
  Higher pod power produces denser clouds and stronger potion doses at a steep
  resource cost. Better batteries waste less charge, boards extend potion
  effects, coils last longer and give denser clouds, and tanks save liquid. Use `[` to
  lower power and `]` to raise it by default; both keys can be rebound in
  Controls. An optional screen shows exact readings. An empty tank allows up to
  three short dry hits before you need to vape with liquid again. Dry hits wear
  the coil, use battery charge, and cause black smoke, nausea, and damage.
- Put a battery or assembled pod and redstone in the Charger. Each charging
  cycle takes eight seconds and spends one redstone. Replace a spent coil to
  keep using the pod.
- Grow and dry tobacco to craft cigarettes. Right-click a fresh cigarette with
  an empty capsule on the cursor, then right-click it with a liquid bottle to
  soak the capsule. You can also install an already filled capsule. Use flint
  and steel on the cigarette in your inventory to light it. Village chests can
  contain disposables, which cannot be refilled or recharged.
