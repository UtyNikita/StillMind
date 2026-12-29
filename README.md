# StillMind

Спокойное Android-приложение для цифрового минимализма: 30-дневный челлендж, фильтр уведомлений, экранное время и вечерний разбор.

## Возможности MVP

- **Челлендж** — настройка 30 дней, ежедневная отметка, чистая серия и кнопка «Нужна пауза».
- **Офлайн-альтернативы** — банк спокойного досуга на вкладке «Челлендж»: готовые занятия на 5, 15 и 30+ минут, свои варианты, случайный выбор без мгновенного повтора и счётчик сегодняшних переключений. На паузе осознанности можно сразу взять предложенную альтернативу.
- **Протокол возврата** — на вкладке «Челлендж» можно заранее набросать правила возврата сервисов по трём вопросам цифрового минимализма. До 30-го дня карточка остаётся черновиком, с 30-го дня подсвечивает готовность к разбору. Правила копируются одним касанием; без ключа OpenAI проверка правил работает локально и отличает расплывчатые формулировки от конкретного порядка использования.
- **Уведомления** — `NotificationListenerService` скрывает выбранные шумные приложения и сохраняет журнал.
- **Дайджест уведомлений** — скрытые уведомления копятся в очереди и приходят в выбранное время одной спокойной сводкой. Если задан ключ OpenAI, `gpt-4o-mini` собирает краткий разбор на языке приложения; без ключа или при ошибке сети остаётся локальная сводка по приложениям.
- **Тихие часы** — окна фокуса и сна по дням недели. Пока окно активно, лишние уведомления скрываются и при включённом дайджесте попадают в очередь. На паузе осознанности видно, до какого времени длятся тихие часы.
- **Экран** — статистика `UsageStatsManager` за сегодня, графики экранного времени за 7 и 30 дней с локальным кэшем истории и вечерний разбор. Карточка «Еженедельный ИИ-отчёт» собирает среднее, тренд к прошлой неделе, паузу осознанности, офлайн-альтернативы и триггеры: `gpt-4o-mini` или локальный текст на языке приложения.
- **Триггеры срывов** — одно касание на вкладке «Экран» или на паузе осознанности записывает скуку, усталость, стресс, привычку или прокрастинацию. Карточка показывает сегодняшние отметки, главный триггер за 7 дней и пиковое время суток. Вечерний разбор учитывает эти записи: `gpt-4o-mini` или локальный демо-текст называют главный триггер и предлагают спокойную контрпривычку.
- **Пауза осознанности** — `AccessibilityService` перехватывает выбранные приложения, показывает короткий экран с дыханием и таймером и даёт закрыть приложение или открыть его на 5/15 минут.
- **Настройки** — карточка ИИ показывает источник («Сервер StillMind», «Ваш собственный ключ» или «Офлайн-режим») и, при работе через сервер, оставшиеся запросы на сегодня и время сброса. Личный ключ OpenAI хранится в `EncryptedSharedPreferences` и находится в свёрнутом разделе «Дополнительно»: его можно сохранить, заменить или удалить, видна безопасная маска вида `sk-...abcd`. Ключ необязателен и имеет приоритет над сервером StillMind. Разрешения, напоминания WorkManager, выбор языка и проверка обновлений по GitHub Releases тоже находятся в Настройках.
- **План** — сезонный и недельный план качественного досуга по Кэлу Ньюпорту. Сезоны: зима/весна (1 января — 30 апреля), лето (1 мая — 31 августа) и осень (1 сентября — 31 декабря). На сезон можно задать 2–4 цели со стратегиями и прогрессом, провести итоги сезона с `gpt-4o-mini` или локальным текстом, разложить досуг по дням недели, взять занятие из банка офлайн-альтернатив и получить черновик недели. Напоминание о планировании по умолчанию приходит в воскресенье в 19:00 и открывает вкладку «План».
- **Виджет** — минималистичная карточка на домашнем экране Pixel: день 30-дневного челленджа, экранное время за сегодня, плашка тихих часов и ближайший блок досуга на сегодня либо одна офлайн-альтернатива. Касание открывает StillMind, кнопка обновления выбирает другую альтернативу без открытия приложения. Виджет следует языку приложения (русский, английский, немецкий).
- **Коуч** — чат на кнопке с сердцем на всех вкладках и с паузы осознанности. Коуч опирается на краткую сводку челленджа, экранного времени, пауз, триггеров и плана, отвечает на языке приложения и может предложить изменения, которые пользователь подтверждает кнопкой. Это ИИ, а не врач. Без ключа работает локальный режим с вопросами для размышления. Вечерняя проверка выключена по умолчанию.
- **Первый запуск** — введение объясняет цифровой минимализм, основные функции, план и то, какие сводки уходят в ИИ. Если в сборке задан сервер StillMind, ИИ работает сразу без ключа, и шаг с API-ключом не показывается. Если URL сервера пустой, шаг с необязательным ключом остаётся. Можно выбрать язык, выдать разрешения по одному, включить тихие часы и дайджест, заполнить сезонный и недельный план и начать 30-дневный челлендж вручную или вместе с коучем. Существующие установки видят короткий экран «Что нового». Введение можно открыть снова в Настройках.

Интерфейс доступен на русском, английском и немецком. Английский лежит в `app/src/main/res/values/strings.xml` как запасной язык Android, русский — в `values-ru`, немецкий — в `values-de`. В Настройках можно выбрать «Как в системе», Русский, English или Deutsch; выбор сохраняется после перезапуска. Сообщения, тосты и уведомления следуют выбранному языку приложения, даже если язык системы другой.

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
6. Если в сборке задан `STILLMIND_PROXY_URL`, ИИ работает через сервер StillMind без личного ключа. Свой ключ OpenAI можно сохранить в Настройках, в разделе «Дополнительно»: он имеет приоритет. Без ключа и без URL сервера работает офлайн-режим.
7. На вкладке «Уведомления» можно включить дайджест, выбрать время доставки (по умолчанию 18:00) и собрать сводку вручную. Тихие часы по умолчанию выключены: после включения работают окна «Утренний фокус» (08:00–13:00, пн–пт) и «Сон / ночь» (22:30–08:00).
8. Язык интерфейса можно сменить в Настройках: системный, русский, английский или немецкий.
9. Чтобы узнать о новой сборке, откройте Настройки и нажмите «Проверить обновления». Приложение сравнит установленную версию с последним GitHub Release и предложит скачать APK.
10. На домашнем экране Pixel зажмите пустое место, откройте «Виджеты», найдите StillMind и поставьте карточку 4×2. Её можно уменьшить до 3×2 или 2×2.
11. На вкладке «План» задайте сезонные цели и разложите досуг по дням недели. Напоминание о планировании можно выключить или перенести на другой день и время.

## StillMind AI proxy

The Android app can call AI without a personal OpenAI key. The owner runs a small proxy from `server/` on a VPS. The OpenAI key stays in `/opt/stillmind-proxy/.env` and is never packed into the APK.

When `STILLMIND_PROXY_URL` is empty, the app behaves as before: a personal key talks to OpenAI directly, otherwise local fallbacks are used. When the URL is set and the user has no personal key, the app registers an anonymous device token, stores it in EncryptedSharedPreferences, and sends chat requests to `POST /v1/chat`. Settings reads remaining daily requests from `GET /v1/quota` and from `X-StillMind-Remaining` / `X-StillMind-Limit` / `X-StillMind-Reset` on chat responses, then caches the last values. A personal key still takes priority.

The proxy always uses `gpt-4o-mini` with server-side temperature and `max_tokens`. It enforces per-device daily request and token limits, a per-IP rate limit, a global daily token/USD budget, and a maximum input size. Request logs keep feature, status, and token counts, not message text. Daily-limit and unreachable-server errors fall back to local replies and show localized EN/RU/DE messages.

### Server layout

- `server/` — FastAPI app, tests, Dockerfile, `docker-compose.yml`
- Service name: `stillmind-proxy`
- Host publish: `127.0.0.1:8787`
- Docker network: `stillmind-internal`
- SQLite usage DB: `./data`

Copy `server/.env.example` to `.env` on the server. Required name: `OPENAI_API_KEY`. Optional limits and `APP_CLIENT_ID` are listed in that example. `APP_CLIENT_ID` is weak obfuscation, not authentication.

### HTTPS

If Caddy already owns ports 80/443, add `server/caddy/stillmind.snippet.caddy` to that Caddyfile yourself and connect the existing Caddy container to `stillmind-internal`. Do not change other apps from this repository.

If ports 80/443 are free, use the standalone files `server/caddy/Caddyfile.standalone` and `server/caddy/docker-compose.caddy.yml`.

### Deploy

`.github/workflows/deploy-proxy.yml` runs server tests, then rsyncs `server/` to `/opt/stillmind-proxy` and runs `docker compose up -d --build`. It skips when `SERVER_HOST`, `SERVER_USER`, or `SERVER_SSH_KEY` are missing, and refuses to start if `/opt/stillmind-proxy/.env` is absent. Optional secrets: `SERVER_PORT`, `SERVER_SSH_KNOWN_HOSTS`.

Build the APK with the proxy URL:

```bash
./gradlew assembleDebug -PSTILLMIND_PROXY_URL=https://stillmind.example.com
# or
STILLMIND_PROXY_URL=https://stillmind.example.com ./gradlew assembleDebug
```

In GitHub, set the Actions variable or secret `STILLMIND_PROXY_URL` (and optional `STILLMIND_APP_CLIENT_ID`) before rebuilding the APK. Also set a usage limit in the OpenAI dashboard.

Local server tests:

```bash
cd server
python3 -m venv .venv
. .venv/bin/activate
pip install -r requirements.txt
pytest
```

## Стек

Kotlin, Jetpack Compose, Material 3, Room, DataStore, EncryptedSharedPreferences, WorkManager, OkHttp. `minSdk 26`, `targetSdk 35`.
