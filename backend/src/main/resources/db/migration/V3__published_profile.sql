-- Older installations have only chunks. Preserve them until the owner republishes.
ALTER TABLE documents
    ADD COLUMN profile_text text CHECK (char_length(profile_text) BETWEEN 1 AND 20000),
    ADD COLUMN widget_name varchar(60),
    ADD COLUMN widget_theme varchar(5) CHECK (widget_theme IN ('auto', 'light', 'dark')),
    ADD COLUMN widget_color varchar(7) CHECK (widget_color ~ '^#[0-9a-fA-F]{6}$'),
    ADD COLUMN widget_welcome varchar(300);
