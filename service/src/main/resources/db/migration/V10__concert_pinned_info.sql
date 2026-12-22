-- UC-22: одно закреплённое описание концерта с таймингами, площадкой и контактами.
-- Менеджер редактирует его отдельно от карточки концерта, в любом статусе.
ALTER TABLE concerts
    ADD COLUMN pinned_text VARCHAR(8000),
    ADD COLUMN contacts    VARCHAR(2000);
