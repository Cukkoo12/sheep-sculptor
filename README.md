# Sheep Sculptor

A **Minecraft 1.21.1 (Fabric)** mod that lets you freeze sheep and sculpt, extend, and paint their wool voxel by voxel, similar to *Chisels & Bits*.

## Showcase

https://www.youtube.com/watch?v=fiTOzehCj6A

![Sculpted Sheep](https://raw.githubusercontent.com/Cukkoo12/sheep-sculptor/main/media/koyun.png)

![Voxel Sculpting](https://raw.githubusercontent.com/Cukkoo12/sheep-sculptor/main/media/kesme.png)

![Radial Brush Menu](https://raw.githubusercontent.com/Cukkoo12/sheep-sculptor/main/media/menu.png)

## Features
- **Voxel Wool Sculpting:** Carve body, head, and all 4 legs with exact vanilla `sheep_fur.png` textures and animations preserved.
- **Unlimited Wool Building:** Add wool back or extend beyond the vanilla sheep silhouette with natural wool shade variation.
- **Regional Painting:** Paint individual voxels with any dye color.
- **Radial Brush Menu:** Hold **Middle Click** to pick from 8 brush shapes (*Single, Cube, Sphere, H. Line, V. Line, Plane, Tunnel, Cross*), plus adjustable **Size (1-4)** and **Length (1-6)**.
- **Full Persistence & Multiplayer:** Saves to NBT and syncs over Fabric networking.
- **Languages:** English (`en_us`) & Turkish (`tr_tr`).

## Controls
| Action | Control |
| :--- | :--- |
| Freeze / Unfreeze sheep | **Stick** + Right-Click |
| Toggle sculpt mode | **Sneak + Shears** + Right-Click |
| Carve wool | **Shears** + Right-Click |
| Add wool | **Any Wool Block** + Right-Click |
| Paint wool | **Any Dye** + Right-Click |
| Open brush wheel | Hold **Middle Click** (with Shears, Wool, or Dye) |
| Adjust brush size / length | **Scroll / L-Click** (Size), **Shift + Scroll / R-Click** (Length) |

## Building
Requires **Java 21** and **Fabric API** (`1.21.1`).

~~~bash
./gradlew build
~~~

The compiled `.jar` will be in `build/libs/`.

## License
Licensed under the [MIT License](LICENSE).