# Sonus — Android-клиент

Нативное Android-приложение для сотрудников концертной площадки **Sonus**: просмотр своих
концертов и назначений, управление мероприятиями и персоналом, администрирование
пользователей и мессенджер.

Backend **полностью реализован** (Spring Boot, REST, JWT, WebSocket/STOMP, FCM, S3/MinIO,
RFC 7807). Клиент работает только с описанным ниже контрактом `/api/v1` и не содержит
серверной логики.

> **Статус проекта: этап 7 (документы и участники чата) завершён.**
> Каркас, DI, сетевой слой с DTO/API для **всех** эндпоинтов, защищённое хранилище токенов,
> single-flight refresh, вход, профиль, концерты, управление концертом, сканер, мерч,
> дашборд назначения, guide, райдер, документы, админ-панель и мессенджер готовы.
> Добавлены управление составом чата, состояния, доступность и UI-тесты;
> Firebase SDK не подключён — см. ограничения.

---

## Содержание

- [Текущее состояние](#текущее-состояние)
- [Технологический стек](#технологический-стек)
- [Архитектура и структура](#архитектура-и-структура)
- [Требования к окружению и запуск](#требования-к-окружению-и-запуск)
- [Конфигурация backend](#конфигурация-backend)
- [API-контракт](#api-контракт)
- [Аутентификация и ошибки](#аутентификация-и-ошибки)
- [Роли, права и статусы](#роли-права-и-статусы)
- [Известные ограничения](#известные-ограничения)
- [План разработки](#план-разработки)
- [Сборка и тесты](#сборка-и-тесты)

---

## Текущее состояние

| Блок | Статус |
|---|---|
| Gradle 8.2 / AGP 8.2.1 / Kotlin 1.9.0 / Compose / Material 3 | ✅ |
| Навигация (Splash → Login/Register → Home, Blocked) | ✅ |
| Hilt 2.48.1 (kapt) | ✅ |
| Retrofit + OkHttp + kotlinx.serialization | ✅ DTO и методы для всех эндпоинтов §9 |
| Пагинация (`PageResponseDto<T>`, `MessagePageResponseDto`) | ✅ контракт описан |
| Multipart, бинарные ответы, `Idempotency-Key` | ✅ контракт описан |
| `TokenStore` / `SessionManager` / single-flight refresh | ✅ `EncryptedSharedPreferences` + `Mutex` |
| Login / Register / Logout / Blocked | ✅ |
| Профиль и концерты (UI) | ✅ этап 2 |
| Менеджер концерта (UI) | ✅ этап 3 |
| Сканер (камера + ручной ввод) | ✅ этап 3.1 |
| Мерч (продажа, история, статистика, CRUD) | ✅ этап 3.2 |
| Дашборд назначения, guide по роли, райдер | ✅ этап 3.3 |
| Документы концерта (TABLE/FILE, SAF) | ✅ этап 7 |
| Админ, чаты (UI), STOMP (приём), участники чата | ✅ этапы 4–5, 7 |
| FCM/push | ⚠️ plumbing готово, Firebase SDK не подключён (нет `google-services.json`) |
| Unit-тесты | ✅ 239 тестов: refresh, ошибки, валидаторы, DTO, STOMP, push, документы, этапы 2–7 |
| Compose UI-тесты | ✅ 8 тестов состояний, ошибок и общих компонентов (этап 6) |
| Доступность (TalkBack) | ✅ подписи действий и 48 dp (этап 6) |

### Что сделано в этапе 1

- **Каркас:** один модуль `app`, Compose + Material 3, светлая/тёмная темы, Navigation Compose.
- **Сеть:** `AuthApi` (login/register/refresh) без интерцепторов авторизации и `SonusApi`
  со всеми защищёнными эндпоинтами. Base URL — из gradle property `sonus.baseUrl`,
  попадает в `BuildConfig.BASE_URL`. Debug-лог OkHttp — только `BASIC`, тела и заголовки
  `Authorization` не пишутся.
- **Сериализация:** `ignoreUnknownKeys = true`, `coerceInputValues = true`,
  `encodeDefaults = false` (опциональные поля не отправляются как `null` — важно для
  `UpdateDocumentRequestDto` и `UpdateChatRequestDto`).
- **Токены:** только `EncryptedSharedPreferences` (`MasterKey` в Android Keystore).
  В logcat — никаких токенов и паролей.
- **Refresh:** строго один сетевой refresh на параллельные 401; исходный запрос повторяется
  один раз; `USER_BLOCKED` → экран блокировки; отозванный refresh → logout без цикла.
- **Контракты:** добавлены DTO для users/device tokens/avatars, dashboard/guide,
  scan/access-list/timing/stats, ticket import, мерча, райдера, документов, чатов,
  typed/presence и WS-событий. Списки концертов, чатов, пользователей и поиск — страницы.
- **Экраны:** Splash восстанавливает сессию через `GET /users/me`; Login/Register с
  валидацией и подсветкой `errors`; Blocked; Home с нижней навигацией и logout.
- **Тесты:** 18 существующих + 11 новых тестов DTO-контракта.

### Что сделано в этапе 2

- **Домен:** `Concert`, `ConcertPage`, `Employment`; мапперы DTO → домен без утечки JSON в UI.
- **Репозитории:** `ConcertRepository` (`GET /concerts`, `/concerts/{id}`) и
  `ProfileRepository` (`GET/PUT /users/me`, `GET /me/employments`). Обновление профиля
  синхронизирует пользователя в `SessionManager`.
- **Концерты:** пагинированный список (20 на страницу) с pull-to-refresh и кнопкой
  «Обновить», повтором при ошибке, догрузкой без дублей по `id`; детали с ролью из
  активного назначения. Порядок элементов берётся от сервера (ближайшие сверху).
- **Профиль:** редактирование имени/фамилии/телефона с валидацией и подсветкой полей
  `errors`, аватар через Coil с авторизованным OkHttpClient, список назначений, logout и версия.
  `PUT /users/me` — полная замена: телефон и внешний `avatarUrl` передаются обратно явно;
  путь загруженного файла `/api/v1/users/{id}/avatar` не сохраняется как внешняя ссылка.
- **Навигация:** маршрут `concert_detail/{concertId}`; вкладки Home больше не заглушки.
- **Доступность:** русские подписи статусов/ролей, content description, цели касания ≥ 48 dp.
- **Тесты:** мапперы, пагинация/дедупликация, форматирование даты и URL аватара,
  поведение ViewModel списка/деталей/профиля.

### Что сделано в этапе 3

- **Права и правила:** `ConcertRules` — платформенные `isManager`/`isAdmin`, активная роль
  `MANAGER`/`CONCERT_ADMIN` на концерте, только админ назначает `MANAGER`, переходы
  `DRAFT → PUBLISHED|CANCELLED` и `PUBLISHED → COMPLETED|CANCELLED`. Кнопка управления
  появляется в деталях только при наличии прав; создание концерта — из списка/Home.
- **Домен и репозиторий:** `ManagerRepository` с CRUD концерта, сменой статуса,
  `pinned-info`, персоналом (`staff`), гостевыми проходками, таймингом, импортом билетов
  и статистикой; отдельные доменные модели и мапперы DTO → домен.
- **Экраны:** создание/редактирование концерта, хаб управления (статистика, статус,
  закреплённая информация, переходы в разделы), персонал с поиском по справочнику `/users`
  и назначением ролей, гостевые проходки, тайминг, импорт билетов из JSON.
- **Импорт билетов:** только JSON-массив `{number, qrCode}` (без загрузки файлов),
  парсер с понятными ошибками «некорректный JSON», «пусто», «нет номера/QR», лимитом
  5000 билетов. Локально как `skipped` считаются `null`-элементы и дубли номеров/QR
  внутри запроса (включая коллизию «номер одного == QR другого»); такие строки не
  отправляются, а их число добавляется к `skipped` сервера. Пустые/невалидные поля
  отклоняют весь запрос (400 VALIDATION_ERROR).
- **Ошибки и доступность:** RFC 7807 `detail`/`errors` подсвечивают поля форм,
  статусные действия и удаления показывают результат; русские подписи всех ролей/статусов,
  кнопки ≥ 48 dp, content description на навигации.
- **Тесты:** правила, парсер, мапперы и поведение ViewModel; всего 112 тестов в debug-
  и release-вариантах.

### Что сделано в этапе 3.1

- **Права:** `ConcertRules.canScanConcert` — активная роль `SCAN`/`CONCERT_ADMIN`/`MANAGER`
  на концерте либо платформенные `isManager`/`isAdmin`. Кнопка «Открыть сканер» появляется
  в деталях концерта и в хабе управления; сервер всё равно проверяет `PUBLISHED` и
  позицию тайминга `DOORS_OPEN`.
- **Сканирование:** отдельный `ScanRepository` (`POST /scan/verify`, `GET /scan/access-list`,
  `POST /scan/access-list/{entryId}/check`, `GET /scan/timing`, `GET /scan/stats`);
  manager-эндпоинты остаются в `ManagerRepository`. Домен `TicketScanResult`,
  `AccessEntry.checkedBy` и мапперы DTO → домен без утечки JSON в UI.
- **Экран сканера:** три режима — билеты (ручной ввод кода или QR камерой), гостевые
  проходки (отметка), тайминг (просмотр). Статистика показывается на экране и обновляется
  вручную кнопкой «Обновить»; после успешного скана/отметки она перезапрашивается
  автоматически, так как сервер не шлёт событий статистики.
- **Камера:** CameraX 1.3.4 + ML Kit Barcode Scanning 17.2.0, только формат `QR_CODE`,
  разрешение `CAMERA` запрашивается во время выполнения (без Accompanist). Камера
  необязательна (`uses-feature required=false`): при отказе/ошибке доступен ручной ввод.
  Коды `TICKET_ALREADY_USED`, `SCAN_NOT_OPEN`, `NOT_ASSIGNED` показываются понятными
  сообщениями; сырой JSON и стектрэйсы не выводятся.
- **Тесты:** `ScanRepositoryTest` (5), `ScannerViewModelTest` (10), правила, мапперы и
  детали концерта; всего 129 тестов в debug- и release-вариантах.

### Что сделано в этапе 3.2

- **Права:** `ConcertRules.canMerchConcert` — активная роль `MERCH`/`CONCERT_ADMIN`/`MANAGER`
  на концерте либо платформенные `isManager`/`isAdmin`. Кнопка «Открыть мерч» есть в деталях
  концерта и в хабе управления. CRUD каталога требует `canManageConcert`; финальную проверку
  ролей и статуса выполняет сервер.
- **Репозиторий:** отдельный `MerchRepository` на `/concerts/{id}/merch/items|sell|operations|stats`
  и `/manager/concerts/{id}/merch/items` (CRUD). Домен `MerchItem`, `MerchCartLine`,
  `MerchOperation`, `MerchStats`, `MerchPendingSale`; мапперы DTO → домен без утечки JSON в UI.
- **Экран мерча:** четыре режима — продажа (каталог, корзина с ограничением по остатку),
  история операций, статистика и каталог менеджера (создание/редактирование/удаление товара
  с валидацией формы). Ошибки RFC 7807 показываются баннером, подсказки полей — под полями.
- **Идемпотентность:** `MerchViewModel` генерирует UUID для `Idempotency-Key`. После ошибки
  сохраняются ключ и снимок корзины; кнопка «Повторить продажу» отправляет **тот же** ключ и
  **ту же** корзину. Любое изменение корзины сбрасывает сохранённый ключ — следующая продажа
  получает новый UUID. Коды `MERCH_OUT_OF_STOCK` и `IDEMPOTENCY_KEY_REUSED` превращаются
  в понятные русские сообщения.
- **Статистика:** сервер не шлёт событий по мерчу и не возвращает счётчики в ответе продажи,
  поэтому `/merch/stats` перезапрашивается вручную кнопкой «Обновить», после успешной продажи
  и после каждой операции CRUD каталога.
- **Тесты:** `MerchRepositoryTest` (4), `MerchViewModelTest` (12), правила и мапперы мерча;
  всего 147 тестов в debug- и release-вариантах.

### Что сделано в этапе 3.3

- **Точки входа:** карточка назначения в профиле, кнопка «Открыть дашборд» в деталях концерта
  и кнопка райдера в хабе управления. Маршруты: `employment_dashboard/{employmentId}`,
  `employment_guide/{employmentId}` и `concert_rider/{concertId}`. Дашборд и guide ключеваются
  **назначением**, райдер — концертом.
- **Репозитории:** `DashboardRepository` для `/me/employments/{id}/dashboard|guide` и
  `RiderRepository` для `/concerts/{id}/rider`, `/rider/items`, `/rider/confirm`,
  `/rider/complete`, `/rider/items/{id}/purchase`. Домен `EmploymentDashboard`,
  `DashboardCounts`, `DashboardRiderSummary`, `EmploymentGuide`, `Rider`, `RiderItem`;
  DTO не утекают в UI.
- **Дашборд:** показываются концерт, роль/статус назначения, закреплённая информация,
  контакты и только те секции, которые вернул сервер (`tickets`, `accessList`, `merch`,
  `rider`). Guide открывается отдельным экраном по тому же `employmentId`.
- **Райдер:** список позиций с отметкой закупки, создание/редактирование/удаление позиций,
  перевод статусов `DRAFT → CONFIRMED → COMPLETED`. Пока райдер не создан,
  `404 RIDER_NOT_FOUND` превращается в пустое состояние с формой первой позиции, а не в
  ошибку экрана. Поля запроса trimming-ятся, пустые `description`/`unit` не отправляются.
- **Права:** редактирование доступно, если дашборд вернул `rider.editable`, либо у
  пользователя есть платформенные `isManager`/`isAdmin`. Изменение позиций и статусов
  разрешено в `DRAFT` (отметка закупки — до `COMPLETED`); финальную проверку делает сервер.
  Код `RIDER_NOT_EDITABLE` показывается понятным сообщением.
- **Обновление:** сервер не присылает событий по райдеру/дашборду, поэтому после создания,
  правки, удаления, закупки и смены статуса райдер перезапрашивается вручную; на экранах
  есть кнопка «Обновить». Статистика мерча/сканера обновляется по прежним правилам.
- **Тесты:** `DashboardRepositoryTest` (4), `RiderRepositoryTest` (4),
  `DashboardViewModelTest` (2), `GuideViewModelTest` (2), `RiderViewModelTest` (12),
  `Stage33MappersTest` (4); всего 175 тестов в debug- и release-вариантах.

### Этап 4: администрирование

- **Точка входа:** вкладка «Админ» доступна только при `isAdmin`; на ней три раздела:
  пользователи, все концерты и чаты. Маршруты: `admin_users`, `admin_concerts`,
  `admin_chats`, `admin_chat_messages/{chatId}`.
- **Репозиторий:** `AdminRepository` для `/admin/users`, `/admin/users/{id}/manager|block`,
  `/admin/concerts` (page), `DELETE /admin/concerts/{id}`, `/admin/chats` (page),
  `/admin/chats/search`, `/admin/chats/messages/search` и `/admin/chats/{id}/messages`.
  ActorId не передаётся; флаги отправляются телом `{"value": true|false}`.
- **Пользователи:** список не пагинирован в контракте, поиск по имени/e-mail локальный.
  Переключатели менеджера и блокировки меняют строку по ответу сервера; блокировка и
  разблокировка требуют подтверждения. Себя заблокировать нельзя (проверка на клиенте,
  финальные права — на сервере). Глобальный `isManager`, `isAdmin` и роль `MANAGER` —
  разные сущности.
- **Концерты:** все статусы, пагинация по 20, догрузка дедуплицируется по `id`.
  Удаление требует подтверждения; при успехе строка убирается из списка без полной
  перезагрузки.
- **Чаты:** только чтение. Поиск чатов и поиск сообщений переключаются на экране;
  пустой запрос для чатов возвращает общий список, для сообщений — пустое состояние.
  История сообщений приходит от новых к старым, UI показывает её хронологически,
  догрузка идёт страницей вперёд и добавляет более старые сообщения.
- **Тесты:** `AdminRepositoryTest` (4), `AdminUsersViewModelTest` (4),
  `AdminConcertsViewModelTest` (3), `AdminChatsViewModelTest` (4),
  `AdminChatMessagesViewModelTest` (4), `Stage4MappersTest` (3); всего 197 тестов
  в debug- и release-вариантах.

### Этап 5: мессенджер

- **Точка входа:** вкладка «Чаты» на Home (вместо заглушки). Маршруты: `chats`,
  `chat_messages/{chatId}`, deep link `sonus://chat/{chatId}` из уведомления.
  Админ-маршруты не изменены.
- **Репозиторий:** `ChatRepository` для `/chats` (page), `/chats/search`,
  `/chats/messages/search`, CRUD `/chats/{id}`, `/messages`, multipart `/messages/attachments`,
  `/read`, `/typing`, `/presence` и бинарных `/attachments/{id}`. ActorId не передаётся —
  пользователь определяется JWT. Multipart-файлы читаются через `AttachmentFileReader` (SAF).
- **Список чатов:** поиск по чатам/сообщениям с переключением режима, создание личного и
  группового чата (поиск пользователей через `/users?query=`), переименование, удаление,
  догрузка страниц без дублей по `id`. События обновляют последнее сообщение и счётчик
  непрочитанных без полной перезагрузки.
- **Сообщения:** история приходит от новых к старым; в состоянии серверный порядок,
  в UI — `asReversed()`. Догрузка идёт `page + 1`, добавляет более старые сообщения
  и дедуплицирует по `id`. Отправка/edit/delete — только REST; вложения до 20 МиБ
  (превышение отклоняется с сообщением), скачанный файл открывается через `FileProvider`.
  Есть индикаторы «печатает…» (с таймаутом и троттлингом), присутствия и прочтения.
- **Realtime:** `ChatRealtimeManager` — receive-only STOMP 1.2 поверх OkHttp WebSocket.
  Подписка только на `/topic/chats/{chatId}`; CONNECT несёт JWT в HTTP `Authorization`,
  STOMP `Authorization`, `login` и `passcode`. Есть heartbeat и reconnect с backoff.
  `StompFrameCodec` разбирает кадры, `ChatEventParser` — тело события (8 типов; алиасы
  для неописанных имён read/typing), неизвестные события отбрасываются.
- **Дедупликация:** `ChatEventBus` публикует события в общий `SharedFlow`; повторы
  WebSocket/FCM отсекаются по `messageId` (`MESSAGE_CREATED` и push-only
  `MessageNotification` дают один и тот же ключ).
- **Push:** `ChatPushDispatcher` — точка входящих FCM-сообщений: публикует событие,
  показывает уведомление с deep link в чат. Канал уведомлений и иконка добавлены.
  Сам Firebase SDK **не подключён** (нет `google-services.json`), поэтому реальные
  уведомления пока не приходят — `StubPushTokenSource` по-прежнему возвращает `null`.
- **Тесты:** `StompFrameCodecTest` (4), `ChatEventParserTest` (7), `ChatEventBusTest` (2),
  `ChatRepositoryTest` (5), `ChatListViewModelTest` (8), `ChatMessagesViewModelTest` (9);
  всего 239 тестов в debug- и release-вариантах.

### Этап 6: полировка

- **Состояния:** единые `LoadingContent`, `ErrorContent` (с retry) и `EmptyContent`
  используются на всех списках и экранах; ошибки полей и баннеры показываются через
  `FieldError`/`ErrorBanner`, текст ошибок помечен как вежливая live region для TalkBack.
- **Доступность:** у всех действий есть русские `contentDescription`/`onClickLabel`
  с контекстом объекта (чат, пользователь, товар, позиция райдера и т.д.). Вложенные
  кликабельные карточки разделены: открытие карточки и кнопки «Изменить/Удалить» —
  отдельные доступные элементы. `ChoiceRow` отдаёт `Role.RadioButton` и `selected`.
  Все `Button`/`TextButton` доведены до высоты ≥ 48 dp; `IconButton` уже имеет 48 dp.
  Предпросмотр камеры и pull-to-refresh получили доступные действия/описания.
- **UI-тесты:** `StateViewsUiTest`, `FieldErrorUiTest`, `ManagerControlsUiTest`,
  `AdminHubUiTest`, `ManagerScaffoldUiTest` (8 тестов) проверяют состояния, live region,
  выбор роли, карточки админ-раздела и кнопку «Назад». Тесты собираются командой
  `assembleDebugAndroidTest` и требуют эмулятор/устройство для запуска (`connectedAndroidTest`).
- **Скриншоты:** в CLI-окружении нет подключённого устройства/эмулятора и запущенного
  backend, поэтому снимки не включены. Для них нужны запущенный backend и команды
  `connectedAndroidTest` / ручная съёмка через Android Studio — см. «Сборка и тесты».
- На момент этапа 6 было 230 unit-тестов; текущее число — 239 (см. этап 7).

### Этап 7: документы и участники чата

- **Участники чата:** в карточке группового чата добавлена кнопка «Участники». Диалог
  ищет пользователей через `/users?query=`, добавляет/убирает их и отправляет **полный**
  новый состав в `PUT /chats/{chatId}` (`participantIds`); пустой состав отклоняется
  локально. Права на изменение проверяет сервер.
- **Документы концерта:** в хабе управления появился раздел «Документы»: список
  TABLE/FILE, создание, редактирование, удаление, загрузка файла через SAF и сохранение
  скачанного файла в выбранный через SAF путь. Лимит загрузки — 25 МиБ, отдельно от
  20 МиБ для вложений чата. Для FILE метаданные и сам файл обновляются двумя
  эндпоинтами; `content: null` в JSON не отправляется.
- **Структура:** добавлены `DocumentRepository`, `DocumentsViewModel`, маппер DTO → домен,
  маршрут `concert_documents/{concertId}` и запись файла через `DocumentFileWriter`.
  Все новые строки — в `strings.xml`, действия получили русские content description
  и цели касания ≥ 48 dp.
- **Тесты:** `DocumentRepositoryTest` (3), `DocumentsViewModelTest` (4) и два новых теста
  `ChatListViewModelTest` проверяют multipart без null-полей, лимит 25 МиБ, полный список
  участников, обновление FILE и запись скачанного файла.

---

## Технологический стек

- Kotlin 1.9.0, Gradle 8.2, AGP 8.2.1, Java/Kotlin target 11 (MockK 1.13.x)
- Jetpack Compose BOM 2023.08.00, Material 3 1.1.1, Navigation Compose 2.7.3
- Hilt 2.48.1 + kapt, `hilt-navigation-compose` 1.1.0
- Retrofit 2.9.0, OkHttp 4.12.0, kotlinx.serialization 1.6.0
- Coroutines 1.7.3 + Flow/StateFlow
- DataStore Preferences 1.0.0 (настройки), `security-crypto` 1.1.0-alpha06 (токены)
- Coil 2.5.0 (аватары и изображения)
- CameraX 1.3.4 (`camera-camera2`, `camera-lifecycle`, `camera-view`) + ML Kit Barcode Scanning 17.2.0
- JUnit 4, MockK, Turbine, kotlinx-coroutines-test; Compose UI test dependencies
- `minSdk = 26`, `compileSdk = 34`, `targetSdk = 34`

Запрещено: RxJava, XML-разметка (кроме theme/splash), самописный DI, токены в обычных
`SharedPreferences` или логах.

---

## Архитектура и структура

```text
sonus.android
├── app/                  SonusApplication, MainActivity, DI (Hilt)
├── core/
│   ├── network/          ApiResult, safeApiCall
│   ├── auth/             TokenStore, SessionManager, AuthInterceptor, TokenAuthenticator
│   ├── error/            ProblemDetail, ErrorMapper, UiError
│   ├── ui/               UiText, components, theme
│   ├── realtime/         StompFrameCodec, ChatEventParser, ChatEventBus,
│   │                     ChatRealtimeManager (receive-only STOMP)
│   ├── push/             PushTokenSource, StubPushTokenSource, ChatPushDispatcher
│   └── util/             Validators
├── data/
│   ├── local/            EncryptedTokenStore
│   ├── remote/
│   │   ├── AuthApi.kt    неавторизованные auth/register|login|refresh
│   │   ├── SonusApi.kt     все защищённые эндпоинты /api/v1
│   │   └── dto/          PageDtos, Auth, User, Concert, Operations, Merch,
│   │                     Rider, Dashboard, Document, Chat
│   └── repository/       Auth, DeviceToken, Concert, Profile, Manager, Scan, Merch,
│                         Dashboard, Rider, Chat, AttachmentFileReader
├── domain/
│   ├── model/            User, AuthTokens, Concert, Employment, ManagerModels, ScanModels,
│                         MerchModels, DashboardModels, RiderModels, ChatModels, ChatEvent,
│                         UserPresence, AttachmentDraft
│   ├── ConcertListReducer (пагинация без дублей)
│   ├── ConcertRules      права, роли, переходы статусов
│   └── TicketImportParser (JSON -> билеты)
├── navigation/           Routes, SonusNavHost
└── feature/
    ├── auth/             splash, login, register, blocked
    ├── concerts/         list, detail
    ├── manager/          components, edit, hub, staff, access, timing, tickets
    ├── scan/             ScannerViewModel, ScannerScreen, QrCameraPreview
    ├── merch/            MerchViewModel, MerchScreen
    ├── dashboard/        DashboardViewModel, DashboardScreen
    ├── guide/            GuideViewModel, GuideScreen
    ├── rider/            RiderViewModel, RiderScreen
    ├── chat/             ChatListViewModel/Screen, ChatMessagesViewModel/Screen
    ├── profile/          профиль и назначения
    └── home/             вкладки, logout, контейнер навигации
```

Namespace, applicationId и корневой пакет — `sonus.android`; деление на слои и имена
пакетов соответствуют спецификации. DTO не выходят за пределы `data`,
репозитории возвращают `ApiResult<T>`, UI не знает про Retrofit/JSON.

---

## Требования к окружению и запуск

- Android Studio 2023.1+ (AGP 8.2.1), JDK 17 (JBR Android Studio), Android SDK 34.
- kapt из Kotlin 1.9.0 не работает с JDK 21+ — см. [Сборка и тесты](#сборка-и-тесты).
- Запущенный backend на порту 8080, эмулятор или устройство с minSdk 26.

1. Открыть проект в Android Studio, дождаться Gradle Sync.
2. Поднять backend локально.
3. Выбрать эмулятор/устройство и **Run**.

Адрес backend:

| Сценарий | Base URL |
|---|---|
| Эмулятор | `http://10.0.2.2:8080/api/v1/` |
| Физическое устройство | `http://<IP-машины-разработчика>:8080/api/v1/` |

В `gradle.properties` можно переопределить:

```properties
sonus.baseUrl=http://192.168.1.10:8080/api/v1/
sonus.wsUrl=ws://192.168.1.10:8080/ws
```

`sonus.wsUrl` попадает в `BuildConfig.WS_URL` и используется STOMP-клиентом чата
(по умолчанию `ws://10.0.2.2:8080/ws`; эндпоинт `/ws` вне `/api/v1`).
Для физического устройства backend должен слушать `0.0.0.0`; в манифесте разрешён
cleartext HTTP для локальной разработки.

---

## Конфигурация backend

- JSON в `camelCase`, ID — UUID, время — ISO-8601 UTC. Перечисления строго верхним
  регистром без дефисов: `ConcertStatus` — `DRAFT`, `PUBLISHED`, `CANCELLED`, `COMPLETED`;
  `ConcertRole` — `SCAN`, `MERCH`, `PHOTOGRAPHER`, `CONCERT_ADMIN`, `MANAGER`;
  `EmploymentStatus` — `ACTIVE`, `COMPLETED`, `CANCELLED`.
- `PUT /users/me` — полная замена: `firstName` и `lastName` обязательны, а `phone` и
  `avatarUrl` при `null`, `""` или отсутствии поля становятся `null`. Чтобы сохранить
  значение, его нужно передать обратно. `avatarUrl` — произвольная внешняя ссылка до
  2048 символов; загруженный файл имеет приоритет и отдаётся по относительному пути
  `/api/v1/users/{userId}/avatar` (доступен активным сотрудникам с Bearer). После
  `DELETE /users/me/avatar` снова активна внешняя ссылка.
- Заголовки: `Content-Type: application/json`, `Accept: application/json`,
  `Authorization: Bearer <accessToken>` для защищённых запросов.
- CORS (`CORS_ALLOWED_ORIGINS`) и OpenAPI (`/swagger-ui.html`, `/v3/api-docs`)
  нужны браузерному клиенту; мобильное приложение их не использует.
- Файлы загружаются multipart через backend (`STORAGE_TYPE=local|s3` — для клиента
  прозрачно); прямых S3-ссылок и presigned URL нет.
- Ошибки — `application/problem+json` (RFC 7807): `type`, `title`, `status`, `detail`,
  `instance`, `code`, опционально `errors`.

---

## API-контракт

Все пути ниже указаны относительно `/api/v1` и уже объявлены в `SonusApi.kt`.

| Группа | Эндпоинты |
|---|---|
| Auth | `POST /auth/register`, `/auth/login`, `/auth/refresh`, `/auth/logout` |
| Профиль | `GET/PUT /users/me`, `POST/GET /users/me/device-tokens`, `DELETE /users/me/device-tokens/{id}`, `POST/DELETE /users/me/avatar`, `GET /users/{id}/avatar` |
| Справочник | `GET /users?query=&page=&size=` (пагинирован, до 100) |
| Назначения | `GET /me/employments`, `GET /me/employments/{id}/dashboard`, `GET /me/employments/{id}/guide` |
| Концерты | `GET /concerts?page=&size=`, `GET /concerts/{id}` |
| Менеджер | `POST/PUT /manager/concerts`, `PUT .../{id}/status`, `PUT .../{id}/pinned-info`, CRUD `/staff` |
| Операции | `/concerts/{id}/scan/verify`, `/scan/access-list`, `/scan/access-list/{entryId}/check`, `/scan/timing`, `/scan/stats` |
| Менеджер-операции | CRUD `/manager/concerts/{id}/access-list`, `/timing`, `POST /tickets/import`, `GET /stats` |
| Мерч | `/concerts/{id}/merch/items|sell|operations|stats`, `/manager/concerts/{id}/merch/items` (CRUD) |
| Райдер | `/concerts/{id}/rider`, `/rider/items`, `/rider/confirm`, `/rider/complete`, `/rider/items/{id}/purchase` |
| Документы | `/concerts/{id}/documents`, `/documents/{id}`, `/documents/{id}/file`, `/manager/concerts/{id}/documents/table|file` |
| Админ | `/admin/users`, `/admin/users/{id}/manager|block`, `/admin/concerts` (page), `/admin/chats` (page), `/admin/chats/search`, `/admin/chats/messages/search`, `/admin/chats/{id}/messages` |
| Чаты | `/chats` (page), `/chats/search`, `/chats/messages/search`, CRUD `/chats/{id}`, `/messages`, `/messages/attachments`, `/read`, `/typing`, `/presence`, `/attachments/{id}` |
| Realtime | STOMP `/ws`, подписка `/topic/chats/{chatId}`; CONNECT с JWT; событий 8 типов; запись — только REST |

Клиент распознаёт 8 типов событий: `MESSAGE_CREATED`, `MESSAGE_UPDATED`, `MESSAGE_DELETED`,
`MESSAGE_READ`, `TYPING_STARTED`, `TYPING_STOPPED`, `USER_ONLINE`, `USER_OFFLINE`. Для
неописанных контрактом имён допускаются алиасы `CHAT_READ`/`MESSAGES_READ`/`READ` и
`TYPING_END`; неизвестные типы молча отбрасываются. Повторная доставка одного и того же
`messageId` по WebSocket и FCM гасится в `ChatEventBus`. `actorId` в запросы не отправляется.

### Пагинация

`PageResponseDto<T>` и `MessagePageResponseDto`:

```json
{"items":[],"page":0,"size":50,"totalElements":0,"totalPages":0,"hasNext":false,"hasPrevious":false}
```

- `page` с 0, `size` по умолчанию 50, максимум 100 (больше молча ограничивается).
- Списки концертов, чатов, пользователей и админ-списки пагинированы; сервер сам сортирует.
  Концерты: будущие по возрастанию `startsAt`, затем прошедшие по убыванию, при равенстве
  времени — `id asc`. Один концерт — одна строка (`id` уникален), поэтому догрузка
  дедуплицируется на клиенте по `id`. Чаты — `updatedAt desc, id desc`.
- История сообщений отсортирована **от новых к старым**: `items[0]` — самое новое.
  В UI нужно `items.reversed()` и подгрузка `page + 1` в начало без дублей по `id`.

### Особенности контракта

- `ConcertResponse.pinnedText/contacts` доступны всем сотрудникам концерта и в дашборде;
  редактируются отдельным `PUT /manager/concerts/{id}/pinned-info` в любом статусе.
- `avatarUrl` в `UserSummary` — относительный путь загруженного файла либо внешняя ссылка;
  для относительного пути Coil нужны base URL + Bearer.
- Сканирование требует `PUBLISHED`-концерт и позицию тайминга `DOORS_OPEN`.
- `/scan/stats` и `/manager/concerts/{id}/stats` содержат только билеты и проходки.
  Мерч — `/merch/stats`, райдер — `/rider`, сводка по роли — `/dashboard`.
- Сервер не присылает событие об изменении статистики: WS-топики есть только для чатов
  (`/topic/chats/{chatId}`), в ответе скана статистики нет. В хабе управления и на экране
  сканера есть ручное «Обновить»; после успешного скана/отметки проходки клиент
  дополнительно перезапрашивает статистику. То же относится к мерчу: счётчики обновляются
  вручную и после успешной продажи/CRUD товара.
- Продажа мерча требует заголовок `Idempotency-Key` (UUID); при сетевой ошибке
  повторять тот же ключ и ту же корзину, при изменении корзины — генерировать новый ключ.
  Возможны `MERCH_OUT_OF_STOCK` и `IDEMPOTENCY_KEY_REUSED`. В ответе токен/actorId не передаются.
- Дашборд и guide запрашиваются по `employmentId` назначения, райдер — по `concertId`.
  В дашборде отсутствующие для роли секции просто не приходят, поэтому модели nullable.
- Райдер создаётся лениво первой позицией; `GET /rider` до этого → `404 RIDER_NOT_FOUND`.
  Клиент трактует это как пустой райдер. Статусы райдера: `DRAFT`, `CONFIRMED`, `COMPLETED`;
  редактирование позиций — в `DRAFT`, закупка — до `COMPLETED`, статусы меняет сервер.
  Событий по райдеру в WS нет: после изменений клиент перезапрашивает `/rider`.
- Документы: `TABLE` (content) и `FILE` (multipart, до 25 МБ); пустые поля в ответе
  отсутствуют. Для `FILE` поле `content` не передаётся вообще.
- device token registration и push: backend отправляет FCM только `MESSAGE_CREATED`;
  WebSocket и push дедуплицируются по `messageId`.

---

## Аутентификация и ошибки

- Access-token живёт `expiresIn` секунд, refresh — 7 дней и **ротируется**.
- Повторное использование старого refresh отзывает все сессии → refresh строго
  single-flight (`Mutex` в `SessionManager`).
- При 401 `TokenAuthenticator` обновляет токен и один раз повторяет запрос.
  Запросы `/auth/login|register|refresh` не трогаются.
- `403 USER_BLOCKED` → блокировка; отозванный refresh → logout; при logout токены
  очищаются локально даже при сетевой ошибке.
- UI ErrorMapper: `detail` основным сообщением, `errors` — подсветка полей;
  404 → «Не найдено», 409 → snackbar, 5xx/сеть → «Не удалось выполнить запрос» +
  retry, 429 → «Слишком много попыток». Стектрэйсы и сырой JSON не показываются.
- Известные коды: `VALIDATION_ERROR`, `INVALID_CREDENTIALS`, `USER_BLOCKED`,
  `NOT_ASSIGNED`, `CONCERT_NOT_EDITABLE`, `TICKET_ALREADY_USED`, `SCAN_NOT_OPEN`,
  `MERCH_OUT_OF_STOCK`, `RIDER_NOT_EDITABLE`, `IDEMPOTENCY_KEY_REUSED` и др.

---

## Роли, права и статусы

Глобальных ролей `USER`/`EMPLOYEE` нет: каждый пользователь — сотрудник с флагами
`isAdmin`, `isManager`, `isBlocked`.

Роли на концерте (`ConcertRole`): `SCAN`, `MERCH`, `PHOTOGRAPHER`, `CONCERT_ADMIN`,
`MANAGER`. Роль `MANAGER` — обычная активная запись назначения: `POST .../staff` создаёт
или реактивирует её, отдельного предварительного назначения не требуется. Назначать,
менять и снимать `MANAGER` может только глобальный `ADMIN` (даже менеджер концерта не может);
глобальный флаг `isManager` и роль `MANAGER` — разные вещи. `CONCERT_ADMIN` снимает
менеджера концерта или `ADMIN`. `DELETE .../staff/{employmentId}` физически не удаляет
запись, а переводит её в статус `CANCELLED`, сохраняя историю. Платформенный `isManager`
нужен для создания концерта и групп без концерта.

Статусы концерта: `DRAFT`, `PUBLISHED`, `CANCELLED`, `COMPLETED`. Переходы:
`DRAFT → PUBLISHED|CANCELLED`, `PUBLISHED → COMPLETED|CANCELLED`, дальше — нет.
Поля концерта редактируются только в `DRAFT`; `pinned-info` — в любом статусе.

Назначения: `ACTIVE`, `COMPLETED`, `CANCELLED`; доступ даёт только `ACTIVE`.

---

## Известные ограничения

- **Инструменты:** AGP 8.2.1 / Gradle 8.2 / Kotlin 1.9.0 / compileSdk 34 зафиксированы
  из-за Android Studio 2023.1. Обновление студии — отдельная задача.
- **CLI-сборка:** kapt 1.9.0 несовместим с JDK 21/24; задавайте `JAVA_HOME` на JBR 17.
- **Этап 3:** работают создание/редактирование концерта, статусы, `pinned-info`,
  персонал, проходки, тайминг, импорт билетов и статистика. В хабе есть ручное
  «Обновить» (сервер не шлёт событий статистики). Роль `MANAGER` не-админу доступна
  только для чтения. Вкладка «Чаты» открывает полноценный мессенджер (этап 5).
- **Этап 3.1:** сканер доступен по кнопке из деталей концерта и хаба. Если камеры нет
  или разрешение не выдано, работает ручной ввод кода. Статистика обновляется вручную
  и после успешных операций; режим проходок показывает, кто отметил гостя.
- **Этап 3.2:** мерч доступен по кнопке из деталей концерта и хаба. Список товаров и
  история операций не пагинированы в контракте и загружаются целиком. После ошибки продажи
  повтор использует сохранённый ключ/корзину; правка корзины отбрасывает сохранённый ключ.
  Изображения товаров пока не отображаются (только поле `imageUrl` в форме CRUD).
- **Этап 4:** админ-чаты намеренно остаются только на чтение — так задано контрактом;
  отправка сообщений, вложения, typing, presence и STOMP доступны в пользовательском
  мессенджере (этап 5).
  WS-событий по пользователям и концертам нет, поэтому после смены флагов/удаления
  список обновляется локально или кнопкой «Обновить».
- **Этап 3.3:** райдер доступен из дашборда и хаба управления; список позиций в контракте
  не пагинирован и загружается целиком. Guide показывается текстом без разметки Markdown.
  После изменений райдер перезапрашивается вручную, WS-событий для него нет.
- **Формы этапа 3:** даты/время вводятся текстом в ISO-8601 с валидацией (без date/time
  picker); импорт билетов — только JSON, загрузка файлов в контракте не предусмотрена.
- **Push:** `StubPushTokenSource` возвращает `null`, поэтому регистрация device token
  не делает запрос, пока не подключён Firebase и `google-services.json`.
  `ChatPushDispatcher` уже публикует событие, показывает уведомление и открывает чат
  по `sonus://chat/{chatId}`; реальный `FirebaseMessagingService` должен просто вызвать
  его `onMessageCreated(chatId, messageId)`.
- **Realtime:** STOMP receive-only подключён. Подписка ведётся только на активный чат
  и останавливается при выходе с экрана; сервер не шлёт событий по пользователям,
  концертам, статистике, райдеру и дашборду. Камера и QR-сканер подключены в этапе 3.1.
- **Этап 5:** точные имена 8 WS-событий и заголовок JWT в CONNECT в контракте не
  зафиксированы — распознаются перечисленные выше алиасы; если сервер использует другие
  имена, правится `ChatEventDto.toDomain()`/`StompFrameCodec.connect()`.
  Клиентский лимит вложения — 20 МиБ (сервер может принимать больше); документы —
  25 МиБ. Состав группового чата редактируется в UI и отправляется полным списком.
  Вложения открываются через `FileProvider` только после скачивания в кэш.
- **Compose UI-тесты** добавлены и компилируются (`assembleDebugAndroidTest`), но не
  запускались в CLI: к хосту не подключены эмулятор/устройство, `emulator -list-avds`
  пуст, системные образы и `cmdline-tools/sdkmanager` не установлены. Для прогона
  нужно `connectedDebugAndroidTest`. Скриншоты по той же причине не включены.
- TalkBack проверялся по коду (семантика, подписи, размеры), а не на реальном устройстве.
- `local.properties` не коммитится.

---

## План разработки

Каждый этап заканчивается `assembleDebug test` и коротким отчётом; переход — только
после подтверждения.

1. **Каркас** ✅ — Gradle, Compose, DI, весь DTO/API-контракт, токены, refresh, вход.
2. **Профиль и концерты** ✅ — `/users/me`, `/me/employments`, `/concerts`, профиль.
3. **Менеджер и операции** ✅ — CRUD концертов, статусы, персонал, проходки, тайминг,
   импорт билетов, статистика, role-aware UI.
3.1 **Сканер** ✅ — камера/ручной ввод, `/scan/verify`, проходки, тайминг, статистика.
3.2 **Мерч** ✅ — каталог, корзина, идемпотентная продажа, история, статистика, CRUD.
3.3 **Райдер/дашборд** ✅ — назначение, секции по роли, guide, райдер и закупки.
4. **Админ** ✅ — пользователи и флаги, все концерты, админ-чаты read-only.
5. **Мессенджер** ✅ — чаты, сообщения, вложения, STOMP (приём), typing/presence,
   push-plumbing; реальный FCM SDK ждёт `google-services.json`.
6. **Полировка** ✅ — состояния, доступность, UI-тесты, README
   (скриншоты требуют устройство/эмулятор — см. ограничения).
7. **Документы и участники чата** ✅ — SAF CRUD документов, 25 МиБ, управление составом
   группового чата, тесты репозитория и ViewModel; FCM по-прежнему ждёт конфиг.

---

## Сборка и тесты

```bash
# macOS / Linux (JDK 17)
./gradlew assembleDebug test

# Windows (JDK 17 из Android Studio)
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
.\gradlew.bat assembleDebug test
```

APK: `app/build/outputs/apk/debug/app-debug.apk`.

UI-тесты (этап 6) собираются отдельно и запускаются на устройстве/эмуляторе:

```bash
.\gradlew.bat assembleDebugAndroidTest
.\gradlew.bat connectedDebugAndroidTest   # нужен подключённый эмулятор/устройство
```

Результат этапа 7: `assembleDebug test` — `BUILD SUCCESSFUL`, 239 unit-тестов
(debug + release); `assembleDebugAndroidTest` — `BUILD SUCCESSFUL`, 8 Compose UI-тестов.
Эмулятор поднять не удалось: AVD нет, системных образов и `cmdline-tools/sdkmanager` нет.
`connectedDebugAndroidTest` и скриншоты требуют устройства и запущенный backend.

Результат этапа 6: `assembleDebug test` — `BUILD SUCCESSFUL`, 230 unit-тестов
(debug + release); `assembleDebugAndroidTest` — `BUILD SUCCESSFUL`, 8 Compose UI-тестов.
Тесты на устройстве не запускались: нет подключённого эмулятора/устройства.
Скриншоты не сделаны по той же причине (и без запущенного backend).

Результат этапа 5: `BUILD SUCCESSFUL`; 230 unit-тестов проходят в debug- и
release-вариантах. Добавлены `StompFrameCodecTest` (4), `ChatEventParserTest` (7),
`ChatEventBusTest` (2), `ChatRepositoryTest` (5), `ChatListViewModelTest` (8) и
`ChatMessagesViewModelTest` (9).

Результат этапа 4: `BUILD SUCCESSFUL`; 197 unit-тестов проходят в debug- и
release-вариантах. Добавлены `AdminRepositoryTest` (4), `AdminUsersViewModelTest` (4),
`AdminConcertsViewModelTest` (3), `AdminChatsViewModelTest` (4),
`AdminChatMessagesViewModelTest` (4) и `Stage4MappersTest` (3).

Результат этапа 3.3: `BUILD SUCCESSFUL`; 175 unit-тестов проходят в debug- и
release-вариантах. Добавлены `DashboardRepositoryTest` (4), `RiderRepositoryTest` (4),
`DashboardViewModelTest` (2), `GuideViewModelTest` (2), `RiderViewModelTest` (12) и
`Stage33MappersTest` (4); `ConcertDetailViewModelTest` проверяет передачу
`myEmploymentId` в дашборд.

Результат этапа 3.2: `BUILD SUCCESSFUL`; 147 unit-тестов проходят в debug- и
release-вариантах. Добавлены `MerchRepositoryTest` (4) и `MerchViewModelTest` (12),
расширены `Stage3RulesTest` (6 — `canMerchConcert`), `Stage3MappersTest` (7 — мерч-мапперы)
и `ConcertDetailViewModelTest` (4 — проверка `canMerch`).

Результат этапа 3.1: `BUILD SUCCESSFUL`; 129 unit-тестов проходят в debug- и
release-вариантах. Добавлены `ScanRepositoryTest` (5) и `ScannerViewModelTest` (10),
расширены `Stage3RulesTest` (5), `Stage3MappersTest` (6) и
`ConcertDetailViewModelTest` (4 — проверка `canScan`).

Результат этапа 3 с учётом уточнений контракта: `BUILD SUCCESSFUL`; 112 unit-тестов
проходят в debug- и release-вариантах: `SessionManagerRefreshTest` (6),
`ErrorMapperTest` (7), `FormattingTest` (4), `ValidatorsTest` (4),
`ApiContractTest` (11), `DeviceTokenRepositoryTest` (3),
`ProfileRepositoryTest` (2), `ConcertListReducerTest` (3), `ExampleUnitTest` (1),
`ConcertDetailViewModelTest` (4), `ConcertListViewModelTest` (4),
`ProfileViewModelTest` (4), `Stage2MappersTest` (3), `Stage3RulesTest` (4),
`TicketImportParserTest` (8), `Stage3MappersTest` (5),
`ConcertEditViewModelTest` (6), `ConcertManageViewModelTest` (8),
`StaffViewModelTest` (6), `AccessListViewModelTest` (6),
`TimingViewModelTest` (6), `TicketImportViewModelTest` (7).

Результат этапа 2: `BUILD SUCCESSFUL`; 53 unit-теста.

Результат этапа 1: `BUILD SUCCESSFUL`; `ErrorMapperTest` (7),
`SessionManagerRefreshTest` (6), `ValidatorsTest` (4), `ExampleUnitTest` (1),
`ApiContractTest` (11).
