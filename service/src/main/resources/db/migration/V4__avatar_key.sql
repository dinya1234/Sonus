-- Ключ файла аватара во внутреннем хранилище.
-- Если ключ задан, API отдаёт файл по /api/v1/users/{id}/avatar;
-- avatar_url при этом может содержать внешнюю ссылку (ручное значение).
ALTER TABLE users ADD COLUMN avatar_key VARCHAR(1024);
