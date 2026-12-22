# Sonus

Приватное приложение для координации концертной команды (Sonus = "звук").

## Состав проекта

- `app/` — Android-приложение (Kotlin, Jetpack Compose, Hilt)
- `service/` — backend (Spring Boot, PostgreSQL/Flyway)

## Основные возможности

- Авторизация по выданным администратором учетным данным
- Роли: админ, менеджер, сканер, мерч, фотограф, админ площадки
- Концерты, занятость, тайминги, доступ-листы
- Чаты (личные/групповые) с realtime и push-уведомлениями
- Сканирование билетов QR
- Мерч и операции продаж
- Документы концерта и профиль пользователя

## Android (`app/`)

Требования:
- Android Studio / JDK 17
- Android SDK 34

Сборка debug APK:

```powershell
cd app
$env:JAVA_HOME='C:\Program Files\Android\Android Studio\jbr'
.\gradlew.bat assembleDebug
```

Release APK собирается через GitHub Actions по тегу `v*` и публикуется в GitHub Releases.

## Backend (`service/`)

Требования:
- JDK 21

Запуск тестов:

```powershell
cd service
$env:JAVA_HOME='C:\Program Files\Java\jdk-21'
.\mvnw.cmd test
```

Локальный запуск (нужны env/БД, см. `service/.env.example`):

```powershell
cd service
$env:JAVA_HOME='C:\Program Files\Java\jdk-21'
.\mvnw.cmd spring-boot:run
```

## Деплой backend

Текущий backend: `https://gng-backend-eegf.onrender.com`

Проверка работоспособности Render:
1. Открыть Render Dashboard → сервис `gng-backend-eegf`.
2. Убедиться, что статус **Live** и в **Logs** нет ошибки старта.
3. Открыть `https://gng-backend-eegf.onrender.com/actuator/health`.
4. Ожидаемый ответ: `{"status":"UP"}`. На бесплатном инстансе после простоя первый запрос может занимать 30-60 секунд.

## Разработчик

Разработано: dinya1234  
GitHub: https://github.com/dinya1234
