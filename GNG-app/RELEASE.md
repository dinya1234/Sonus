# Релиз Android-приложения

## 1. Подготовка Firebase

1. Скачать `google-services.json` из Firebase Console для Android-приложения `gng.android`.
2. Положить файл в `GNG-app/app/google-services.json`.
3. Закоммитить файл: без него CI-сборка не подключит Firebase.

Если файла нет, приложение собирается, но push-уведомления не работают.

## 2. GitHub Secrets

Добавить в `Settings → Secrets and variables → Actions`:

| Секрет | Значение |
| --- | --- |
| `ANDROID_KEYSTORE_BASE64` | содержимое `gng-release.jks.base64.txt` |
| `ANDROID_KEYSTORE_PASSWORD` | `storePassword` из `credentials.txt` |
| `ANDROID_KEY_ALIAS` | `alias` из `credentials.txt` (`gng`) |
| `ANDROID_KEY_PASSWORD` | `keyPassword` из `credentials.txt` |

Keystore и пароли хранить только вне репозитория. Потеря keystore означает, что
обновить уже установленное приложение будет невозможно.

## 3. Сборка релиза

Закоммитить изменения и отправить тег:

```powershell
git push origin main
git tag v1.0.0
git push origin v1.0.0
```

GitHub Actions соберёт подписанный APK и создаст приватный Release `GNG 1.0.0`.
APK будет доступен на странице `Releases` этого репозитория.

## 4. Backend для push

В Render задать:

```env
PUSH_ENABLED=true
FCM_PROJECT_ID=<project id из Firebase>
FCM_CREDENTIALS_JSON=<содержимое service account JSON>
```

Без `FCM_PROJECT_ID` и `FCM_CREDENTIALS_JSON` сервис не запустится при
`PUSH_ENABLED=true`.
