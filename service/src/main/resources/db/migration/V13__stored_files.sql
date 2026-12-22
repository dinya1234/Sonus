-- ╨а╨╡╨╖╨╡╤А╨▓╨╜╨╛╨╡ ╤Е╤А╨░╨╜╨╕╨╗╨╕╤Й╨╡ ╤Д╨░╨╣╨╗╨╛╨▓ ╨▓ ╨▒╨░╨╖╨╡ ╨┤╨░╨╜╨╜╤Л╤Е.
-- ╨Ш╤Б╨┐╨╛╨╗╤М╨╖╤Г╨╡╤В╤Б╤П, ╨║╨╛╨│╨┤╨░ ╨╛╤Б╨╜╨╛╨▓╨╜╨╛╨╡ ╤Е╤А╨░╨╜╨╕╨╗╨╕╤Й╨╡ (S3/Supabase ╨╕╨╗╨╕ ╨╗╨╛╨║╨░╨╗╤М╨╜╤Л╨╣ ╨┤╨╕╤Б╨║)
-- ╨╜╨╡╨┤╨╛╤Б╤В╤Г╨┐╨╜╨╛, ╤З╤В╨╛╨▒╤Л ╨╖╨░╨│╤А╤Г╨╖╨║╨░ ╨░╨▓╨░╤В╨░╤А╨╛╨▓ ╨╕ ╨▓╨╗╨╛╨╢╨╡╨╜╨╕╨╣ ╨╜╨╡ ╨┐╨░╨┤╨░╨╗╨░ ╤Б ╨╛╤И╨╕╨▒╨║╨╛╨╣.
CREATE TABLE stored_files (
    file_key     VARCHAR(1024) PRIMARY KEY,
    file_name    VARCHAR(255) NOT NULL,
    content_type VARCHAR(255) NOT NULL,
    size_bytes   BIGINT NOT NULL,
    content      BYTEA NOT NULL,
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now()
);
