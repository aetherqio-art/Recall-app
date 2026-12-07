# Recall

Офлайн-приложение для Android с карточками, интервальными повторениями и мини-тестами. Работает на Android 8.0 (API 26) и новее.

- Стартовые колоды IELTS Vocabulary и SAT Math, собственные списки и пакетный импорт.
- Адаптивное расписание повторений, мини-тесты по слабым темам и статистика за 7 или 30 дней.
- Русский и английский интерфейс, светлая и тёмная темы. Данные сохраняются в Room на устройстве.

## Сборка

Понадобятся JDK 17, Android SDK Platform 35, Android SDK Build-Tools 35.0.0 и Gradle Wrapper из этого репозитория. Укажи путь к Android SDK через `ANDROID_HOME` либо открой проект в Android Studio, чтобы она записала путь в `local.properties`.

В Windows:

```powershell
.\gradlew.bat :app:testReleaseUnitTest :app:assembleDebug
```

В macOS или Linux:

```sh
./gradlew :app:testReleaseUnitTest :app:assembleDebug
```

APK для локальной проверки появится в `app/build/outputs/apk/debug/app-debug.apk`. Первый запуск Gradle загружает зависимости. Установленному приложению интернет не нужен.

## Подпись релиза

Для `:app:assembleRelease` задай переменные окружения `RECALL_KEYSTORE` (абсолютный путь к хранилищу) и `RECALL_SIGN_PASSWORD` (пароль хранилища и ключа с псевдонимом `recall`). Хранилище ключей и пароль хранятся отдельно.

Автор: @bezostanovvk.
