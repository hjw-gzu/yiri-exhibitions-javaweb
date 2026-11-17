-- Existing databases only. Run once before starting the updated backend.
-- Fresh installs already include these columns in schema.sql.
SET NAMES utf8mb4;
ALTER TABLE artwork
    ADD COLUMN source_url VARCHAR(500) NOT NULL DEFAULT '' AFTER description,
    ADD COLUMN source_credit VARCHAR(500) NOT NULL DEFAULT '' AFTER source_url,
    DROP CHECK ck_artwork_category,
    ADD CONSTRAINT ck_artwork_category CHECK (category IN ('PHOTOGRAPHY','ILLUSTRATION','PAINTING'));
UPDATE sys_user SET display_name='黄静雯',version=version+1
WHERE username='demo_curator' AND display_name='许言';
