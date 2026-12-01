# Сборка SoundFlow 1.2.0

## На компьютере в VS Code
1. Откройте папку `SoundFlow`, в которой лежит `gradlew.bat`.
2. Нужны JDK 17 или 21 (`JAVA_HOME`), Android SDK 35 и `build-tools 35.0.0`. Путь к SDK задайте через `ANDROID_HOME` либо локальный `local.properties`: `sdk.dir=путь-к-SDK` (на Windows используйте прямые слеши `C:/Users/.../Android/Sdk`).
3. Нажмите `Ctrl+Shift+B`: задача сборки по умолчанию **`SoundFlow: Build release`** запускает `assembleRelease`.
4. Результат: `app/build/outputs/apk/release/`. Для отладочной сборки (`app/build/outputs/apk/debug/app-debug.apk`) доступна задача **`SoundFlow: Build debug APK`**.

В терминале PowerShell из корня проекта:
```powershell
.\gradlew.bat --no-daemon
```
*(По умолчанию выполняется `:app:assembleRelease`; для debug укажите `assembleDebug`.)*

Linux / macOS:
```bash
chmod +x gradlew
./gradlew --no-daemon
```

Локальная сборка `assembleRelease` без переменных подписи (`SOUNDFLOW_KEYSTORE` и др.) создаёт неподписанный APK. Для устанавливаемого подписанного релиза используйте собственный ключ или настроенный GitHub Actions.

## Через GitHub Actions
При пуше в `main` workflow `.github/workflows/build-apk.yml` автоматически соберёт и проверит подписанный `SoundFlow-1.2.0.apk`, создаст тег `v1.2.0` и опубликует Release с контрольной суммой SHA-256. Подробности: [GITHUB-RELEASE-RU.md](GITHUB-RELEASE-RU.md).

```powershell
git add -A
git commit -m "SoundFlow 1.2.0"
git push origin main
```

Каждый следующий выпуск: увеличьте `versionCode` и `versionName` в `app/build.gradle`.

## Подпись и обновления
Для обновления установленного релиза сохраняйте пакет `com.farika.soundflow` и прежний release-ключ. Локальный debug APK использует пакет `com.farika.soundflow.dev` и отдельную подпись, поэтому устанавливается параллельно.
