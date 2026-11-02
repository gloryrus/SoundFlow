# Сборка SoundFlow 1.0.1

## На компьютере в VS Code
1. Распакуйте архив и откройте папку SoundFlow, в которой лежит gradlew.bat.
2. Нужны JDK 21 (JAVA_HOME), Android SDK 35 и build-tools 35.0.0. Путь SDK задайте через ANDROID_HOME либо локальный local.properties: sdk.dir=путь-к-SDK. На Windows в local.properties удобнее прямые слеши C:/Users/.../Android/Sdk.
3. Нажмите Ctrl+Shift+B: задача SoundFlow: Build APK запускает assembleDebug.
4. Результат: app/build/outputs/apk/debug/app-debug.apk. Первая сборка скачивает Gradle и зависимости.

В терминале PowerShell из корня проекта:
```powershell
.\gradlew.bat --no-daemon assembleDebug
```

Linux/macOS: chmod +x gradlew; ./gradlew --no-daemon assembleDebug.

Задача SoundFlow: Build release без переменных подписи создаёт НЕПОДПИСАННЫЙ APK. Для устанавливаемого release проще использовать уже настроенный GitHub Actions.

## Через GitHub
Скопируйте содержимое новой папки проекта в существующую рабочую папку репозитория, подтвердив замену файлов. Сначала сохраните собственные изменения. Не удаляйте .git и личный ключ подписи. Архив не содержит local.properties, ключей или паролей — существующий local.properties оставьте своим.

```powershell
git add .
git commit -m "SoundFlow 1.0.1: compact licenses and full source project"
git push origin main
```

Workflow автоматически создаст Release v1.0.1 и SoundFlow-1.0.1.apk при успешной сборке. Используются существующие четыре Repository secrets; создавать новый ключ не требуется. Подробности: GITHUB-RELEASE-RU.md.

Каждый следующий выпуск: увеличьте versionCode и versionName в app/build.gradle. Одна опубликованная версия соответствует одному commit: workflow не заменяет старый тег чужим commit.

## Подпись и обновления
Для обновления установленного release сохраняйте пакет com.farika.soundflow и прежний release-ключ. Локальный debug APK подписан другим ключом и не устанавливается поверх release как обновление. Не удаляйте приложение с данными только ради такой проверки.

## Ссылка на исходники
GitHub Actions встраивает в APK ссылку на точный commit текущего репозитория. Локально можно передать -PsoundflowSourceUrl=https://github.com/OWNER/REPO/tree/COMMIT либо SOUNDFLOW_SOURCE_URL. Если ссылка не задана, приложение не выдумывает её. При распространении обеспечьте получателям доступ к соответствующим исходникам и лицензиям; закрытая ссылка сама по себе этого не обеспечивает.
