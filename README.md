# StillMind

Спокойное Android-приложение для цифрового минимализма: 30-дневный челлендж, фильтр уведомлений, экранное время и вечерний разбор.

## Возможности MVP

- **Челлендж** — настройка 30 дней, ежедневная отметка, чистая серия и кнопка «Нужна пауза».
- **Уведомления** — `NotificationListenerService` скрывает выбранные шумные приложения и сохраняет журнал для сводки.
- **Экран** — статистика `UsageStatsManager` за сегодня и 7 дней, вечерний разбор.
- **Пауза осознанности** — `AccessibilityService` перехватывает выбранные приложения, показывает короткий экран с дыханием и таймером и даёт закрыть приложение или открыть его на 5/15 минут.
- **Настройки** — ключ OpenAI в `EncryptedSharedPreferences`, демо-режим без ключа, разрешения, напоминания WorkManager, выбор языка и проверка обновлений по GitHub Releases.

Интерфейс доступен на русском, английском и немецком. Английский лежит в `app/src/main/res/values/strings.xml` как запасной язык Android, русский — в `values-ru`, немецкий — в `values-de`. В Настройках можно выбрать «Как в системе», Русский, English или Deutsch; выбор сохраняется после перезапуска.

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

APK: `app/build/outputs/apk/debug/app-debug.apk`. Текущую версию и кнопку «Проверить обновления» можно найти внизу экрана Настройки.

Локальная release-сборка без ключа даёт неподписанный APK. Для подписанного APK задайте переменные окружения `SIGNING_KEYSTORE_PATH`, `SIGNING_KEYSTORE_PASSWORD`, `SIGNING_KEY_ALIAS` и `SIGNING_KEY_PASSWORD`, затем выполните `./gradlew assembleRelease`. Готовый файл: `app/build/outputs/apk/release/app-release.apk`.

## Подпись релизного APK

Постоянный ключ нужен, чтобы новые APK ставились поверх предыдущих и Google Play Protect не блокировал сборку из-за случайного debug-ключа. Keystore создаётся один раз и хранится вне репозитория. Файлы `*.jks` и `*.keystore` в git не попадают.

1. Создайте keystore (запомните пароль и alias, сохраните файл в надёжном месте). Современный `keytool` пишет PKCS12: пароль ключа должен совпадать с паролем хранилища.

```bash
keytool -genkeypair -v \
  -keystore stillmind-release.jks \
  -alias stillmind \
  -keyalg RSA \
  -keysize 2048 \
  -validity 10000
```

2. Закодируйте keystore в base64 одной строкой:

```bash
base64 -w 0 stillmind-release.jks > stillmind-release.jks.b64
```

На macOS: `base64 -i stillmind-release.jks | tr -d '\n' > stillmind-release.jks.b64`.

3. В репозитории GitHub откройте **Settings → Secrets and variables → Actions** и добавьте секреты:

- `SIGNING_KEY_BASE64` — содержимое файла `stillmind-release.jks.b64`
- `SIGNING_KEYSTORE_PASSWORD` — пароль хранилища
- `SIGNING_KEY_ALIAS` — alias ключа, например `stillmind`
- `SIGNING_KEY_PASSWORD` — пароль ключа; для PKCS12 укажите тот же пароль, что и у хранилища

После этого workflow на `main` и при ручном запуске собирает подписанный `StillMind-v1.0.<номер>.apk` и публикует GitHub Release `v1.0.<номер>`. Пока секреты не заданы (в том числе на pull request), CI по-прежнему собирает debug APK.

## Установка на Pixel

1. Скачайте APK из GitHub Release `v1.0.<номер>` (файл `StillMind-v1.0.<номер>.apk`) или артефакт Actions. Пока секреты подписи не заданы, используйте артефакт `StillMind-v1.0.<номер>-debug-apk` (внутри файл `StillMind-v1.0.<номер>-debug.apk`) или соберите APK локально.
2. Разрешите установку из неизвестных источников для файлового менеджера / браузера.
3. Откройте APK и установите StillMind. Более новый `versionCode` ставится поверх предыдущей сборки, если APK подписан тем же ключом.
4. В приложении выдайте доступ к уведомлениям и статистике использования, на Android 13+ разрешите показ уведомлений.
5. Для паузы осознанности откройте вкладку «Экран», включите паузу, выберите приложения и разрешите службу StillMind в настройках спецвозможностей. Если APK установлен вручную, сначала в сведениях о приложении выберите «Разрешить ограниченные настройки».
6. При желании сохраните ключ OpenAI в Настройках и нажмите «Проверить ключ». Без ключа работает демо-режим.
7. Язык интерфейса можно сменить в Настройках: системный, русский, английский или немецкий.
8. Чтобы узнать о новой сборке, откройте Настройки и нажмите «Проверить обновления». Приложение сравнит установленную версию с последним GitHub Release и предложит скачать APK.

## Стек

Kotlin, Jetpack Compose, Material 3, Room, DataStore, EncryptedSharedPreferences, WorkManager, OkHttp. `minSdk 26`, `targetSdk 35`.
