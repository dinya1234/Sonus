# Промт для отдельной сессии: Android-клиент Sonus

> Скопируй весь текст ниже в новую сессию разработки Android-приложения.
> Это самодостаточное задание: backend-репозиторий и его код для выполнения не нужны.

---

## 0. Роль

Ты — senior Android-разработчик. Твоя задача — спроектировать и поэтапно реализовать
нативное Android-приложение **Sonus** на Kotlin + Jetpack Compose для работы сотрудников
концертной площадки: просмотр своих концертов, управление мероприятиями и персоналом,
администрирование пользователей и мессенджер.

Backend уже частично реализован (Spring Boot, REST, JWT, WebSocket/STOMP). Ты работаешь
**только с перечисленным ниже API**. Не придумывай несуществующие эндпоинты, поля и
события. Если чего-то нет — делай заглушку/пустое состояние и явно помечай это в коде
и README.

Работай поэтапно: после каждого этапа — компилируемый проект, зелёные тесты и короткий
отчёт. Не переходи к следующему этапу без подтверждения.

---

## 1. Что строим

Приложение для сотрудников Sonus:

- вход/регистрация, хранение токенов, авто-refresh, выход;
- профиль сотрудника и его назначения на концерты;
- список доступных концертов и карточка концерта;
- для менеджеров: создание/редактирование концертов, смена статуса, управление персоналом;
- для администраторов: пользователи (флаги manager/blocked), все концерты, все чаты;
- для менеджеров: проходки, тайминг, импорт билетов и статистика концерта;
- для сканировщиков: сканирование билетов, проверка проходок, тайминг и статистика;
- мессенджер: личные и групповые чаты, история сообщений, отправка, управление группами.

Интерфейс — русский. Тёмная и светлая темы. Material 3.

---

## 2. Состояние backend

### 2.1. Реализовано и доступно

| Блок | Статус |
|---|---|
| Регистрация, логин, refresh, logout | Готово |
| JWT access + refresh, ротация refresh, отзыв сессий | Готово |
| Профиль `/users/me` | Готово |
| Справочник сотрудников `/users` (поиск + пагинация) | Готово |
| Мои назначения `/me/employments` | Готово |
| Видимые концерты и карточка концерта | Готово (список пагинирован) |
| CRUD концертов для менеджеров, смена статуса | Готово |
| Закреплённое описание концерта (`pinnedText`, `contacts`) | Готово |
| Назначения персонала на концерт | Готово |
| Админ: пользователи, флаги, все концерты | Готово |
| Админ: все чаты и их сообщения | Готово |
| Чаты: личные/групповые, участники, сообщения | Готово (REST, список пагинирован) |
| Read receipts, `unreadCount`, `lastMessage` | Готово |
| Редактирование и удаление сообщений | Готово |
| Вложения сообщений (загрузка/скачивание) | Готово |
| Аватар: загрузка/удаление/получение | Готово |
| WebSocket/STOMP и realtime-события чата | Готово (SimpleBroker; Redis pub/sub при масштабировании) |
| Typing-индикаторы и online-статусы в чатах | Готово (in-memory; Redis с TTL сессий и репером при `REDIS_ENABLED=true`) |
| Push-уведомления о новых сообщениях | Готово на backend (FCM HTTP v1, `PUSH_ENABLED`) |
| Сканирование билетов | Готово |
| Гостевые проходки (список + отметка прохода) | Готово |
| Тайминг концерта | Готово |
| Статистика билетов и проходок | Готово |
| Мерч: каталог, продажи, история, статистика | Готово (продажа идемпотентна) |
| Импорт билетов из JSON | Готово |
| Райдер: позиции, подтверждение, отметка закупок, завершение | Готово |
| Руководства по ролям (`/me/employments/{id}/guide`) | Готово |
| Дашборд по назначению (`/me/employments/{id}/dashboard`) | Готово |
| Документы концерта: файлы и табличные записи | Готово |
| CORS для REST (`CORS_ALLOWED_ORIGINS`) | Готово (белый список Origin, preflight без токена) |
| OpenAPI 3 / Swagger UI | Готово (`/swagger-ui.html`, `/v3/api-docs`) |
| S3/MinIO-хранилище файлов | Готово (`STORAGE_TYPE=s3`, по умолчанию `local`) |
| Ошибки в формате RFC 7807 | Готово |

### 2.2. Ещё НЕ реализовано на backend

Список пуст.

---

## 3. Технологический стек

Обязательно:

- Kotlin, minSdk 26, targetSdk актуальный, compileSdk актуальный;
- Jetpack Compose + Material 3, Navigation Compose;
- MVVM + однонаправленный поток данных (StateFlow, immutable UiState);
- Hilt (или Koin — выбери одно и обоснуй; предпочтительно Hilt);
- Retrofit 2 + OkHttp 4 + kotlinx.serialization (или Moshi; предпочтительно
  kotlinx.serialization с `Json { ignoreUnknownKeys = true }`);
- Coroutines + Flow;
- DataStore Preferences для настроек; EncryptedSharedPreferences или
  Android Keystore-backed хранилище для токенов;
- Coil для изображений;
- androidx.paging не обязателен: история сообщений грузится страницами вручную;
- JUnit5/4 + MockK + Turbine + kotlinx-coroutines-test для unit-тестов;
- Compose UI tests для ключевых сценариев.

Ограничения:

- без RxJava;
- без XML-разметки (кроме theme/splash при необходимости);
- без собственного самописного DI;
- без хранения токенов в обычных SharedPreferences/логах.

---

## 4. Архитектура и структура

Один модуль `app` (можно добавить `:core:network`, `:core:designsystem`, но не дроби
чрезмерно). Пакеты:

```text
sonus.android
├── app/                 Application, MainActivity, DI
├── core/
│   ├── network/         Retrofit, OkHttp, interceptors, ApiResult
│   ├── auth/            TokenStore, SessionManager, Authenticator
│   ├── error/           ProblemDetail, ErrorMapper, UiError
│   ├── ui/              theme, components, formatters
│   └── util/
├── data/
│   ├── remote/          ApiService, DTO
│   ├── local/           TokenStore, SettingsStore
│   └── repository/      AuthRepository, ConcertRepository, ...
├── domain/
│   ├── model/           доменные модели
│   └── usecase/         (по необходимости)
└── feature/
    ├── auth/
    ├── concerts/
    ├── concertdetail/
    ├── staff/
    ├── manager/
    ├── admin/
    ├── profile/
    └── chats/
```

Требования:

- DTO не выходят за пределы `data`; маппинг в доменные модели.
- Репозитории возвращают `Result<T>`/sealed `ApiResult<T>`, не бросают HTTP-исключения в UI.
- Экраны не знают про Retrofit и JSON.
- Один `ViewModel` на экран; события — через `Channel`/`SharedFlow`, состояние — `StateFlow`.
- Все строки — в `strings.xml`, никакого хардкода в Compose.
- Даты — ISO-8601 `Instant` (UTC) с бэка; форматирование в локальной зоне пользователя.

---

## 5. Доменная модель

### 5.1. Пользователь

Глобальных ролей `USER`/`EMPLOYEE` нет. Каждый зарегистрированный — сотрудник.
Есть три флага:

- `isAdmin` — полный доступ ко всему;
- `isManager` — может создавать концерты и управлять группами без привязки к концерту;
- `isBlocked` — вход запрещён, действия запрещены.

### 5.2. Роли на концерте (`ConcertRole`)

- `SCAN`
- `MERCH`
- `PHOTOGRAPHER`
- `CONCERT_ADMIN`
- `MANAGER`

Роль назначается на конкретный концерт через назначение (`Employment`).
`MANAGER` на концерте может назначать/снимать любые роли, кроме `MANAGER`.
Назначать/снимать `MANAGER` может только администратор.

### 5.3. Статусы

`ConcertStatus`: `DRAFT`, `PUBLISHED`, `CANCELLED`, `COMPLETED`.

Разрешённые переходы:

- `DRAFT → PUBLISHED`, `DRAFT → CANCELLED`
- `PUBLISHED → COMPLETED`, `PUBLISHED → CANCELLED`
- из `CANCELLED` и `COMPLETED` переходов нет.

Редактировать поля концерта можно только в `DRAFT`.
`ConcertStatus` не входит в тело создания/редактирования — только отдельный эндпоинт.

`EmploymentStatus`: `ACTIVE`, `COMPLETED`, `CANCELLED`.
Доступ к концерту даёт только `ACTIVE`. Удаление назначения = `CANCELLED`, запись
остаётся в истории.

`ChatType`: `PRIVATE`, `GROUP`.

---

## 6. Сеть и окружение

- База: `http://10.0.2.2:8080/api/v1/` для Android-эмулятора.
- Для физического устройства — IP машины разработчика, например `http://192.168.1.10:8080/api/v1/`.
- Base URL вынести в `BuildConfig`/gradle property, не хардкодить в коде.
- Заголовки:
  - `Content-Type: application/json`
  - `Accept: application/json`
  - `Authorization: Bearer <accessToken>` для всех защищённых запросов.
- Backend отдаёт JSON в camelCase, enum — строками в UPPER_SNAKE_CASE.
- Для браузерного клиента backend нужно поднять с `CORS_ALLOWED_ORIGINS=http://localhost:3000`
  (список через запятую, пусто — CORS выключен). Preflight `OPTIONS` не требует токена,
  cookies не используются — авторизация только заголовком `Authorization`.
  Если нужен заголовок `Content-Disposition` из ответа со скачиванием файла,
  он уже включён в `Access-Control-Expose-Headers`.
- Документация API: `http://<host>:8080/swagger-ui.html`, спецификация —
  `http://<host>:8080/v3/api-docs` (или `.yaml`). По умолчанию доступ только для `ADMIN`
  (Bearer-токен из `/api/v1/auth/login`, кнопка **Authorize** в Swagger UI);
  для локальной разработки backend поднимают с `OPENAPI_PUBLIC=true`.
  В спецификацию попадают только `/api/v1/**`.
- Хранилище файлов выбирается на backend (`STORAGE_TYPE=local|s3`). Для клиента ничего не меняется:
  загрузка файлов по-прежнему идёт multipart через REST бэкенда, скачивание — через те же эндпоинты.
  Прямые ссылки на S3/MinIO клиенту не выдаются, поэтому авторизация и лимиты размеров
  остаются на стороне backend. Presigned URL намеренно не добавлены: они изменили бы
  согласованный контракт загрузки.
- Инфраструктура backend (Redis, Prometheus/Grafana, JSON-логи, OTLP-трассировка, Docker Compose,
  CI, перенос файлов в S3) не добавляет эндпоинтов для мобильного клиента. `/actuator/**` и
  `/swagger-ui.html` — служебные адреса, в приложении их использовать не нужно.
- Все ID — UUID-строки.
- Время — ISO-8601, например `"2026-06-12T18:00:00Z"`.
- Логировать тела запросов/ответов с токенами **нельзя**. В debug-сборке маскировать
  `Authorization`, `accessToken`, `refreshToken`.

---

## 7. Аутентификация

### 7.1. Модель токенов

Ответ логина/регистрации/refresh:

```json
{
  "accessToken": "eyJ...",
  "refreshToken": "eyJ...",
  "tokenType": "Bearer",
  "expiresIn": 1800,
  "user": {
    "id": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
    "email": "ivan@example.com",
    "firstName": "Иван",
    "lastName": "Петров",
    "phone": "+79990000000",
    "avatarUrl": null,
    "isManager": false,
    "isAdmin": false,
    "isBlocked": false,
    "createdAt": "2026-01-10T09:00:00Z",
    "updatedAt": "2026-01-10T09:00:00Z"
  }
}
```

Правила:

- `expiresIn` — секунды жизни access-токена (по умолчанию 1800).
- Refresh-токен живёт 7 дней, при каждом refresh **ротируется**: старый становится
  недействителен, приходит новая пара.
- Повторное использование уже использованного refresh-токена отзывает **все** сессии
  пользователя. Поэтому refresh обязан быть **single-flight**: параллельные 401 не должны
  отправлять несколько refresh-запросов.
- Logout отзывает только переданный refresh-токен. Access-токен живёт до истечения TTL,
  поэтому после logout нужно очистить локальные токены и навигацию.
- Флаги и блокировка проверяются бэкендом на каждом запросе. Если пользователя
  заблокировали — следующий запрос вернёт `403 USER_BLOCKED`; приложение должно
  разлогинить и показать экран «Аккаунт заблокирован».

### 7.2. Хранение

- Access и refresh — только в защищённом хранилище (EncryptedSharedPreferences /
  Keystore-backed DataStore).
- Пользователя кэшировать можно, но при старте приложения обновлять через `GET /users/me`.
- Не хранить пароль.
- При убийстве процесса и наличии refresh — восстанавливать сессию; при неудаче — на логин.

### 7.3. Refresh на 401

Реализовать через OkHttp `Authenticator`:

1. Если пришёл `401` и запрос не `/auth/login`, `/auth/register`, `/auth/refresh`,
   попытаться обновить токены.
2. Single-flight: один refresh на всё приложение, остальные запросы ждут результат.
3. При успехе — повторить исходные запросы с новым access-токеном.
4. При `401/403` от refresh или `USER_BLOCKED` — очистить сессию, показать логин.
5. Не зацикливаться: повторять запрос не более одного раза.

### 7.4. Экраны авторизации

- Splash: проверка сессии.
- Login: email + пароль, показать/скрыть пароль, loading, ошибки.
- Register: email, пароль, подтверждение пароля, имя, фамилия, телефон (опционально).
  Валидация: email, пароль 8–72 символа, имя/фамилия непустые до 100, телефон до 30.
  После регистрации сразу сохранить токены и открыть главный экран.
- Logout: подтверждение, вызов `POST /auth/logout` с refresh-токеном, очистка хранилища,
  переход на логин. Ошибку сети при logout игнорировать, но локально всё равно выйти.

---

## 8. Ошибки

Все ошибки — `application/problem+json`, RFC 7807:

```json
{
  "type": "about:blank",
  "title": "Bad Request",
  "status": 400,
  "detail": "email: must be a well-formed email address",
  "instance": "/api/v1/auth/register",
  "code": "VALIDATION_ERROR",
  "errors": {
    "email": "must be a well-formed email address"
  }
}
```

`errors` присутствует только при валидации. UI должен:

- показывать `detail` как основное сообщение;
- подсвечивать поля из `errors`;
- по `code` выбирать реакцию (см. таблицу);
- для `401` без возможности refresh — на логин;
- для `403 USER_BLOCKED` — экран блокировки;
- для `404` — «Не найдено»;
- для `409` — snackbar с `detail`;
- для `5xx` и сетевых ошибок — «Не удалось выполнить запрос» + «Повторить»;
- не показывать пользователю стектрейсы и сырой JSON.

Основные коды:

| HTTP | code | Значение |
|---|---|---|
| 400 | `VALIDATION_ERROR` | Некорректные данные/JSON/параметры |
| 400 | `FILE_EMPTY` | Пустой файл |
| 400 | `FILE_REQUIRED` | Файл обязателен |
| 400 | `FILE_READ_ERROR` | Не удалось прочитать файл |
| 400 / 413 | `FILE_TOO_LARGE` | Файл превышает допустимый размер (413 — при превышении глобального лимита multipart) |
| 400 | `INVALID_IMAGE` | Аватар не является JPEG/PNG/GIF/WEBP |
| 400 | `TOO_MANY_ATTACHMENTS` | Больше 10 вложений в сообщении |
| 400 | `INVALID_FILE_KEY` | Некорректный ключ файла |
| 400 | `DOCUMENT_NOT_FILE` | Документ не является файлом |
| 401 | `INVALID_CREDENTIALS` | Неверный email или пароль |
| 401 | `INVALID_TOKEN` | Токен недействителен/истёк |
| 401 | `UNAUTHORIZED` | Требуется аутентификация |
| 403 / 409 | `USER_BLOCKED` | Пользователь заблокирован (403 — вход/refresh, 409 — назначение на концерт) |
| 403 | `ADMIN_REQUIRED` | Только администратор |
| 403 | `MANAGER_REQUIRED` | Только менеджер/администратор |
| 403 | `NOT_ASSIGNED` | Нет назначения на концерт |
| 403 | `NOT_CHAT_MEMBER` | Не участник чата |
| 403 | `ACCESS_DENIED` | Недостаточно прав |
| 404 | `USER_NOT_FOUND` | Пользователь не найден |
| 404 | `CONCERT_NOT_FOUND` | Концерт не найден |
| 404 | `EMPLOYMENT_NOT_FOUND` | Назначение не найдено |
| 404 | `CHAT_NOT_FOUND` | Чат не найден |
| 404 | `MESSAGE_NOT_FOUND` | Сообщение не найдено |
| 404 | `ATTACHMENT_NOT_FOUND` | Вложение не найдено |
| 404 | `FILE_NOT_FOUND` | Файл не найден в хранилище |
| 404 | `AVATAR_NOT_FOUND` | У пользователя нет загруженного аватара |
| 404 | `TICKET_NOT_FOUND` | Билет не найден для этого концерта |
| 404 | `ACCESS_LIST_ENTRY_NOT_FOUND` | Проходка не найдена |
| 404 | `TIMING_NOT_FOUND` | Позиция тайминга не найдена |
| 404 | `DOCUMENT_NOT_FOUND` | Документ концерта не найден |
| 404 | `DEVICE_TOKEN_NOT_FOUND` | Токен устройства не найден |
| 404 | `GUIDE_NOT_FOUND` | Руководство для роли не опубликовано |
| 404 | `MERCH_ITEM_NOT_FOUND` | Товар мерча не найден |
| 404 | `RIDER_NOT_FOUND` | Райдер концерта ещё не создан |
| 404 | `RIDER_ITEM_NOT_FOUND` | Позиция райдера не найдена |
| 404 | `NOT_FOUND` | Ресурс не найден |
| 409 | `EMAIL_ALREADY_EXISTS` | Email занят |
| 409 | `EMPLOYMENT_EXISTS` | Такая роль уже есть |
| 403 / 409 | `EMPLOYMENT_NOT_ACTIVE` | Назначение отменено или завершено (403 — свой дашборд/руководство, 409 — изменение роли) |
| 409 | `CONCERT_NOT_EDITABLE` | Редактирование только в DRAFT |
| 409 | `INVALID_STATUS_TRANSITION` | Недопустимый переход статуса |
| 409 | `NOT_GROUP_CHAT` | Действие только для группы |
| 409 | `CANNOT_BLOCK_SELF` | Нельзя заблокировать себя |
| 409 | `CONCERT_NOT_ACTIVE` | Сканирование только для опубликованного концерта |
| 409 | `SCAN_NOT_OPEN` | Вход ещё не открыт или время открытия не задано в тайминге |
| 409 | `TICKET_ALREADY_USED` | Билет уже использован |
| 409 | `ACCESS_LIST_ENTRY_ALREADY_USED` | Проходка уже использована |
| 409 | `TIMING_DOORS_OPEN_EXISTS` | Открытие входа уже добавлено |
| 409 | `DATA_CONFLICT` | Нарушение целостности |
| 409 | `PRIVATE_CHAT_CONFLICT` | Личный чат уже существует |
| 409 | `IDEMPOTENCY_KEY_REUSED` | Ключ идемпотентности использован с другим телом |
| 409 | `MERCH_ITEM_IN_USE` | Товар участвовал в продажах и не может быть удалён |
| 409 | `MERCH_OUT_OF_STOCK` | Недостаточно товара на складе |
| 409 | `RIDER_EMPTY` | Нельзя подтвердить пустой райдер |
| 409 | `RIDER_NOT_EDITABLE` | Райдер можно редактировать только в черновике |
| 409 | `RIDER_ALREADY_CONFIRMED` | Райдер уже подтверждён |
| 409 | `RIDER_NOT_CONFIRMED` | Райдер ещё не подтверждён |
| 409 | `RIDER_NOT_FULLY_PURCHASED` | Закуплены не все позиции |
| 409 | `RIDER_ALREADY_COMPLETED` | Райдер уже завершён |
| 409 | `RIDER_COMPLETED` | Изменять закупки завершённого райдера нельзя |
| 405 | `METHOD_NOT_ALLOWED` | Метод не поддерживается |
| 415 | `UNSUPPORTED_MEDIA_TYPE` | Неверный Content-Type |
| 429 | `TOO_MANY_REQUESTS` | Превышен лимит запросов (вход или хранилище лимита недоступно) |
| 500 | `INTERNAL_ERROR` | Внутренняя ошибка |

---

## 9. REST-контракт

Базовый префикс: `/api/v1`.

### 9.1. Аутентификация

| Метод | Путь | Тело | Ответ |
|---|---|---|---|
| POST | `/auth/register` | `RegisterRequest` | `201 AuthResponse` |
| POST | `/auth/login` | `LoginRequest` | `200 AuthResponse` |
| POST | `/auth/refresh` | `RefreshTokenRequest` | `200 AuthResponse` |
| POST | `/auth/logout` | `RefreshTokenRequest` | `204` |

`RegisterRequest`:

```json
{
  "email": "ivan@example.com",
  "password": "password123",
  "firstName": "Иван",
  "lastName": "Петров",
  "phone": "+79990000000"
}
```

`phone` необязателен. Новый пользователь всегда `isManager=false`, `isAdmin=false`,
`isBlocked=false`.

`LoginRequest`:

```json
{ "email": "ivan@example.com", "password": "password123" }
```

`RefreshTokenRequest` и тело logout:

```json
{ "refreshToken": "eyJ..." }
```

### 9.2. Профиль и назначения

| Метод | Путь | Ответ |
|---|---|---|
| GET | `/users?query=&page=0&size=50` | `PageResponse<UserSummaryResponse>` |
| GET | `/users/me` | `UserResponse` |
| PUT | `/users/me` | `UserResponse` |
| POST | `/users/me/device-tokens` | `200 DeviceTokenResponse` |
| GET | `/users/me/device-tokens` | `DeviceTokenResponse[]` |
| DELETE | `/users/me/device-tokens/{tokenId}` | `204` |
| GET | `/me/employments` | `EmploymentResponse[]` |
| GET | `/me/employments/{employmentId}/dashboard` | `DashboardResponse` |
| GET | `/me/employments/{employmentId}/guide` | `GuideResponse` |

`GET /users` — справочник активных сотрудников, доступен любому авторизованному
пользователю. `query` ищет по email, имени и фамилии без учёта регистра; `size`
по умолчанию 50, максимум 100. Используй его для выбора участников чата и персонала
концерта.

Device-токены: `POST /users/me/device-tokens` принимает
`{"token":"<FCM registration token>","platform":"ANDROID","deviceId":"...","appVersion":"..."}`.
`platform` — `ANDROID`, `IOS` или `WEB`; `token` обязателен (до 2048 символов),
`deviceId` и `appVersion` необязательны. Регистрация идемпотентна: тот же токен
перепривязывается к текущему пользователю, дубликата не создаётся. `DeviceTokenResponse`
содержит `id`, `platform`, `deviceId`, `appVersion`, `lastUsedAt`, `createdAt` — **сам
токен в ответе не возвращается и никуда не логируется**. Вызывай `POST` после входа и
при каждом обновлении FCM-токена, `GET` — чтобы показать список устройств, `DELETE` —
при logout/удалении приложения с устройства. `actorId` в теле не нужен: пользователь
берётся из JWT.

`PageResponse<T>`:

```json
{
  "items": [],
  "page": 0,
  "size": 50,
  "totalElements": 0,
  "totalPages": 0,
  "hasNext": false,
  "hasPrevious": false
}
```

`UserSummaryResponse`: `id`, `email`, `firstName`, `lastName`, `avatarUrl`.
`avatarUrl` — готовый относительный путь (`/api/v1/users/{id}/avatar`) либо `null`.
Для загрузки изображения добавь base URL и авторизационный заголовок.

`UpdateProfileRequest`:

```json
{
  "firstName": "Иван",
  "lastName": "Петров",
  "phone": "+79990000000",
  "avatarUrl": "https://example.com/avatar.jpg"
}
```

`firstName`/`lastName` обязательны, `phone` до 30, `avatarUrl` до 2048.

Аватар:

| Метод | Путь | Тело | Ответ |
|---|---|---|---|
| POST | `/users/me/avatar` | `multipart/form-data`, поле `file` | `200 UserResponse` |
| DELETE | `/users/me/avatar` | — | `204` |
| GET | `/users/{userId}/avatar` | — | бинарное изображение |

Загрузка принимает только JPEG/PNG/GIF/WEBP (тип определяется по сигнатуре файла)
размером до 10 МБ. Загруженный аватар имеет приоритет над `avatarUrl`; `DELETE`
возвращает профиль к внешнему URL. Для Coil используй `GET /users/{userId}/avatar`
с access-токеном.

`EmploymentResponse`:

```json
{
  "id": "6e1f...",
  "concert": {
    "id": "8c2a...",
    "title": "Летний фестиваль",
    "city": "Москва",
    "venue": "Стадион",
    "startsAt": "2026-06-12T18:00:00Z",
    "status": "PUBLISHED"
  },
  "user": {
    "id": "3fa8...",
    "email": "ivan@example.com",
    "firstName": "Иван",
    "lastName": "Петров",
    "avatarUrl": "/api/v1/users/3fa8.../avatar"
  },
  "role": "SCAN",
  "status": "ACTIVE",
  "createdAt": "2026-05-01T10:00:00Z"
}
```

`/me/employments` возвращает все назначения, включая `CANCELLED` и `COMPLETED`.
В UI по умолчанию показывать `ACTIVE`, остальные — в отдельной вкладке/секции «История».

### 9.3. Концерты (сотрудник)

| Метод | Путь | Ответ |
|---|---|---|
| GET | `/concerts?page=0&size=50` | `PageResponse<ConcertResponse>` |
| GET | `/concerts/{concertId}` | `ConcertResponse` |

Сотрудник видит только концерты, где у него есть `ACTIVE` назначение.
Администратор видит все. Список пагинирован (`size` по умолчанию 50, максимум 100):
сначала ближайшие предстоящие концерты, затем прошедшие от новых к старым; при равном
`startsAt` порядок детерминирован по `id`. Несколько активных ролей на один концерт
не создают дубликатов.

`ConcertResponse`:

```json
{
  "id": "8c2a...",
  "title": "Летний фестиваль",
  "description": "Ежегодный фестиваль",
  "pinnedText": "18:00 двери, 19:00 выступление, 21:00 финал",
  "contacts": "manager@example.com, +7 999 000-00-00",
  "city": "Москва",
  "venue": "Стадион",
  "startsAt": "2026-06-12T18:00:00Z",
  "status": "PUBLISHED",
  "createdBy": {
    "id": "3fa8...",
    "email": "manager@example.com",
    "firstName": "Пётр",
    "lastName": "Смирнов"
  },
  "createdAt": "2026-04-01T12:00:00Z",
  "updatedAt": "2026-04-02T12:00:00Z"
}
```

`description`, `pinnedText` и `contacts` могут быть `null`. `pinnedText` — закреплённое
описание концерта (тайминги, площадка); оно же приходит в `concert` дашборда.
`403 NOT_ASSIGNED` на детали — показать «Нет доступа».

### 9.4. Менеджер концертов

Доступно администратору и менеджеру концерта. Платформенный флаг `isManager` нужен
только для создания концерта; дальше права проверяются по роли `MANAGER` на конкретном
концерте (администратор проходит всегда).

| Метод | Путь | Тело | Ответ |
|---|---|---|---|
| POST | `/manager/concerts` | `ConcertRequest` | `201 ConcertResponse` |
| PUT | `/manager/concerts/{id}` | `ConcertRequest` | `200 ConcertResponse` |
| PUT | `/manager/concerts/{id}/status` | `ConcertStatusRequest` | `200 ConcertResponse` |
| PUT | `/manager/concerts/{id}/pinned-info` | `ConcertPinnedInfoRequest` | `200 ConcertResponse` |
| GET | `/manager/concerts/{id}/staff` | — | `EmploymentResponse[]` |
| POST | `/manager/concerts/{id}/staff` | `AssignEmploymentRequest` | `201 EmploymentResponse` |
| PUT | `/manager/concerts/{id}/staff/{employmentId}` | `UpdateEmploymentRoleRequest` | `200 EmploymentResponse` |
| DELETE | `/manager/concerts/{id}/staff/{employmentId}` | — | `204` |

`ConcertRequest`:

```json
{
  "title": "Летний фестиваль",
  "description": "Ежегодный фестиваль",
  "city": "Москва",
  "venue": "Стадион",
  "startsAt": "2026-06-12T18:00:00Z"
}
```

`title`, `city`, `venue`, `startsAt` обязательны. `title` до 255, `description` до 4000,
`city` до 120, `venue` до 255. Созданный концерт получает `DRAFT`, создатель
автоматически становится `MANAGER` на этом концерте.

`ConcertPinnedInfoRequest` (закреплённое описание — одно на концерт, редактируется
в любом статусе, только `MANAGER` концерта или админ):

```json
{
  "pinnedText": "18:00 двери, 19:00 выступление, 21:00 финал",
  "contacts": "manager@example.com, +7 999 000-00-00"
}
```

`pinnedText` до 8000, `contacts` до 2000; пустая строка очищает поле. Ответ —
`ConcertResponse` с обновлёнными полями; текст сразу виден всем сотрудникам концерта
в `/concerts/{id}` и в `concert` дашборда. `403 NOT_ASSIGNED` / `ACCESS_DENIED` —
нет прав, `400 VALIDATION_ERROR` — превышена длина.

`ConcertStatusRequest`:

```json
{ "status": "PUBLISHED" }
```

`AssignEmploymentRequest`:

```json
{ "userId": "3fa8...", "role": "SCAN" }
```

`UpdateEmploymentRoleRequest`:

```json
{ "role": "PHOTOGRAPHER" }
```

Правила UI:

- `GET /staff` возвращает только `ACTIVE` назначения.
- Назначать `MANAGER` может только администратор; менеджеру концерта кнопка
  «Назначить менеджером» недоступна.
- Снять/изменить `MANAGER` может только администратор.
- Нельзя назначить заблокированного (`409 USER_BLOCKED`).
- Дубликат роли — `409 EMPLOYMENT_EXISTS`.
- Смена статуса — только по разрешённому графу; недоступные кнопки скрывать/дизейблить.

#### 9.4.1. Операции концерта: сканирование, проходки, тайминг, статистика

**Рабочее место сканера** (SCAN, CONCERT_ADMIN, MANAGER концерта или ADMIN):

| Метод | Путь | Тело | Ответ |
|---|---|---|---|
| POST | `/concerts/{id}/scan/verify` | `ScanTicketRequest` | `200 TicketScanResponse` |
| GET | `/concerts/{id}/scan/access-list` | — | `AccessListEntryResponse[]` |
| POST | `/concerts/{id}/scan/access-list/{entryId}/check` | — | `200 AccessListEntryResponse` |
| GET | `/concerts/{id}/scan/timing` | — | `TimingResponse[]` |
| GET | `/concerts/{id}/scan/stats` | — | `ConcertStatsResponse` |

`ScanTicketRequest`:

```json
{ "code": "QR-CODE-OR-NUMBER" }
```

`code` — QR-код или номер билета, до 512 символов. `TicketScanResponse`:

```json
{
  "ticketId": "8c2a...",
  "number": "N-1",
  "used": true,
  "usedAt": "2026-06-12T17:05:00Z",
  "scannedBy": {
    "id": "3fa8...",
    "email": "scan@example.com",
    "firstName": "Иван",
    "lastName": "Петров",
    "avatarUrl": null
  }
}
```

Правила сканирования:

- Сканировать можно только `PUBLISHED`-концерт; иначе `409 CONCERT_NOT_ACTIVE`.
- В тайминге должна быть позиция `DOORS_OPEN`: до её `startsAt` сканирование запрещено. Если позиции нет, сканирование тоже отклоняется — `409 SCAN_NOT_OPEN`.
- Неизвестный код — `404 TICKET_NOT_FOUND`; повторное сканирование — `409 TICKET_ALREADY_USED`.
- Успешный скан сразу помечает билет использованным; отдельного подтверждения нет.

**Проходки.** `AccessListEntryRequest`:

```json
{
  "fullName": "Иван Петров",
  "phone": "+7 900 000-00-00",
  "note": "Гость артиста"
}
```

`fullName` обязателен (до 255), `phone` — до 30, `note` — до 1000. `AccessListEntryResponse`
содержит `id`, `fullName`, `phone`, `note`, `used`, `usedAt`, `checkedBy`, `createdBy`,
`createdAt`, `updatedAt`. Отметка прохода одноразовая; повтор — `409 ACCESS_LIST_ENTRY_ALREADY_USED`.

**Тайминг.** `TimingRequest`:

```json
{
  "title": "Открытие входа",
  "description": "Главный вход",
  "type": "DOORS_OPEN",
  "startsAt": "2026-06-12T17:00:00Z",
  "endsAt": null,
  "sortOrder": 0
}
```

`title` и `startsAt` обязательны; `endsAt` не может быть раньше `startsAt`; `sortOrder`
по умолчанию `0`; `type` по умолчанию `OTHER`. Допустимые значения: `DOORS_OPEN`,
`SHOW_START`, `INTERMISSION`, `SHOW_END`, `OTHER`. Позиция `DOORS_OPEN` может быть только
одна на концерт — `409 TIMING_DOORS_OPEN_EXISTS`. `TimingResponse` повторяет поля плюс
`id`, `createdAt`, `updatedAt`.

**Импорт билетов** (только MANAGER концерта или ADMIN):

| Метод | Путь | Тело | Ответ |
|---|---|---|---|
| POST | `/manager/concerts/{id}/tickets/import` | `TicketImportRequest` | `200 TicketImportResponse` |

```json
{
  "tickets": [
    { "number": "N-1", "qrCode": "QR-1" },
    { "number": "N-2", "qrCode": "QR-2" }
  ]
}
```

```json
{ "concertId": "8c2a...", "imported": 2, "skipped": 1 }
```

До 5000 билетов за запрос. Повторяющиеся номера/QR внутри запроса и уже существующие
в этом концерте пропускаются (`skipped`), поэтому повторный импорт безопасен. Номер и
QR-код уникальны только внутри концерта: одинаковые билеты разных площадок не конфликтуют.
Файловая загрузка не предусмотрена: клиент сам разбирает CSV/Excel и отправляет JSON.

**Проходки и тайминг для менеджера** (MANAGER концерта или ADMIN):

| Метод | Путь | Тело | Ответ |
|---|---|---|---|
| GET | `/manager/concerts/{id}/access-list` | — | `AccessListEntryResponse[]` |
| POST | `/manager/concerts/{id}/access-list` | `AccessListEntryRequest` | `201 AccessListEntryResponse` |
| PUT | `/manager/concerts/{id}/access-list/{entryId}` | `AccessListEntryRequest` | `200 AccessListEntryResponse` |
| DELETE | `/manager/concerts/{id}/access-list/{entryId}` | — | `204` |
| GET | `/manager/concerts/{id}/timing` | — | `TimingResponse[]` |
| POST | `/manager/concerts/{id}/timing` | `TimingRequest` | `201 TimingResponse` |
| PUT | `/manager/concerts/{id}/timing/{timingId}` | `TimingRequest` | `200 TimingResponse` |
| DELETE | `/manager/concerts/{id}/timing/{timingId}` | — | `204` |
| GET | `/manager/concerts/{id}/stats` | — | `ConcertStatsResponse` |

`ConcertStatsResponse` (этап 3; билеты и проходки, без мерча и райдера):

```json
{
  "concertId": "8c2a...",
  "ticketsTotal": 100,
  "ticketsScanned": 40,
  "ticketsRemaining": 60,
  "accessListTotal": 10,
  "accessListChecked": 3,
  "accessListRemaining": 7
}
```

### 9.4.2. Мерч

Рабочее место продавца — `MERCH`, `CONCERT_ADMIN`, `MANAGER` на концерте или `ADMIN`.
Каталог ведёт `MANAGER` концерта или `ADMIN`.

| Метод | Путь | Тело | Ответ |
|---|---|---|---|
| GET | `/concerts/{id}/merch/items` | — | `MerchItemResponse[]` |
| POST | `/concerts/{id}/merch/sell` | `SellMerchRequest` + заголовок `Idempotency-Key` | `201 MerchOperationResponse` |
| GET | `/concerts/{id}/merch/operations` | — | `MerchOperationResponse[]` |
| GET | `/concerts/{id}/merch/stats` | — | `MerchStatsResponse` |
| GET | `/manager/concerts/{id}/merch/items` | — | `MerchItemResponse[]` |
| POST | `/manager/concerts/{id}/merch/items` | `MerchItemRequest` | `201 MerchItemResponse` |
| PUT | `/manager/concerts/{id}/merch/items/{itemId}` | `MerchItemRequest` | `200 MerchItemResponse` |
| DELETE | `/manager/concerts/{id}/merch/items/{itemId}` | — | `204` |

`MerchItemRequest`:

```json
{
  "name": "Футболка",
  "description": "Чёрная, размеры S–XXL",
  "price": 1500.00,
  "availableQuantity": 10,
  "imageUrl": "https://cdn.example.com/tee.png"
}
```

`name` обязателен (до 255); `price` ≥ 0 и не более 2 знаков после запятой;
`availableQuantity` ≥ 0; `description` до 2000; `imageUrl` до 2048. `MerchItemResponse`
дополнительно содержит `id`, `createdAt`, `updatedAt`.

`SellMerchRequest`:

```json
{
  "items": [
    { "itemId": "8c2a...", "quantity": 2 },
    { "itemId": "3fa8...", "quantity": 1 }
  ]
}
```

`POST /merch/sell` требует заголовок `Idempotency-Key` (1–100 символов). Клиент
генерирует новый ключ на каждую продажу (например, UUID) и повторяет **тот же**
ключ при повторной отправке той же корзины после сетевой ошибки/таймаута. Ключ
уникален в рамках концерта: повтор с тем же ключом и тем же составом корзины
возвращает исходную операцию с тем же `id` (`201`) и не списывает остатки
второй раз — даже если запросы ушли одновременно. Изменение состава корзины
при том же ключе — `409 IDEMPOTENCY_KEY_REUSED`; порядок позиций значения не
имеет. Отсутствие заголовка — `400 VALIDATION_ERROR`.

Продажа выполняется одной транзакцией: строки товаров блокируются
`SELECT ... FOR UPDATE` в порядке `id`, остатки списываются атомарно. Если хотя бы
одного товара не хватает, операция не создаётся и остатки не меняются
(`409 MERCH_OUT_OF_STOCK`). Дубликаты `itemId` в запросе суммируются. Цена фиксируется
в позиции операции на момент продажи, поэтому изменение прайса не искажает историю.

`MerchOperationResponse`:

```json
{
  "id": "1b7c...",
  "concertId": "8c2a...",
  "seller": { "id": "5d3e...", "email": "seller@example.com",
              "firstName": "Иван", "lastName": "Петров", "avatarUrl": null },
  "totalAmount": 4500.00,
  "items": [
    { "itemId": "8c2a...", "name": "Футболка", "quantity": 2,
      "unitPrice": 1500.00, "lineTotal": 3000.00 }
  ],
  "createdAt": "2026-06-12T18:00:00Z"
}
```

История: `MERCH` видит только свои операции, `CONCERT_ADMIN` / `MANAGER` — все продажи
концерта, `ADMIN` — все. Ответы отсортированы от новых к старым.

`MerchStatsResponse`:

```json
{
  "concertId": "8c2a...",
  "itemsTotal": 3,
  "itemsSold": 12,
  "itemsRemaining": 38,
  "operationsCount": 5,
  "revenue": 45000.00
}
```

Ошибки мерча: `MERCH_ITEM_NOT_FOUND` (404), `MERCH_OUT_OF_STOCK` (409),
`MERCH_ITEM_IN_USE` (409 — товар уже участвовал в продажах и не может быть удалён),
`IDEMPOTENCY_KEY_REUSED` (409 — ключ использован с другим составом корзины),
`VALIDATION_ERROR` (400, в том числе отсутствующий `Idempotency-Key`).

#### 9.4.3. Райдер

Райдер — список «хотелок артиста» для закупки. Создаётся лениво при добавлении
первой позиции. Просмотр и отметка закупок — `CONCERT_ADMIN` / `MANAGER` концерта
или `ADMIN`; редактирование и подтверждение — `MANAGER` концерта или `ADMIN`.

| Метод | Путь | Тело | Ответ |
|---|---|---|---|
| GET | `/concerts/{concertId}/rider` | — | `RiderResponse` |
| POST | `/concerts/{concertId}/rider/items` | `RiderItemRequest` | `201 RiderItemResponse` |
| PUT | `/concerts/{concertId}/rider/items/{itemId}` | `RiderItemRequest` | `200 RiderItemResponse` |
| DELETE | `/concerts/{concertId}/rider/items/{itemId}` | — | `204` |
| POST | `/concerts/{concertId}/rider/confirm` | — | `200 RiderResponse` |
| POST | `/concerts/{concertId}/rider/complete` | — | `200 RiderResponse` |
| PUT | `/concerts/{concertId}/rider/items/{itemId}/purchase` | `PurchaseRiderItemRequest` | `200 RiderItemResponse` |

`RiderItemRequest`:

```json
{
  "name": "Вода",
  "description": "без газа",
  "quantity": 24,
  "unit": "бутылка"
}
```

`name` обязателен (до 255), `quantity` > 0, `description` до 2000, `unit` до 30.

`PurchaseRiderItemRequest`:

```json
{ "purchased": true }
```

`RiderItemResponse`: `id`, `name`, `description`, `quantity`, `unit`, `purchased`,
`purchasedBy` (`UserSummaryResponse` или `null`), `purchasedAt`, `createdAt`, `updatedAt`.

`RiderResponse`: `id`, `concertId`, `status` (`DRAFT` / `CONFIRMED` / `COMPLETED`),
`createdBy`, `confirmedBy`, `confirmedAt`, `items[]`, `createdAt`, `updatedAt`.

Правила и ошибки:

- пока райдер не создан, `GET /rider` возвращает `404 RIDER_NOT_FOUND`; райдер
  появляется после первой успешной позиции;
- редактировать и удалять позиции можно только в `DRAFT` — иначе
  `409 RIDER_NOT_EDITABLE`;
- пустой райдер подтвердить нельзя (`409 RIDER_EMPTY`), повторное подтверждение —
  `409 RIDER_ALREADY_CONFIRMED`;
- отмечать закупки можно только после `CONFIRMED` — иначе `409 RIDER_NOT_CONFIRMED`;
  снять отметку — `purchased = false`;
- `POST /rider/complete` доступен менеджеру: переводит райдер в `COMPLETED`, только
  если все позиции куплены; иначе `409 RIDER_NOT_FULLY_PURCHASED`, до подтверждения —
  `409 RIDER_NOT_CONFIRMED`, повтор — `409 RIDER_ALREADY_COMPLETED`;
- в статусе `COMPLETED` отметки закупки менять нельзя — `409 RIDER_COMPLETED`;
- позиция не найдена — `404 RIDER_ITEM_NOT_FOUND`, ошибки валидации — `400 VALIDATION_ERROR`.

#### 9.4.4. Дашборд и руководство

`GET /me/employments/{employmentId}/dashboard` — сводка по **своему активному**
назначению. Чужое назначение выглядит как несуществующее (`404 EMPLOYMENT_NOT_FOUND`),
отменённое или завершённое — `403 EMPLOYMENT_NOT_ACTIVE`.

`DashboardResponse`:

```json
{
  "employmentId": "6e1f...",
  "role": "MANAGER",
  "status": "ACTIVE",
  "concert": {
    "id": "8c2a...",
    "title": "Летний фестиваль",
    "city": "Москва",
    "venue": "Стадион",
    "startsAt": "2026-06-12T18:00:00Z",
    "status": "PUBLISHED",
    "pinnedText": "18:00 двери, 19:00 выступление, 21:00 финал",
    "contacts": "manager@example.com, +7 999 000-00-00"
  },
  "tickets": { "total": 1200, "scanned": 540, "remaining": 660 },
  "accessList": { "total": 40, "checked": 12, "remaining": 28 },
  "merch": {
    "concertId": "8c2a...",
    "itemsTotal": 3,
    "itemsSold": 12,
    "itemsRemaining": 38,
    "operationsCount": 5,
    "revenue": 45000.00
  },
  "rider": {
    "exists": true,
    "status": "DRAFT",
    "itemsTotal": 4,
    "itemsPurchased": 1,
    "itemsRemaining": 3,
    "editable": true
  }
}
```

Секции, недоступные роли, в JSON **отсутствуют** (не `null`):

| Секция | Кому доступна |
|---|---|
| `tickets`, `accessList` | `SCAN`, `CONCERT_ADMIN`, `MANAGER`, `ADMIN` |
| `merch` | `MERCH`, `CONCERT_ADMIN`, `MANAGER`, `ADMIN` |
| `rider` | `CONCERT_ADMIN`, `MANAGER`, `ADMIN` |

Если райдер ещё не создан, `rider.exists = false`, `status = null`, счётчики `0`,
`editable = true`.

`GET /me/employments/{employmentId}/guide` — руководство по роли назначения (те же
проверки доступа). `GuideResponse`: `id`, `role`, `title`, `content`, `createdAt`,
`updatedAt`. Руководства для всех пяти ролей уже сидированы; отсутствующее —
`404 GUIDE_NOT_FOUND`.

### 9.4.5. Документы концерта

Документы концерта бывают двух видов: `FILE` (файл до 25 МБ в хранилище backend) и
`TABLE` (текст таблицы до 20000 символов — CSV, JSON или разметка). Список упорядочен
по `sortOrder`, затем по `id`. Чтение доступно любому сотруднику с активным назначением
на концерт или администратору; изменение — только `MANAGER` концерта или администратору.

| Метод | Путь | Тело | Ответ |
|---|---|---|---|
| GET | `/concerts/{concertId}/documents` | — | `ConcertDocumentResponse[]` |
| GET | `/concerts/{concertId}/documents/{documentId}` | — | `ConcertDocumentResponse` |
| GET | `/concerts/{concertId}/documents/{documentId}/file` | — | байты файла |
| POST | `/manager/concerts/{concertId}/documents/table` | `CreateTableDocumentRequest` | `201 ConcertDocumentResponse` |
| POST | `/manager/concerts/{concertId}/documents/file` | `multipart/form-data` | `201 ConcertDocumentResponse` |
| PUT | `/manager/concerts/{concertId}/documents/{documentId}` | `UpdateDocumentRequest` | `200 ConcertDocumentResponse` |
| PUT | `/manager/concerts/{concertId}/documents/{documentId}/file` | `multipart/form-data` | `200 ConcertDocumentResponse` |
| DELETE | `/manager/concerts/{concertId}/documents/{documentId}` | — | `204` |

`CreateTableDocumentRequest`:

```json
{
  "title": "Контакты площадки",
  "description": "Телефоны и почта",
  "content": "Иван,+79990000000",
  "sortOrder": 0
}
```

`UpdateDocumentRequest` содержит те же поля, но `content` необязателен: для `TABLE`
он обязателен (иначе `400 VALIDATION_ERROR`), для `FILE` его нельзя передавать
(иначе `400 VALIDATION_ERROR`). `title` обязателен и не длиннее 255 символов,
`description` — до 1000, `content` — до 20000, `sortOrder` ≥ 0 (по умолчанию `0`).
Пустые/null-поля в ответе `ConcertDocumentResponse` **отсутствуют** в JSON — парсер
должен корректно обрабатывать отсутствующие ключи. Все поля ответа: `id`, `concertId`, `kind`, `title`,
`description`, `content`, `fileName`, `contentType`, `sizeBytes`, `url`, `sortOrder`,
`createdAt`, `updatedAt`. Внутренний ключ файла в API не передаётся.

Загрузка файла: `multipart/form-data`, текстовые поля `title` (обязательно),
`description`, `sortOrder` и бинарная часть `file`. Пример на Kotlin/OkHttp —
`MultipartBody.Builder().addFormDataPart("title", ...).addFormDataPart("file", fileName, file.asRequestBody(...))`.
`Content-Type` части backend нормализует в `application/octet-stream`, если клиент его не указал.
Замена файла (`PUT .../file`) принимает только часть `file`. Скачивание — `GET url` из
ответа с заголовком `Authorization: Bearer <access>`; ответ отдаётся с
`Content-Disposition: attachment`, `Content-Type` и `Content-Length`. Для `TABLE`
скачивание файла невозможно (`400 DOCUMENT_NOT_FILE`).

Ошибки: `400 FILE_REQUIRED`, `FILE_TOO_LARGE`, `DOCUMENT_NOT_FILE`, `VALIDATION_ERROR`;
`403 NOT_ASSIGNED` (нет назначения на концерт), `ACCESS_DENIED` (не менеджер);
`404 DOCUMENT_NOT_FOUND`. После `401` обнови access-token по правилам §7.3 и повтори
запрос; для multipart-загрузки повторно передай файл из исходного `Uri`/`File`.

Показывай документы в карточке концерта отдельным разделом со списком: для `TABLE`
отрендерь `content` (моноширинный текст/таблица), для `FILE` — имя, размер и кнопку
«Скачать» по `url`. Кнопки создания/редактирования/удаления показывай только при
роли `MANAGER` на концерте или `isAdmin=true`; остальным — режим чтения.

### 9.5. Администратор

Все пути требуют `isAdmin=true`, иначе `403 ACCESS_DENIED` (на `/admin/**`).

| Метод | Путь | Тело | Ответ |
|---|---|---|---|
| GET | `/admin/users` | — | `UserResponse[]` |
| PUT | `/admin/users/{userId}/manager` | `BooleanFlagRequest` | `200 UserResponse` |
| PUT | `/admin/users/{userId}/block` | `BooleanFlagRequest` | `200 UserResponse` |
| GET | `/admin/concerts?page=0&size=50` | — | `PageResponse<ConcertResponse>` |
| DELETE | `/admin/concerts/{concertId}` | — | `204` |
| GET | `/admin/chats?page=0&size=50` | — | `PageResponse<ChatResponse>` |
| GET | `/admin/chats/search?query=...&page=0&size=50` | — | `PageResponse<ChatResponse>` |
| GET | `/admin/chats/messages/search?query=...&chatId=...&page=0&size=50` | — | `MessagePageResponse` |
| GET | `/admin/chats/{chatId}/messages?page=0&size=50` | — | `MessagePageResponse` |

`BooleanFlagRequest`:

```json
{ "value": true }
```

Ограничения:

- нельзя заблокировать себя — `409 CANNOT_BLOCK_SELF`;
- удаление концерта администратором окончательное;
- админ-чаты показывают **все** чаты, включая те, где админ не участник;
- сообщения админ-чата читаются через `/admin/chats/{id}/messages`, а не через обычный
  `/chats/{id}/messages` (там нужна membership).

### 9.6. Чаты

| Метод | Путь | Тело | Ответ |
|---|---|---|---|
| GET | `/chats?page=0&size=50` | — | `PageResponse<ChatResponse>` |
| GET | `/chats/search?query=...&page=0&size=50` | — | `PageResponse<ChatResponse>` |
| GET | `/chats/messages/search?query=...&chatId=...&page=0&size=50` | — | `MessagePageResponse` |
| POST | `/chats` | `CreateChatRequest` | `201 ChatResponse` |
| GET | `/chats/{chatId}` | — | `ChatResponse` |
| PUT | `/chats/{chatId}` | `UpdateChatRequest` | `200 ChatResponse` |
| DELETE | `/chats/{chatId}` | — | `204` |
| GET | `/chats/{chatId}/messages?page=0&size=50` | — | `MessagePageResponse` |
| POST | `/chats/{chatId}/messages` | `SendMessageRequest` | `201 MessageResponse` |
| POST | `/chats/{chatId}/messages/attachments` | `multipart/form-data` | `201 MessageResponse` |
| PUT | `/chats/{chatId}/messages/{messageId}` | `UpdateMessageRequest` | `200 MessageResponse` |
| DELETE | `/chats/{chatId}/messages/{messageId}` | — | `204` |
| GET | `/chats/{chatId}/attachments/{attachmentId}` | — | бинарный файл |
| POST | `/chats/{chatId}/read` | — | `200 ChatResponse` |
| POST | `/chats/{chatId}/typing` | `TypingRequest` | `204` |
| GET | `/chats/{chatId}/presence` | — | `UserPresenceResponse[]` |

Список чатов (`/chats`, `/admin/chats`) пагинирован: `size` по умолчанию 50, максимум 100.
Порядок — по `updatedAt` по убыванию, при равном значении — по `id` по убыванию; он не
меняется между страницами. `lastMessage`, `unreadCount` и участники подгружаются только
для чатов текущей страницы.

Поиск: `query` обязателен (до 200 символов), матч по подстроке без учёта регистра;
`%`, `_` и `!` — обычные символы. `/chats/search` ищет по `title`, `description`,
названию концерта, имени/фамилии/email участников. `/chats/messages/search` ищет по тексту
сообщений; `chatId` необязателен и ограничивает результат одним чатом (нужна membership).
Результаты пагинированы так же, как списки чатов и сообщений. Админ-версии
`/admin/chats/search` и `/admin/chats/messages/search` ищут по всем чатам и сообщениям.

Realtime: STOMP-эндпоинт `/ws`, подписка на `/topic/chats/{chatId}`. JWT передаётся
в CONNECT-заголовке `Authorization: Bearer <token>` (альтернативно `token`). Сервер
шлёт `MESSAGE_CREATED`, `MESSAGE_UPDATED`, `MESSAGE_DELETED`, `CHAT_READ` после успешного
коммита, а `TYPING_STARTED`, `TYPING_STOPPED`, `USER_ONLINE`, `USER_OFFLINE` — сразу
(они публикуются вне транзакции). Запись по-прежнему идёт через REST — inbound
STOMP-сообщений нет. Личные очереди `/user/queue/**` разрешены, но сервер пока в них
ничего не отправляет.

Typing: `POST /chats/{chatId}/typing` с телом `{"typing": true|false}` (обязательное поле,
`204 No Content`). Только участник чата; `actorId` в теле не нужен и не принимается.
Сервер сам гасит повторные события одного состояния в течение 700 мс и автоматически
шлёт `TYPING_STOPPED` через `app.presence.typing-ttl-ms` (по умолчанию 30 с), если клиент
не прислал `false`. Клиент отправляет `true` при вводе и `false` при очистке поля/уходе
из чата; собственные события можно игнорировать, чтобы не мигать индикатором у себя.

Presence: online вычисляется по активным STOMP-сессиям. Первый CONNECT пользователя
рассылает `USER_ONLINE` во все его чаты, последний DISCONNECT — `USER_OFFLINE`, фиксирует
`lastSeen`, гасит typing и рассылает `TYPING_STOPPED`. `GET /chats/{chatId}/presence`
возвращает снимок по участникам чата: `userId`, `online`, `lastSeen` (`null`, если
пользователь ещё не отключался). Состояние хранится в памяти одного инстанса либо
в Redis при `REDIS_ENABLED=true`. В Redis у сессии есть TTL (по умолчанию 15 минут),
который продлевается STOMP-кадрами; если соединение оборвалось без DISCONNECT, репер
опубликует `USER_OFFLINE`. Удаление участника и блокировка тоже публикуют
`USER_OFFLINE` и `TYPING_STOPPED` в затронутых чатах.

Push: backend отправляет уведомление только о новом сообщении (`MESSAGE_CREATED`)
после коммита транзакции. Push получают все получатели сообщения, кроме автора
и заблокированных; активная STOMP-сессия не подавляет доставку, потому что соединение
может оборваться сразу после коммита. Поэтому подписка на `/topic/chats/{chatId}`
и регистрация device-токена не заменяют друг друга, а события от WebSocket и push
нужно дедуплицировать по `messageId`.
В `data` пуша приходят `type=MESSAGE_CREATED`, `chatId`, `messageId`, `senderId`;
`title` — имя отправителя, `body` — текст сообщения (для вложений — «Вложение»).
При `UNREGISTERED`/`NOT_REGISTERED` от FCM backend удаляет такой токен из БД, поэтому
клиенту достаточно повторно получить FCM registration-токен и вызвать `POST` заново.

`ChatResponse`:

```json
{
  "id": "b71c...",
  "type": "GROUP",
  "title": "Персонал: Летний фестиваль",
  "description": "Рабочий чат смены",
  "concert": {
    "id": "8c2a...",
    "title": "Летний фестиваль",
    "city": "Москва",
    "venue": "Стадион",
    "startsAt": "2026-06-12T18:00:00Z",
    "status": "PUBLISHED"
  },
  "createdBy": {
    "id": "3fa8...",
    "email": "manager@example.com",
    "firstName": "Пётр",
    "lastName": "Смирнов",
    "avatarUrl": null
  },
  "members": [
    {
      "id": "3fa8...",
      "email": "manager@example.com",
      "firstName": "Пётр",
      "lastName": "Смирнов",
      "avatarUrl": null
    }
  ],
  "createdAt": "2026-05-01T10:00:00Z",
  "updatedAt": "2026-05-02T11:30:00Z",
  "lastMessage": {
    "id": "e12f...",
    "chatId": "b71c...",
    "sender": {
      "id": "3fa8...",
      "email": "manager@example.com",
      "firstName": "Пётр",
      "lastName": "Смирнов",
      "avatarUrl": null
    },
    "text": "Здравствуйте!",
    "attachments": [],
    "editedAt": null,
    "createdAt": "2026-05-02T11:30:00Z",
    "updatedAt": "2026-05-02T11:30:00Z"
  },
  "unreadCount": 2
}
```

- `concert` — `null` для групп без концерта и для всех личных чатов.
- `title` — `null` у личных чатов. Заголовок личного чата вычислять на клиенте:
  второй участник из `members` (не текущий пользователь), формат «Имя Фамилия».
  Если участник один/не найден — «Личный чат».
- `members` отсортированы по фамилии и имени; у каждого есть `avatarUrl`.
- `updatedAt` обновляется при отправке сообщения; сервер возвращает список чатов уже
  по `updatedAt desc, id desc`, локальная сортировка не нужна.
- `lastMessage` — `null`, если сообщений нет; можно показывать в превью списка чатов.
- `unreadCount` — количество непрочитанных сообщений для текущего пользователя
  (собственные сообщения не учитываются); для `ADMIN` без membership — `0`.

`CreateChatRequest`:

```json
{
  "type": "PRIVATE",
  "title": null,
  "description": null,
  "concertId": null,
  "peerUserId": "3fa8...",
  "participantIds": null
}
```

Правила:

- `PRIVATE`: обязателен `peerUserId`, остальные поля игнорируются. Нельзя создать чат
  с собой (`400 VALIDATION_ERROR`). Операция идемпотентна: если чат с этим человеком уже
  есть, вернётся существующий (всё равно `201`).
- `GROUP`: обязателен `title` (до 255), `description` до 2000, `concertId` опционален,
  `participantIds` — начальный состав (создатель добавляется автоматически).
- Группа с `concertId`: создавать/редактировать/удалять может `MANAGER` этого концерта
  или администратор.
- Группа без `concertId`: создавать/редактировать/удалять может платформенный
  `isManager=true` или администратор.
- Участников можно добавлять любых незаблокированных пользователей; бэкенд не проверяет
  их назначение на концерт. Список для выбора — `GET /users?query=...` (доступен всем),
  для админа дополнительно доступен `GET /admin/users` с флагами.

`UpdateChatRequest`:

```json
{
  "title": "Новое название",
  "description": "Новое описание",
  "participantIds": ["3fa8...", "8c2a..."]
}
```

- Только для `GROUP`, иначе `409 NOT_GROUP_CHAT`.
- Все поля необязательны: `null` — не менять. Пустая строка в `description` очищает поле.
- `participantIds` — **полный новый состав**; не-ADMIN менеджер добавляется
  автоматически, `ADMIN` — только если уже был участником или создателем.
  `null` — состав не менять.
- Личные чаты через этот эндпоинт не редактируются.

`SendMessageRequest`:

```json
{ "text": "Здравствуйте!" }
```

`text` обязателен, до 8000 символов. Сообщение создаётся от текущего пользователя;
`actorId` в теле не передаётся.

`MessageResponse`:

```json
{
  "id": "e12f...",
  "chatId": "b71c...",
  "sender": {
    "id": "3fa8...",
    "email": "ivan@example.com",
    "firstName": "Иван",
    "lastName": "Петров",
    "avatarUrl": "/api/v1/users/3fa8.../avatar"
  },
  "text": "Здравствуйте!",
  "attachments": [],
  "editedAt": null,
  "createdAt": "2026-05-02T11:30:00Z",
  "updatedAt": "2026-05-02T11:30:00Z"
}
```

`AttachmentResponse` (элемент `attachments`):

```json
{
  "id": "a1b2...",
  "fileName": "contract.pdf",
  "contentType": "application/pdf",
  "sizeBytes": 120345,
  "url": "/api/v1/chats/b71c.../attachments/a1b2..."
}
```

`UpdateMessageRequest`:

```json
{ "text": "Исправленный текст" }
```

`text` обязателен, до 8000 символов; редактировать может автор или `ADMIN`.
Успешное редактирование выставляет `editedAt`. Удаление — `DELETE`, доступно автору
или `ADMIN` (hard delete).

`SendMessageWithAttachments` (`POST /chats/{id}/messages/attachments`):

- `multipart/form-data`;
- поле `text` — опционально, до 8000 символов;
- поле `files` — от 1 до 10 файлов, каждый до 25 МБ, суммарно до 60 МБ на запрос;
- при пустом запросе без текста и файлов — `400 VALIDATION_ERROR`;
- ответ — `201 MessageResponse` с заполненным `attachments`.

Скачивание вложения (`GET /chats/{id}/attachments/{attachmentId}`) требует membership
или `ADMIN`. Используй `url` из `AttachmentResponse` и передавай access-токен.

Отметка прочитанного — `POST /chats/{id}/read` (без тела). Обновляет `lastReadAt`
участника и возвращает `200 ChatResponse` с обнулённым `unreadCount`; `ADMIN` без
membership получает `403 NOT_CHAT_MEMBER`.

Событие WebSocket (`/topic/chats/{chatId}`):

```json
{
  "type": "MESSAGE_CREATED",
  "chatId": "b71c...",
  "messageId": "e12f...",
  "userId": null,
  "message": { }
}
```

- `type`: `MESSAGE_CREATED`, `MESSAGE_UPDATED`, `MESSAGE_DELETED`, `CHAT_READ`,
  `TYPING_STARTED`, `TYPING_STOPPED`, `USER_ONLINE`, `USER_OFFLINE`.
- `message` заполнен для `MESSAGE_CREATED` / `MESSAGE_UPDATED`, иначе `null`.
- `messageId` заполнен для событий сообщений, `userId` — для `CHAT_READ`, typing и presence.

Typing/presence-события приходят в тот же топик, но с другим набором полей:

```json
{
  "type": "TYPING_STARTED",
  "chatId": "b71c...",
  "userId": "e12f...",
  "at": "2026-01-01T12:00:00Z"
}
```

```json
{
  "type": "USER_OFFLINE",
  "chatId": "b71c...",
  "userId": "e12f...",
  "online": false,
  "at": "2026-01-01T12:00:05Z"
}
```

`MessagePageResponse`:

```json
{
  "items": [],
  "page": 0,
  "size": 50,
  "totalElements": 0,
  "totalPages": 0,
  "hasNext": false,
  "hasPrevious": false
}
```

Пагинация:

- `page` с 0, `size` по умолчанию 50, максимум фактически 100 (больше — урежется).
- `page < 0` или `size < 1` → `400 VALIDATION_ERROR`.
- **История отсортирована от новых к старым.** `items[0]` — самое новое сообщение.
- Для UI: показать `items.reversed()` (старые сверху), при скролле вверх грузить
  `page + 1` и добавлять в начало. Не дублировать сообщения по `id`.
- После успешной отправки добавить сообщение локально в конец списка (визуально внизу)
  и обновить `chat.updatedAt`; либо перезапросить первую страницу.

Права:

- Читать/писать может участник чата или администратор.
- Администратор может отправлять сообщения без membership через обычный `POST /chats/{id}/messages`
  (membership не требуется для админа).
- Удаление: группу — по правилам группы; личный чат — создатель или администратор.

---

## 10. Экраны и навигация

Нижняя навигация (в зависимости от флагов):

- «Концерты» — всем;
- «Чаты» — всем;
- «Профиль» — всем;
- «Админ» — только `isAdmin`.

Менеджерские действия — внутри карточки концерта, отдельной вкладки не нужно.

### 10.1. Splash
Проверка токенов → main или login.

### 10.2. Login
Email, пароль, кнопка входа, переход к регистрации. Обработка `INVALID_CREDENTIALS`,
`USER_BLOCKED`, rate limit (если сервер вернёт 429 — показать «Слишком много попыток,
попробуйте позже»).

### 10.3. Register
Поля и валидация по контракту. После успеха — сохранить токены, открыть main.

### 10.4. Концерты (список)
- Загрузка страницами (`page` / `size`), пустое состояние, ошибка с retry; следующая
  страница — по `hasNext`, `scrollTo(0)` при смене `page`.
- Карточка: название, город, площадка, дата/время, статус-чип.
- Сервер уже возвращает ближайшие предстоящие сверху, затем прошедшие от новых к старым;
  локальную пересортировку не делать.
- Фильтр по статусу применим только к загруженным страницам (или запрашивай все страницы).
- Pull-to-refresh — сброс на `page=0`.
- FAB «Создать концерт» — только если `isManager || isAdmin`.

### 10.5. Карточка концерта
- Все поля, создатель, даты.
- Моя роль на концерте (из `/me/employments` по `concert.id`), если есть.
- Кнопки:
  - «Редактировать» — если `DRAFT` и я `MANAGER` концерта или админ;
  - «Сменить статус» — доступные переходы;
  - «Персонал» — если я `MANAGER` концерта или админ;
  - «Удалить» — только админ (через админ-эндпоинт).
- Секция «Персонал»: список `ACTIVE` назначений, роль, ФИО; добавить/изменить/снять.
- Секция «Чаты концерта»: `/chats` теперь постраничный, поэтому фильтрация по одной
  странице неполна — либо перебери все страницы, либо открывай чат по `concert.id`
  из уже загруженного списка/карточки.

### 10.6. Создание/редактирование концерта
Форма: title, description, city, venue, startsAt (date + time picker).
Валидация до отправки. При `409 CONCERT_NOT_EDITABLE` — snackbar и обновление карточки.

### 10.7. Управление персоналом
- Список с ролями.
- Добавление: выбор пользователя + роль.
- Список пользователей — `GET /users?query=...` (общий справочник с поиском и пагинацией),
  доступен и менеджеру, и админу. Ручной ввод UUID не нужен.
- `MANAGER` в списке ролей показывать только админу.
- Изменение роли и снятие — с подтверждением.
- Обработка `EMPLOYMENT_EXISTS`, `EMPLOYMENT_NOT_ACTIVE`, `USER_BLOCKED`.

### 10.7.1. Операции концерта

Точка входа — карточка концерта: кнопки «Сканирование», «Проходки», «Тайминг»,
«Статистика», «Мерч» показывать по роли из `/me/employments`:

- `SCAN`, `CONCERT_ADMIN`, `MANAGER` концерта или админ — рабочие экраны сканера;
- `MERCH`, `CONCERT_ADMIN`, `MANAGER` концерта или админ — экран мерча;
- `MANAGER` концерта или админ — редактирование проходок/тайминга/каталога мерча,
  импорт билетов.

**Сканирование** (`POST /concerts/{id}/scan/verify`):

- Камера (ML Kit / CameraX) + ручной ввод кода как fallback.
- После успеха — крупный зелёный результат: номер билета, время, кто сканировал.
- `TICKET_ALREADY_USED` — красный экран с `detail` из Problem Details; повторно билет не
  пропускается, отдельного запроса деталей нет.
- `SCAN_NOT_OPEN`, `CONCERT_NOT_ACTIVE`, `TICKET_NOT_FOUND` — отдельные понятные сообщения.
- Не отправлять один и тот же код повторно, пока идёт запрос.

**Проходки**:

- Список с поиском по имени/телефону; неиспользованные сверху (сервер уже сортирует).
- Кнопка «Провести» → `POST .../scan/access-list/{entryId}/check`; после успеха обновить
  строку (`used`, `usedAt`, `checkedBy`).
- `ACCESS_LIST_ENTRY_ALREADY_USED` — предупреждение, без повторной отправки.
- Менеджеру: добавление/редактирование/удаление через `/manager/concerts/{id}/access-list`.

**Тайминг**:

- Список по `sortOrder`; чип типа (`DOORS_OPEN`, `SHOW_START`, `INTERMISSION`,
  `SHOW_END`, `OTHER`), время начала/окончания, описание.
- Менеджеру: форма создания/редактирования; `DOORS_OPEN` в выборе типа показывать, но при
  `409 TIMING_DOORS_OPEN_EXISTS` подсказать отредактировать существующую позицию.

**Статистика**:

- Карточки «Билеты: отсканировано / всего / осталось» и «Проходки: отмечено / всего /
  осталось». Данные из `/scan/stats` или `/manager/concerts/{id}/stats`.
- Эта статистика содержит только билеты и проходки. Мерч и прогресс райдера —
  в дашборде назначения (см. 10.7.4), полная статистика мерча — в `/merch/stats`.

**Импорт билетов**:

- Выбор CSV/Excel → клиентский парсинг в `{ "tickets": [{ "number", "qrCode" }] }`.
- Показать `imported` и `skipped`; при `skipped > 0` пояснить, что дубликаты пропущены.
- Не отправлять больше 5000 позиций за один запрос.

### 10.7.2. Мерч

Точка входа — карточка концерта: кнопка «Мерч» видна ролям `MERCH`, `CONCERT_ADMIN`,
`MANAGER` концерта и админу.

**Экран продавца**:

- Каталог из `/concerts/{id}/merch/items`: название, цена, остаток, изображение (Coil).
- Товары с нулевым остатком — disabled, пометка «Нет в наличии».
- Корзина: количество +/- , общая сумма по текущим ценам, кнопка «Продать».
- `POST /merch/sell` с `{ items: [{ itemId, quantity }] }` и заголовком
  `Idempotency-Key: <новый UUID на продажу>`; после `201` очистить корзину
  и обновить остатки из ответа (или повторно загрузить каталог).
- При сетевой ошибке/таймауте повторить запрос с **тем же** ключом и неизменной
  корзиной: сервер вернёт ту же операцию, списание не дублируется. После успеха
  сгенерировать новый ключ для следующей продажи.
- `409 MERCH_OUT_OF_STOCK` — показать `detail` из Problem Details и обновить каталог;
  не повторять запрос автоматически. `409 IDEMPOTENCY_KEY_REUSED` — ключ привязан к другой корзине: создать новый ключ и отправить актуальный состав.
- История: список операций (`/merch/operations`) с датой, продавцом, суммой и составом;
  для `MERCH` сервер уже вернёт только его продажи.
- Статистика: карточки «Продано / Осталось / Операций / Выручка» из `/merch/stats`.

**Управление каталогом** (только `MANAGER` концерта или админ):

- Список, создание и редактирование товара через `/manager/concerts/{id}/merch/items`.
- Удаление с подтверждением; `409 MERCH_ITEM_IN_USE` — предложить не удалять, а обнулить
  остаток (`availableQuantity = 0`).
- Валидация на клиенте: `price` ≥ 0 и ≤ 2 знаков после запятой, `availableQuantity` ≥ 0.

### 10.7.3. Райдер

Кнопка «Райдер» в карточке концерта видна `CONCERT_ADMIN`, `MANAGER` концерта и админу.

**Просмотр**:

- `GET /concerts/{id}/rider`; при `404 RIDER_NOT_FOUND` — пустое состояние «Райдер ещё
  не создан» (для менеджера — с кнопкой «Добавить позицию»).
- Список позиций: название, количество и единица, описание; чекбокс/иконка «куплено»,
  кто и когда отметил. Прогресс «куплено N из M».
- Статус-чип `DRAFT` / `CONFIRMED` / `COMPLETED`.

**Редактирование** (только `MANAGER` концерта или админ, только `DRAFT`):

- Добавление позиции (`POST /rider/items`) — райдер создаётся автоматически.
- Правка и удаление позиции (`PUT` / `DELETE /rider/items/{itemId}`), удаление — с
  подтверждением.
- Валидация: `name` не пустое, `quantity > 0`.
- `409 RIDER_NOT_EDITABLE` — скрыть кнопки редактирования и показать «Райдер подтверждён».

**Подтверждение** (только `MANAGER` концерта или админ):

- Кнопка «Подтвердить» с диалогом «После подтверждения райдер нельзя редактировать».
- `409 RIDER_EMPTY` — нельзя подтвердить пустой райдер; `409 RIDER_ALREADY_CONFIRMED` —
  обновить экран.

**Закупки** (после `CONFIRMED`):

- Чекбокс «Куплено» → `PUT /rider/items/{itemId}/purchase` с `{ "purchased": true|false }`.
- Когда все позиции куплены, менеджеру показать кнопку «Завершить райдер» →
  `POST /rider/complete`; после `COMPLETED` чекбоксы становятся неактивными, повторная попытка
  изменения вернёт `409 RIDER_COMPLETED`.
- До подтверждения чекбоксы disabled; `409 RIDER_NOT_CONFIRMED` — показать `detail`.

### 10.7.4. Дашборд и руководство

Назначение (`/me/employments`) — точка входа: тап открывает экран назначения.

**Дашборд** (`GET /me/employments/{id}/dashboard`):

- Показывать только пришедшие секции; отсутствующие в JSON секции не рисовать (не
  показывать пустые блоки).
- `tickets` / `accessList`: прогресс «отсканировано/отмечено из всего», остаток.
- `merch`: «Продано / Осталось / Операций / Выручка».
- `rider`: «Куплено N из M», статус, кнопка «Открыть райдер» (для `CONCERT_ADMIN`,
  `MANAGER`, админа). При `exists = false` — «Райдер не создан» и, если `editable`,
  кнопка создания.
- `403 EMPLOYMENT_NOT_ACTIVE` — сообщение «Назначение отменено или завершено», без retry.

**Руководство** (`GET /me/employments/{id}/guide`):

- Кнопка «Руководство» на экране назначения; текст отображать как markdown/plain text
  с заголовком. `404 GUIDE_NOT_FOUND` — «Руководство скоро появится».
- Чужое назначение вернёт `404 EMPLOYMENT_NOT_FOUND` — трактовать как «Назначение
  недоступно».

### 10.8. Админ: пользователи
- Список: ФИО, email, чипы Admin/Manager/Blocked.
- Поиск по ФИО/email (клиентский).
- Переключатели «Менеджер» и «Заблокирован» с оптимистичным обновлением и откатом при ошибке.
- Себя блокировать нельзя — пункт disabled.

### 10.9. Админ: концерты
- Все концерты, включая DRAFT/CANCELLED/COMPLETED.
- Удаление с подтверждением.
- Переход в карточку.

### 10.10. Админ: чаты
- Все чаты, фильтр PRIVATE/GROUP, серверный поиск через `/admin/chats/search`.
- Просмотр сообщений через админ-эндпоинт, read-only (отправка не требуется, но можно
  разрешить через обычный POST); поиск по тексту — `/admin/chats/messages/search`.

### 10.11. Профиль
- Аватар (Coil, placeholder с инициалами), ФИО, email, телефон.
- Чипы флагов.
- Редактирование: имя, фамилия, телефон, avatarUrl (URL-строка).
- Загрузка аватара: image picker → `POST /users/me/avatar` (multipart, поле `file`);
  `DELETE /users/me/avatar` возвращает внешний URL. Показывать ошибки
  `INVALID_IMAGE` / `FILE_TOO_LARGE`.
- «Мои назначения»: список с ролями и статусами.
- «Выйти».
- Версия приложения.

### 10.12. Чаты: список
- Поиск: строка ввода вызывает `/chats/search?query=...`; при открытом чате поиск по тексту —
  `/chats/messages/search?query=...&chatId=...`.
- Сортировка по `updatedAt` desc.
- Личный чат: аватар собеседника (`members[].avatarUrl`), имя и превью
  `lastMessage.text` (или «Вложение» / «Нет сообщений»).
- Группа: название, привязка к концерту, число участников, превью `lastMessage`.
- Непрочитанные: бейдж с `unreadCount`; при открытии чата вызывай `POST /chats/{id}/read`
  и обнуляй счётчик локально.
- Pull-to-refresh + STOMP-подписка на `/topic/chats/{chatId}` для обновления превью
  в реальном времени. Polling оставь как fallback.
- FAB «Новый чат»: выбор «Личный» / «Группа».
- Личный: выбор пользователя → `POST /chats` с `peerUserId`.
- Группа: название, описание, опционально концерт (из доступных), участники.

### 10.13. Чат
- Заголовок: для PRIVATE — имя собеседника; для GROUP — title.
- Меню: «Участники», «Редактировать» (GROUP и есть права), «Удалить» (есть права).
- История: старые сверху, новые снизу; при открытии грузится `page=0`, затем
  `reversed()`.
- Подгрузка вверх при достижении начала (`hasNext`).
- Пузыри: свои справа, чужие слева, имя отправителя и аватар в группах.
- Время сообщения; `editedAt` — пометка «изм.».
- Вложения: индикатор загрузки, прогресс; изображения показывать превью, файлы —
  иконкой с именем и размером. Скачивание через `url` с access-токеном.
- Поле ввода + отправка, блокировка на время запроса, сохранение текста при ошибке.
- Долгое нажатие на своё сообщение: «Редактировать» (`PUT .../messages/{messageId}`)
  и «Удалить» (`DELETE .../messages/{messageId}`). `ADMIN` может редактировать/удалять
  любые сообщения.
- Отправка с файлами: `POST /chats/{id}/messages/attachments`, до 10 файлов.
- При открытии и при появлении новых сообщений вызывай `POST /chats/{id}/read`.
- Realtime: подписка на `/topic/chats/{chatId}` после CONNECT с JWT; обрабатывай
  `MESSAGE_CREATED`, `MESSAGE_UPDATED`, `MESSAGE_DELETED`, `CHAT_READ`,
  `TYPING_STARTED`, `TYPING_STOPPED`, `USER_ONLINE`, `USER_OFFLINE`.
  Дедупликация по `id`; при reconnect — перезапрос первой страницы и `/presence`.
- При вводе текста отправляй `POST /chats/{id}/typing` с `{"typing":true}` не чаще
  одного раза в 700 мс, при очистке/уходе — `{"typing":false}`. По событию
  `TYPING_STARTED`/`TYPING_STOPPED` показывай/скрывай индикатор у собеседника.
- Онлайн-статусы и «был(а) в сети» бери из `/chats/{id}/presence` и событий
  `USER_ONLINE` / `USER_OFFLINE`; online = активная STOMP-сессия пользователя.
  В Redis-режиме сессия без новых STOMP-кадров истекает через ~15 минут
  (WebSocket-heartbeat TTL не продлевает), поэтому при долгом простое периодически
  отправляй кадр активности, а после reconnect перезапрашивай `/presence`.
- Polling оставь как fallback, если WebSocket отключён.
- После входа (и при обновлении токена Firebase) вызывай `POST /users/me/device-tokens`
  с текущим FCM registration token. При выходе удаляй свой токен через
  `DELETE /users/me/device-tokens/{tokenId}`. Токен храни в защищённом хранилище,
  не в обычных SharedPreferences.
- По нажатию на push бери `chatId` из `data` и открывай нужный чат; если приложение
  было в фоне, после CONNECT догрузи первую страницу сообщений и `/presence`.
  Дубликаты событий от WebSocket и push дедуплицируй по `messageId`.

### 10.14. Участники группы
- Список из `chat.members`.
- Редактирование состава только если есть права: полный список + добавление/удаление.
- Помни: менеджер добавляется автоматически.

---

## 11. Правила видимости и прав в UI

Скрывать/дизейблить действие, если бэкенд всё равно вернёт 403. Но всегда обрабатывать
403 из-за устаревших флагов.

| Действие | Кто |
|---|---|
| Смотреть свои концерты | все |
| Создать концерт | `isManager || isAdmin` |
| Редактировать концерт | `DRAFT` и (`MANAGER` концерта || `isAdmin`) |
| Менять статус | `MANAGER` концерта || `isAdmin` |
| Смотреть персонал | `MANAGER` концерта || `isAdmin` |
| Назначать роли SCAN/MERCH/PHOTOGRAPHER/CONCERT_ADMIN | `MANAGER` концерта || `isAdmin` |
| Назначать/снимать MANAGER | только `isAdmin` |
| Удалить концерт | только `isAdmin` |
| Сканировать билет | `SCAN` / `CONCERT_ADMIN` / `MANAGER` концерта || `isAdmin` |
| Проверять проходки | `SCAN` / `CONCERT_ADMIN` / `MANAGER` концерта || `isAdmin` |
| Смотреть тайминг и статистику сканера | `SCAN` / `CONCERT_ADMIN` / `MANAGER` концерта || `isAdmin` |
| Управлять проходками/таймингом, импортировать билеты, смотреть статистику менеджера | `MANAGER` концерта || `isAdmin` |
| Смотреть райдер и отмечать закупки | `CONCERT_ADMIN` / `MANAGER` концерта || `isAdmin` |
| Редактировать и подтверждать райдер | `MANAGER` концерта || `isAdmin` |
| Открыть дашборд/руководство | только своё `ACTIVE` назначение |
| Админ-раздел | только `isAdmin` |
| Создать личный чат | все |
| Создать группу с концертом | `MANAGER` концерта || `isAdmin` |
| Создать группу без концерта | `isManager || isAdmin` |
| Редактировать/удалить группу | по правилам выше |
| Удалить личный чат | создатель || `isAdmin` |
| Писать в чат | участник || `isAdmin` |

Администратор видит все концерты и чаты, даже без назначений и membership.

---

## 12. Нефункциональные требования

- Все сетевые вызовы — на `Dispatchers.IO`, UI не блокируется.
- Состояния экрана: `Loading`, `Content`, `Empty`, `Error(message, retry)`.
- Ошибки — snackbar или inline, без дублирования.
- Повторные нажатия не создают дубликаты запросов (single-flight на отправку сообщения
  и создание сущностей).
- Поворот экрана не теряет введённый текст и состояние (ViewModel/SavedStateHandle).
- Навигация: back stack корректен, после logout — очистка back stack.
- Токены не попадают в logcat, crash-отчёты и скриншоты.
- Все экраны доступны с TalkBack: content descriptions, touch targets ≥ 48dp.
- Поддержка тёмной темы и динамических цветов (опционально).
- Локализация: русский по умолчанию, строки без хардкода.
- Минимальная offline-стратегия: показать кэш последнего успешного ответа там, где
  это просто (профиль, списки), с пометкой «данные могут быть устаревшими».

---

## 13. Этапы разработки

Каждый этап заканчивается сборкой `./gradlew assembleDebug test` и кратким отчётом.

**Этап 1. Каркас**
- Gradle, Compose, Hilt, Retrofit, сериализация, темы, навигация.
- DTO и API-интерфейс для всех перечисленных эндпоинтов.
- `TokenStore`, `SessionManager`, `Authenticator` со single-flight refresh.
- Login/Register/Splash + logout.

**Этап 2. Профиль и концерты**
- `/users/me`, `/me/employments`, `/concerts`, `/concerts/{id}`.
- Список концертов, карточка, профиль, редактирование профиля.

**Этап 3. Менеджер и операции концерта**
- CRUD концертов, статусы, персонал.
- Проходки: список, создание/редактирование/удаление, отметка прохода.
- Тайминг: список, CRUD, тип `DOORS_OPEN`.
- Импорт билетов из JSON и статистика концерта.
- Role-aware UI.

**Этап 3.1. Рабочее место сканера**
- Камера/ручной ввод, `POST /concerts/{id}/scan/verify`, состояния успеха и ошибок.
- Список проходок и проверка, экран тайминга, статистика сканера.

**Этап 3.2. Рабочее место продавца мерча**
- Каталог с остатками, корзина и продажа, обработка `MERCH_OUT_OF_STOCK`.
- История продаж с учётом роли и статистика мерча.
- Для менеджера — CRUD каталога, обработка `MERCH_ITEM_IN_USE`.

**Этап 3.3. Райдер, руководства и дашборд**
- Экран назначения: дашборд с секциями по роли и руководство по роли.
- Райдер: просмотр, добавление/редактирование/удаление позиций, подтверждение,
  отметка закупок; обработка `RIDER_NOT_FOUND`, `RIDER_NOT_EDITABLE`, `RIDER_EMPTY`,
  `RIDER_ALREADY_CONFIRMED`, `RIDER_NOT_CONFIRMED`.
- Прогресс райдера в дашборде; скрытие недоступных секций.

**Этап 4. Админ**
- Пользователи, флаги, все концерты, удаление.
- Админ-чаты (read-only).

**Этап 5. Мессенджер**
- Список чатов, создание личных/групповых, карточка, сообщения, пагинация, отправка,
  редактирование/удаление групп.
- Read receipts, `unreadCount`, `lastMessage`, редактирование/удаление сообщений.
- Вложения: выбор файлов, загрузка, превью/скачивание.
- WebSocket/STOMP: подключение с JWT, подписка на чат, обработка событий; polling
  как fallback.
- Push: получение FCM-токена, регистрация через `/users/me/device-tokens`, переход
  в чат по нажатию на уведомление, дедупликация с WebSocket-событиями.

**Этап 6. Полировка**
- Пустые/ошибочные состояния, доступность, тесты, README, скриншоты.

---

## 14. Критерии приёмки

- Приложение собирается и запускается на эмуляторе с backend на `10.0.2.2:8080`.
- Регистрация и логин работают; токены сохраняются; после перезапуска сессия
  восстанавливается.
- При истечении access-токена выполняется ровно один refresh, исходный запрос
  повторяется и завершается успешно.
- При отозванном refresh — принудительный logout без цикла запросов.
- Сотрудник видит только свои концерты; чужой концерт даёт понятный экран «Нет доступа».
- Менеджер создаёт концерт, он появляется со статусом `DRAFT`, менеджер автоматически
  становится `MANAGER`.
- Смена статуса возможна только по разрешённому графу.
- Назначение и снятие ролей работают; `MANAGER` доступен только админу.
- Сканирование билета отмечает его использованным; повторный скан показывает
  `TICKET_ALREADY_USED`, а до `DOORS_OPEN` или без неё — `SCAN_NOT_OPEN`.
- Проходка отмечается один раз; повторная попытка обрабатывается без дублей.
- Менеджер создаёт/редактирует проходки и тайминг; второе `DOORS_OPEN` отклоняется.
- Импорт билетов идемпотентен: `imported` + `skipped` соответствуют ответу сервера.
- Статистика сканера и менеджера показывает билеты и проходки.
- Райдер создаётся при первой позиции; пустой и повторно подтверждённый райдер
  отклоняются; после подтверждения редактирование скрыто, а закупки отмечаются.
- Дашборд показывает только секции своей роли; чужое назначение — «Недоступно»,
  неактивное — «Назначение завершено».
- Руководство открывается по своему активному назначению для всех пяти ролей.
- Админ видит всех пользователей, меняет флаги, блокирует (кроме себя).
- Личный чат идемпотентен: повторное создание открывает существующий.
- В личном чате заголовок — имя собеседника, а не `null`.
- История сообщений отображается в правильном порядке, подгрузка старых страниц не
  дублирует сообщения.
- Отправка сообщения сразу отображается в чате и поднимает чат в списке.
- `lastMessage` и `unreadCount` отображаются корректно; после открытия чата счётчик
  обнуляется через `POST /chats/{id}/read`.
- Сообщение можно отредактировать и удалить; изменения приходят по WebSocket.
- Вложение загружается (до 10 файлов) и скачивается только участником чата.
- Realtime: после CONNECT с JWT события `MESSAGE_CREATED` / `MESSAGE_UPDATED` /
  `MESSAGE_DELETED` / `CHAT_READ` / `TYPING_STARTED` / `TYPING_STOPPED` /
  `USER_ONLINE` / `USER_OFFLINE` обновляют открытый чат без polling.
- Typing отправляется через `POST /chats/{id}/typing`, presence читается через
  `GET /chats/{id}/presence`.
- Аватар загружается через `POST /users/me/avatar`, отображается через Coil.
- После входа устройство регистрирует FCM-токен через `POST /users/me/device-tokens`,
  а по нажатию на push открывается чат из `data.chatId`; автор сообщения push не получает,
  но онлайн-статус получателя не отменяет доставку — дубли WebSocket/push чисти по `messageId`.
- Unit-тесты покрывают: refresh single-flight, маппинг ошибок, order истории,
  вычисление заголовка личного чата, проверки прав, обработку STOMP-событий.
- В README: как запустить, base URL, известные ограничения, что не реализовано.

---

## 15. Чего нельзя делать

- Не добавлять поля в запросы, которых нет в контракте (например, `actorId`).
- Не вызывать несуществующие эндпоинты (`/messages`, `/upload`, `/online`).
  `/chats/{id}/typing`, `/chats/{id}/presence` и `/users/me/device-tokens` существуют.
- Не отправлять сообщения через STOMP: запись — только через REST, STOMP используется
  для приёма событий.
- Не хранить токены в обычных SharedPreferences.
- Не делать несколько параллельных refresh.
- Не полагаться на то, что `isManager` даёт доступ к чужому концерту.
- Не считать, что статистика `/scan/stats` и `/manager/concerts/{id}/stats` содержит
  мерч или райдер: мерч отдаётся через `/merch/stats`, райдер — через `/rider`, а
  сводка по роли — через `/me/employments/{id}/dashboard`.
- Не пытаться загрузить файл билетов на backend: импорт принимает только JSON-массив.
- Не считать, что списки концертов и чатов не пагинированы: `size` по умолчанию 50,
  максимум 100, порядок стабильный.
- Не хранить FCM registration-токен только на устройстве и не передавать его в теле
  сообщений: регистрация — только через `/users/me/device-tokens`.
- Не показывать `MANAGER`-роль в выборе для не-админа.
- Не менять backend и не предполагать, что он будет доработан в рамках этой задачи.

---

## 16. Формат ответа в конце каждого этапа

1. Что сделано (кратко).
2. Какие файлы/пакеты добавлены.
3. Команды сборки и результат тестов.
4. Скриншоты или описание экранов.
5. Известные ограничения и что дальше.
6. Вопросы к продукту/бэкенду, если есть.

Начни с плана этапа 1 и структуры проекта, затем реализуй этап 1.
