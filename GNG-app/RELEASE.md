# Релиз Android-приложения

## 1. Подготовка Firebase

1. Скачать `google-services.json` из Firebase Console для Android-приложения `gng.android`.
2. Положить файл в `GNG-app/app/google-services.json`.
3. Закоммитить файл: без него CI-сборка не подключит Firebase.

Если файла нет, приложение собирается, но push-уведомления не работают.

## 2. GitHub Secrets

Достаточно **двух** секретов в `Settings → Secrets and variables → Actions`:

| Секрет | Значение |
| --- | --- |
| `ANDROID_KEYSTORE_BASE64` | одна строка base64 из `gng-release.jks.base64.txt` |
| `ANDROID_KEYSTORE_PASSWORD` | `storePassword` из `credentials.txt` |

Alias (`gng`) зашит в workflow, а пароль ключа совпадает с паролем хранилища,
поэтому отдельные `ANDROID_KEY_ALIAS` и `ANDROID_KEY_PASSWORD` не нужны.
Если они уже созданы — можно удалить, workflow их не читает.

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
FCM_CREDENTIALS_JSON=<содержимое service account JSON одной строкой>
```

`FCM_PROJECT_ID` можно не задавать: если он пуст, backend возьмёт `project_id`
из service account JSON (`gngapp-a33c4`).

Ошибка в credentials JSON больше не роняет сервис при старте: backend поднимется,
а в логе появится предупреждение о том, что push пропускается.
