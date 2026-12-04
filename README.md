# Sheep Sculptor

Sheep Sculptor lets you freeze sheep and carve, build, or paint their wool voxel by voxel in Minecraft 1.21.1 (Fabric).

[![Sheep Sculptor Showcase](https://raw.githubusercontent.com/Cukkoo12/sheep-sculptor/main/media/video_thumb.png)](https://www.youtube.com/watch?v=fiTOzehCj6A)

**[Watch Showcase Video on YouTube](https://www.youtube.com/watch?v=fiTOzehCj6A)**

## Features
- Carve wool on the body, head, and all four legs while keeping vanilla textures and walking animations.
- Add wool back or extend past the default sheep shape with subtle wool shade variation.
- Paint individual voxels with any vanilla dye.
- Pick from 8 brush shapes (Single, Cube, Sphere, H. Line, V. Line, Plane, Tunnel, Cross) and adjust Size (1-4) and Length (1-6) using a radial menu.
- Saves to NBT and syncs in multiplayer.
- Includes English and Turkish translations.

![Voxel Sculpting](https://raw.githubusercontent.com/Cukkoo12/sheep-sculptor/main/media/kesme.png)

## Controls
| Action | Control |
| :--- | :--- |
| Freeze or unfreeze sheep | Right-click with a Stick |
| Toggle sculpt mode | Sneak + Right-click with Shears |
| Carve wool | Right-click with Shears |
| Add wool | Right-click with any Wool block |
| Paint voxels | Right-click with any Dye |
| Open brush menu | Hold Middle Click (with Shears, Wool, or Dye) |
| Change Size / Length | Scroll or Left-Click (Size), Shift + Scroll or Right-Click (Length) |

![Radial Brush Menu](https://raw.githubusercontent.com/Cukkoo12/sheep-sculptor/main/media/menu.png)

![Sculpted Sheep](https://raw.githubusercontent.com/Cukkoo12/sheep-sculptor/main/media/koyun.png)

## Building
Requires Java 21 and Fabric API (1.21.1).

~~~bash
./gradlew build
~~~

The compiled `.jar` will be in `build/libs/`.

## License
Licensed under the [MIT License](LICENSE).