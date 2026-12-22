-- ╨б╤В╨░╨▒╨╕╨╗╤М╨╜╨░╤П ╨┐╨░╨│╨╕╨╜╨░╤Ж╨╕╤П ╨╕╤Б╤В╨╛╤А╨╕╨╕ ╤Б╨╛╨╛╨▒╤Й╨╡╨╜╨╕╨╣: created_at ╨╝╨╛╨╢╨╡╤В ╤Б╨╛╨▓╨┐╨░╨┤╨░╤В╤М,
-- ╨┐╨╛╤Н╤В╨╛╨╝╤Г ╨▓ ╤Б╨╛╤А╤В╨╕╤А╨╛╨▓╨║╤Г ╨╕ ╨╕╨╜╨┤╨╡╨║╤Б ╨┤╨╛╨▒╨░╨▓╨╗╨╡╨╜ id ╨║╨░╨║ tiebreaker.
DROP INDEX IF EXISTS ix_messages_chat_created;

CREATE INDEX ix_messages_chat_created_id
    ON messages (chat_id, created_at DESC, id DESC);
