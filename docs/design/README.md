# Application icons and open-screen animations

In Settings → Appearance Settings → App Icons, you can select the following six icons. The ring light astral is the default for the first installation and upgrade of the old version.

| Icon | Identification of resources | Design of programs |
| --- | --- | --- |
| AI Sparkle | `sparkle` | C - Default |
| Live Dot | `dot` | A |
| Terminal Cursor | `cursor` | B |
| Listening Wave | `wave` | D |
| Open Ring | `open` | E |
| Classic Ear | `classic` | Original |

The icon will be synchronized to Android Desktop portal, recent missions, open screen and Flutter In-apply identification. Android 12 and above using the system open screen animation,Android 10/11 Use the same static icon. Both sets of open-screen resources are light and dark versions.

`app-icons/` Save six SVG designs. `splash-logo.svg` is the default open screen source file, and the other models use their respective SVGs directly. After modification, run the following command to regenerate light and dark static diagrams, animations, and open-screen backgrounds.

```sh
python3 scripts/generate_splash_animation.py
```

The animations totaled 900 ms, and six shared rotations, scaled rebounds, and blink keyframes. The generative script supports padding path, stroke edge, translation packet, and `0.4 0 0.2 1` segmentation slow. When adjusting the duration, update `windowSplashScreenAnimationDuration` in SVG and `values-v31/themes.xml` simultaneously.

The desktop adaptive icon foreground is located in `app/src/main/res/drawable-nodpi/launcher_logo*.png`, Flutter preview and the in-app icon is located in `ui/assets/common/app_icon_*.png`. The corresponding PNG for these two places is exported simultaneously when updating the graph.

```sh
./gradlew --no-daemon :app:processDevelopStandardDebugResources -Ptarget=lib/main_standard.dart
```
