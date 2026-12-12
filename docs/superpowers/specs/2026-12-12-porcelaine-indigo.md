# Porcelaine & Indigo

Replace Carnet lagon in the native Android shell. Use warm porcelain (#FAF7F1) and indigo (#403698) in light mode, midnight blue (#191A2A) and periwinkle (#C9BFFF) in dark mode, with dusty rose as a small accent. Use a softer primary container for the featured island card and its primary-color icon tile. Prefer familiar, short labels: “Tes outils”, “L’îlot”, “Tes raccourcis à portée de main”. Keep readable typography, clean icons, flatter settings groups and an intentional three-card hierarchy on the home screen.

Change presentation only: no route, permission, gesture, feature priority, layout preference, island overlay style selected by the user, or signing changes. Build on the branch that already contains stopwatch, timer, charging and alarm improvements. Do not publish a release as part of this design change.

A theme-token refit plus changes to shared native components gives a coherent look across screens. A wallpaper-dependent palette can repeat the rejected greens, and a pixel rewrite of each screen would risk unrelated behavior. Retain the current option behavior and stable release.

Approved visual: the light/dark Porcelaine & Indigo concept shared and approved on 12 December. The concept grouped example surfaces for illustration; routes and placement of the Activities section remain unchanged.

Verification: unit checks for exact default palettes and at least 4.5:1 semantic contrast on critical text/interactive colors; assemble the APK and Android tests; check native rendering if a device boots.
