-- ╨С╨╕╨╗╨╡╤В╤Л ╤Г╨╜╨╕╨║╨░╨╗╤М╨╜╤Л ╨▓ ╤А╨░╨╝╨║╨░╤Е ╨║╨╛╨╜╤Ж╨╡╤А╤В╨░, ╨░ ╨╜╨╡ ╨│╨╗╨╛╨▒╨░╨╗╤М╨╜╨╛: ╨▓╨╜╨╡╤И╨╜╨╕╨╡ ╤Б╨╕╤Б╤В╨╡╨╝╤Л ╤А╨░╨╖╨╜╤Л╤Е
-- ╨┐╨╗╨╛╤Й╨░╨┤╨╛╨║ ╨╝╨╛╨│╤Г╤В ╨▓╤Л╨┤╨░╤В╤М ╨╛╨┤╨╕╨╜╨░╨║╨╛╨▓╤Л╨╡ ╨╜╨╛╨╝╨╡╤А╨░ ╨╕╨╗╨╕ QR-╨║╨╛╨┤╤Л. ╨б╨║╨░╨╜╨╕╤А╨╛╨▓╨░╨╜╨╕╨╡ ╨╕ ╨╕╨╝╨┐╨╛╤А╤В
-- ╤Г╨╢╨╡ ╨╛╨│╤А╨░╨╜╨╕╤З╨╡╨╜╤Л ╨║╨╛╨╜╨║╤А╨╡╤В╨╜╤Л╨╝ ╨║╨╛╨╜╤Ж╨╡╤А╤В╨╛╨╝, ╨┐╨╛╤Н╤В╨╛╨╝╤Г ╨│╨╗╨╛╨▒╨░╨╗╤М╨╜╤Л╨╡ ╨╛╨│╤А╨░╨╜╨╕╤З╨╡╨╜╨╕╤П ╤Б╨╜╨╕╨╝╨░╨╡╨╝.
ALTER TABLE tickets DROP CONSTRAINT ux_tickets_number;
ALTER TABLE tickets DROP CONSTRAINT ux_tickets_qr_code;

ALTER TABLE tickets
    ADD CONSTRAINT ux_tickets_concert_number UNIQUE (concert_id, number);
ALTER TABLE tickets
    ADD CONSTRAINT ux_tickets_concert_qr_code UNIQUE (concert_id, qr_code);

-- ╨Ю╤В╨┤╨╡╨╗╤М╨╜╤Л╨╣ ╨╕╨╜╨┤╨╡╨║╤Б ╨┐╨╛ concert_id ╤Б╤В╨░╨╗ ╨╕╨╖╨▒╤Л╤В╨╛╤З╨╜╤Л╨╝: ╤Б╨╛╤Б╤В╨░╨▓╨╜╤Л╨╡ ╤Г╨╜╨╕╨║╨░╨╗╤М╨╜╤Л╨╡
-- ╨╕╨╜╨┤╨╡╨║╤Б╤Л ╨▓╤Л╤И╨╡ ╨┐╨╛╨║╤А╤Л╨▓╨░╤О╤В ╨▓╤Л╨▒╨╛╤А╨║╨╕ ╨┐╨╛ ╨┐╤А╨╡╤Д╨╕╨║╤Б╤Г (concert_id).
DROP INDEX ix_tickets_concert;
