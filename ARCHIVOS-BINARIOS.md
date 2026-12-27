# Archivos binarios no incluidos en este repositorio

El codigo de MobileQuest esta en este repositorio. Los archivos binarios
grandes no se subieron con el codigo; para compilar la APK completa hacen
falta estos archivos en sus rutas:

- `assets/hands/hand_landmark_full.tflite`
- `assets/hands/hand_landmark_lite.tflite`
- `assets/hands/hands.binarypb`
- `assets/hands/hands_solution_packed_assets.data`
- `assets/hands/hands_solution_simd_wasm_bin.data` (vacio)
- `assets/hands/hands_solution_simd_wasm_bin.wasm`
- `assets/hands/hands_solution_wasm_bin.wasm`
- `res/drawable/icon.png`

Son los assets de MediaPipe Hands 0.4 (Google, Apache License 2.0) y el
icono de la app. Se pueden anadir arrastrandolos a la web de GitHub en
"Add file > Upload files", respetando las carpetas de arriba.
