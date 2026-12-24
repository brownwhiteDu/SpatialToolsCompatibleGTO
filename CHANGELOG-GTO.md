# GregTech Odyssey support: changelog

This fork adds support for **GregTech Odyssey (GTO) 0.6.0-dev33** to Spatial Tools Compatible.
Before this change the mod crashed during startup in a GTO pack. It is based on upstream **1.12.2**,
which is the newest public source, and is versioned **1.12.2-gto**.

## The crash this fixes

```
Mod 'spatialtoolscmp' encountered an error in a deferred task:
java.lang.VerifyError: Bad type on operand stack
  net/oktawia/spatialtoolscmp/compat/gtceu/v8/GTCEuReplacerExtension.restoreMachineFacing(...)
  Type 'com/gregtechceu/gtceu/api/machine/MetaMachine' (current frame, stack[2]) is not assignable to
  'net/minecraft/world/level/block/entity/BlockEntity'
```

**Cause:** GTO ships its own GregTech fork (`gtceu 26.11.26`). It is built on the **7.x** machine model,
where a `MetaMachine` sits inside a `MetaMachineBlockEntity`. Its version number starts with 26, though, so
`GTCEuVersion` decided it was GregTech 8 or newer and loaded the `v8` layer. That layer treats `MetaMachine`
as a block entity (the 8.x rewrite), which the JVM rejects when it verifies the class.

The `v7` layer can't be used unchanged either. GTO also replaced LDLib sync with its own `datasynclib`
and reworked multiblock and pipe bookkeeping, so the 7.x code refers to classes and methods that GTO no
longer has.

## What's new

### 1. GTO detection (`GTCEuVersion`)
- New `GTCEuVersion.IS_GTO` flag. It is true when GregTech is loaded together with `gtocore`.
- When `IS_GTO` is set, `IS_8_OR_NEWER`, `IS_LEGACY` and `UNKNOWN` are all false, so the 26.x version
  number no longer selects the 8.x layer.
- The log now says `Detected GregTech Odyssey's GregTech <version>, using GTO compatibility layer`.
- Escape hatch: `-Dspatialtoolscmp.gtceu.noGto=true` turns detection off, so the normal version rules apply.

### 2. A dedicated GTO layer (`src/gtceugto`, package `compat.gtceu.gto`)
This is a new source set next to `gtceu7` and `gtceu8`. It starts as a copy of the 7.x layer and is
compiled against GTO's own GregTech jar, so every call is checked against the API that actually runs.
`GTCEuBridgeLoader.load(...)` takes a third class name and picks it when `IS_GTO` is set, for both the
common bridge (`GTCEuCompat`) and the client bridge (`GTCEuClientCompat`).

### 3. New helper `GtoApi`
- `syncAll(ISync)` resends all synced fields through GTO's datasynclib (`syncAllToClient()`).
  It replaces LDLib's `getSyncStorage().markAllDirty()`.
- `statesCovering(MultiblockWorldData, positions)` finds the multiblocks that include any of the given
  blocks. It looks them up per chunk with `getControllersInChunk` and `inStructure`.
- `allStates(MultiblockWorldData)` returns every multiblock GTO tracks in a level.
- `setFlipped(controller, flipped)` sets a controller's flipped flag, which has no public setter in GTO.

## Fixes, by feature

| Feature | GTCEu 7.x call | GTO replacement |
| --- | --- | --- |
| Multiblock re-check after paste, replace, or removal | `MultiblockWorldSavedData` | `MultiblockWorldData` (same `getOrCreate`, `addMapping`, `removeMapping`, `addAsyncLogic`) |
| Finding the multiblocks a replace touched | `mapping.values()` + `isPosInCache(pos)` | per-chunk `getControllersInChunk` + `inStructure(pos.asLong())`, which is faster too |
| Re-forming a multiblock | `state.setError(UNINIT_ERROR)` | removed; GTO has no pattern errors, so dropping the mapping and `addAsyncLogic` is enough |
| Restoring a mirrored multiblock | `setFlipped(...)` | `GtoApi.setFlipped` |
| Machine, cover and pipe sync after paste | `getSyncStorage().markAllDirty()` | `GtoApi.syncAll` (`syncAllToClient`) |
| Machine and cover updates | `notifyBlockUpdate()`, `markDirty()` | `notifyNeighborsUpdate()`, `onChanged()` |
| Pipe updates | `pipe.onChanged()` | `pipe.setChanged()` |
| Pipe network replace (Spatial Replacer) | `getNetFromPos(pos)`, `getAllNodes()` keyed by `BlockPos` | `getNetFromPos(pos, pos.asLong())`; node keys are packed longs (`BlockPos.of`) |
| Machine ownership when replacing | `markDirty()` / `notifyBlockUpdate()` | `onChanged()` / `notifyNeighborsUpdate()` |
| "Storage not empty" check | `NotifiableFluidTank.isEmpty()` | GTO stores fluids in `NotifiableInventory<AEFluidKey>`; checked slot by slot with `amountAt(i)` |
| Fluid tank lock after paste | re-applies `NotifiableFluidTank` filter | not needed: GTO saves the locked key and rebuilds the filter in `onMachineLoad()` |
| Machine render state after paste | `MachineRenderState` | removed; GTO machines have no render state (the NBT is still copied) |
| Pipe ghost preview and Spatial Piper preview | `IPipeNode` + `GTModelProperties` model data | `PipeBlockEntity`; GTO's `PipeBlockRenderer` reads connections from the block entity, so model data passes through unchanged |

## Build changes
- `build.gradle` has a new `gtceugto` source set. It is packed into the jar, added to dev runs, and
  passed to `reobfJar` and spotless like the other two layers.
- GTO's jars come from a local `libs/gto` folder through a `flatDir` repository and are `fg.deobf`'d.
  GTO isn't published on any maven, and the jars are not committed. The build stops with a clear
  message if they are missing.
- GTO's jars are Java 21 class files, so `compileGtceugtoJava` uses a JDK 21 compiler with `--release 17`.
  The mod itself still targets Java 17.
- New properties `gto_gtceu_version` and `gto_datasynclib_version`. `mod_version` is now `1.12.2-gto`.

## Known limitations
- Upstream 1.12.3 and 1.12.4 aren't public, so their changes aren't in this fork. A patched 1.12.4 jar
  with the same GTO fix is available separately (`spatialtoolscmp-1.12.4-gto.jar`).
- Machine render state isn't restored on GTO, because GTO doesn't have that concept.
- Built for GTO 0.6.0-dev33 (`gtceu 26.11.26`, `datasynclib 26.11.2`). A future GTO release that changes
  these APIs again may need small updates in `src/gtceugto`.

## How it was checked
- `src/gtceugto` and the changed `compat/gtceu` classes compile against GTO 0.6.0-dev33's own `gtceu`,
  `datasynclib`, `ldlib` and `ae2` jars and Forge 47.4.29.
- The compiled classes were remapped to the runtime (SRG) names and checked against those jars. Every
  class, method and field reference resolves, and an ASM bytecode verifier passes on every method.
  That verifier would have caught the original `VerifyError`.
- The full Gradle build hasn't been run here, because ForgeGradle's repositories weren't reachable. It
  also hasn't been tested in-game yet.
