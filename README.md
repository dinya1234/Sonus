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

## Backend (`service/`)

Требования:
- JDK 21

Запуск тестов:

```powershell
cd service
$env:JAVA_HOME='C:\Program Files\Java\jdk-21'
.\mvnw.cmd test
```

## Разработчик

Разработано: dinya1234  
GitHub: https://github.com/dinya1234

[Скачать APK](https://github.com/dinya1234/Sonus/releases/latest)
