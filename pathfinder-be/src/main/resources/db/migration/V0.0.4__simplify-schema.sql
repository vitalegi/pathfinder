ALTER TABLE media RENAME COLUMN type TO kind;
ALTER TABLE media_asset RENAME COLUMN type TO asset_kind;
ALTER TABLE media_tag_value RENAME COLUMN type TO entry_source;

ALTER TABLE tag DROP CONSTRAINT tag_source_check;
ALTER TABLE tag ALTER COLUMN source TYPE VARCHAR(20);
UPDATE tag SET source = 'FILE_METADATA' WHERE source = 'EXIF';
UPDATE tag SET source = 'FOLDER_PATH' WHERE source = 'FS';
ALTER TABLE tag ADD CONSTRAINT tag_source_check CHECK (source IN ('FILE_METADATA', 'FOLDER_PATH', 'USER'));

ALTER TABLE media_tag_value DROP CONSTRAINT media_tag_value_type_check;
UPDATE media_tag_value SET entry_source = 'AUTOMATIC' WHERE entry_source = 'AUTO';
ALTER TABLE media_tag_value ALTER COLUMN entry_source TYPE VARCHAR(20);
ALTER TABLE media_tag_value ADD CONSTRAINT media_tag_value_entry_source_check CHECK (entry_source IN ('AUTOMATIC', 'USER_INPUT'));
