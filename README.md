# StillMind

Спокойное Android-приложение для цифрового минимализма: 30-дневный челлендж, фильтр уведомлений, экранное время и вечерний разбор.

## Возможности MVP

- **Челлендж** — настройка 30 дней, ежедневная отметка, чистая серия и кнопка «Нужна пауза».
- **Уведомления** — `NotificationListenerService` скрывает выбранные шумные приложения и сохраняет журнал для сводки.
- **Экран** — статистика `UsageStatsManager` за сегодня и 7 дней, вечерний разбор.
- **Настройки** — ключ OpenAI в `EncryptedSharedPreferences`, демо-режим без ключа, разрешения и напоминания WorkManager.

Интерфейс по умолчанию на русском. Все пользовательские строки лежат в `app/src/main/res/values/strings.xml`.

## Сборка

Требования: JDK 17, Android SDK 35.

```bash
./gradlew testDebugUnitTest
./gradlew assembleDebug
```

Номер сборки задаётся свойством `-PbuildNumber=<N>` или переменной окружения `BUILD_NUMBER`. Без них локальная сборка получает `1`, версию `1.0.1` и `versionCode` 1. GitHub Actions передаёт `github.run_number`, поэтому каждое обновление получает следующий номер: `1.0.2`, `1.0.3` и так далее.

```bash
./gradlew assembleDebug -PbuildNumber=42
```

APK: `app/build/outputs/apk/debug/app-debug.apk`. Текущую версию можно посмотреть внизу экрана Настройки.

## Установка на Pixel

1. Скачайте артефакт `StillMind-v1.0.<номер>-debug-apk` из GitHub Actions (внутри файл `StillMind-v1.0.<номер>-debug.apk`) или соберите APK локально.
2. Разрешите установку из неизвестных источников для файлового менеджера / браузера.
3. Откройте APK и установите StillMind. Более новый `versionCode` ставится поверх предыдущей сборки.
4. В приложении выдайте доступ к уведомлениям и статистике использования, на Android 13+ разрешите показ уведомлений.
5. При желании сохраните ключ OpenAI в Настройках и нажмите «Проверить ключ». Без ключа работает демо-режим.

## Стек

Kotlin, Jetpack Compose, Material 3, Room, DataStore, EncryptedSharedPreferences, WorkManager, OkHttp. `minSdk 26`, `targetSdk 35`.
